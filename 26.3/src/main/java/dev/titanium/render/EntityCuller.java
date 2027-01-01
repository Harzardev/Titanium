package dev.titanium.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.GpuFormat;
import dev.titanium.core.config.Switches;
import dev.titanium.core.memory.NativeBuffer;
import dev.titanium.far.FarTerrain;
import dev.titanium.mixin.render.EntityRendererAccessor;
import dev.titanium.shaders.Shaders;
import dev.titanium.vulkan.SectionTester;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class EntityCuller {
   private static final EntityCuller INSTANCE = new EntityCuller();
   private static final boolean OTHER_MOD = FabricLoader.getInstance().isModLoaded("entityculling");
   private static final int BOX_USAGE = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_VERTEX;
   private static final int RESULT_USAGE = GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_INDIRECT_PARAMETERS;
   private static final int RING = 3;
   private static final int FRESH_FRAMES = RING * 2;
   private static final int LATE_FRAMES = RING + 1;
   private static final int INTERVAL = 4;
   private static final int LIMIT = 4096;
   private static final int CLEANUP_FRAMES = 256;
   private static final int VALUES = 6;
   private static final float MARGIN = 0.5F;
   private static final float WIDEST_MARGIN = 2.0F;
   private static final double JUMP = 8.0;
   private static final float NEAREST = 0.25F;
   private final Reference2ObjectOpenHashMap<Object, Target> targets = new Reference2ObjectOpenHashMap<>();
   private final Target[][] tested = new Target[RING][256];
   private final int[] testedCount = new int[RING];
   private final int[] testedFrame = new int[RING];
   private Target[] queue = new Target[256];
   private float[] boxes = new float[256 * VALUES];
   private NativeBuffer written;
   private MappableRingBuffer boxRing;
   private MappableRingBuffer resultRing;
   private Vec3 camera = Vec3.ZERO;
   private float cameraSpeed;
   private int queued;
   private int frame;
   private int slot;
   private int nextPhase;
   private int considered;
   private int hidden;
   private boolean enabled;
   private boolean entities;
   private boolean used;

   private EntityCuller() {
   }

   private static final class Target {
      private final int phase;
      private final boolean exempt;
      private final float reach;
      private boolean hidden;
      private int known = -1;
      private int seen;
      private double x;
      private double y;
      private double z;

      private Target(int phase, boolean exempt, float reach) {
         this.phase = phase;
         this.exempt = exempt;
         this.reach = reach;
      }
   }

   public static EntityCuller get() {
      return INSTANCE;
   }

   public void begin(Vec3 camera) {
      this.frame++;
      this.queued = 0;
      this.considered = 0;
      this.hidden = 0;
      this.entities = Switches.entities && !OTHER_MOD;
      this.enabled = (this.entities || Switches.hidden && FarTerrain.isActive()) && Switches.fastList && !Shaders.isActive() && !Switches.skipTerrain && !Switches.geometryOnly
         && SectionTester.ready(RenderSystem.getDevice(), GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
      double moved = camera.distanceTo(this.camera);
      this.camera = camera;
      this.cameraSpeed = (float) moved;
      if (!this.enabled || moved > JUMP) {
         this.forget();
         return;
      }
      this.read();
      if (this.frame % CLEANUP_FRAMES == 0) {
         this.targets.values().removeIf(target -> this.frame - target.seen > CLEANUP_FRAMES);
      }
   }

   public void forget() {
      this.targets.clear();
      this.queued = 0;
      Arrays.fill(this.testedCount, 0);
      for (Target[] list : this.tested) {
         Arrays.fill(list, null);
      }
      Arrays.fill(this.queue, null);
   }

   private void read() {
      int results = this.testedCount[this.slot];
      if (results == 0 || this.resultRing == null || this.used) {
         return;
      }
      this.testedCount[this.slot] = 0;
      Target[] list = this.tested[this.slot];
      try (GpuBufferSlice.MappedView view = this.resultRing.currentBuffer().slice(4L, results * 4L).map(true, false)) {
         long address = MemoryUtil.memAddress(view.data());
         for (int i = 0; i < results; i++) {
            list[i].hidden = MemoryUtil.memGetInt(address + ((long) i << 2)) == 0;
            list[i].known = this.testedFrame[this.slot];
         }
      }
      Arrays.fill(list, 0, results, null);
   }

   public boolean hides(Entity entity, float partialTicks) {
      if (!this.enabled || !this.entities) {
         return false;
      }
      Minecraft minecraft = Minecraft.getInstance();
      if (entity == minecraft.getCameraEntity() || entity == minecraft.player || minecraft.player != null && entity.hasIndirectPassenger(minecraft.player)
         || reachesOut(entity)) {
         return false;
      }
      EntityRendererAccessor renderer = (EntityRendererAccessor) minecraft.levelRenderer.entityRenderDispatcher().getRenderer(entity);
      if (!renderer.titanium$affectedByCulling(entity)) {
         return false;
      }
      AABB box = renderer.titanium$cullingBox(entity, partialTicks);
      if (box.hasNaN() || box.getSize() == 0.0) {
         return false;
      }
      Target target = this.targets.get(entity);
      if (target == null) {
         target = new Target(this.nextPhase++ & 0xFFFF, false, 0.0F);
         this.targets.put(entity, target);
      }
      return this.check(target, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ) && !minecraft.shouldEntityAppearGlowing(entity);
   }

   private static boolean reachesOut(Entity entity) {
      return entity instanceof Leashable leashable && leashable.getLeashHolder() != null || entity instanceof Guardian guardian && guardian.hasActiveAttackTarget()
         || entity instanceof EndCrystal crystal && crystal.getBeamTarget() != null || entity instanceof Display.TextDisplay;
   }

   public boolean hidesFar(Object tile, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
      if (!this.enabled || !Switches.hidden) {
         return false;
      }
      Target target = this.targets.get(tile);
      if (target == null) {
         target = new Target(this.nextPhase++ & 0xFFFF, false, 0.0F);
         this.targets.put(tile, target);
      }
      return this.test(target, minX, minY, minZ, maxX, maxY, maxZ);
   }

   public boolean hides(BlockEntity entity) {
      if (!this.enabled || !this.entities) {
         return false;
      }
      Target target = this.targets.get(entity);
      if (target == null) {
         BlockEntityRenderer<?, ?> renderer = Minecraft.getInstance().levelRenderer.blockEntityRenderDispatcher().getRenderer(entity);
         BlockEntityType<?> type = entity.getType();
         boolean exempt = renderer == null || renderer.shouldRenderOffScreen() || type == BlockEntityTypes.PISTON
            || !BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).getNamespace().equals(Identifier.DEFAULT_NAMESPACE);
         boolean tall = type == BlockEntityTypes.BANNER || type == BlockEntityTypes.ENCHANTING_TABLE || type == BlockEntityTypes.COPPER_GOLEM_STATUE
            || type == BlockEntityTypes.SKULL;
         target = new Target(this.nextPhase++ & 0xFFFF, exempt, tall ? 1.0F : 0.0F);
         this.targets.put(entity, target);
      }
      if (target.exempt) {
         target.seen = this.frame;
         return false;
      }
      BlockPos pos = entity.getBlockPos();
      return this.check(
         target, pos.getX(), pos.getY() - target.reach, pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.0 + target.reach, pos.getZ() + 1.0
      );
   }

   private boolean check(Target target, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
      boolean hides = this.test(target, minX, minY, minZ, maxX, maxY, maxZ);
      this.considered++;
      this.hidden += hides ? 1 : 0;
      return hides;
   }

   private boolean test(Target target, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
      double x = (minX + maxX) * 0.5, y = (minY + maxY) * 0.5, z = (minZ + maxZ) * 0.5;
      double dx = x - target.x, dy = y - target.y, dz = z - target.z;
      float speed = this.cameraSpeed + (target.seen == this.frame - 1 ? (float) Math.sqrt(dx * dx + dy * dy + dz * dz) : 0.0F);
      target.x = x;
      target.y = y;
      target.z = z;
      target.seen = this.frame;
      boolean hides = target.hidden && this.frame - target.known <= FRESH_FRAMES;
      if (this.queued < LIMIT && (hides || target.known < 0 || (this.frame + target.phase) % INTERVAL == 0)) {
         if (this.queued == this.queue.length) {
            this.queue = Arrays.copyOf(this.queue, this.queued * 2);
            this.boxes = Arrays.copyOf(this.boxes, this.queued * 2 * VALUES);
         }
         float margin = Math.min(MARGIN + speed * LATE_FRAMES, WIDEST_MARGIN);
         int at = this.queued * VALUES;
         this.boxes[at] = (float) (minX - this.camera.x) - margin;
         this.boxes[at + 1] = (float) (minY - this.camera.y) - margin;
         this.boxes[at + 2] = (float) (minZ - this.camera.z) - margin;
         this.boxes[at + 3] = (float) (maxX - this.camera.x) + margin;
         this.boxes[at + 4] = (float) (maxY - this.camera.y) + margin;
         this.boxes[at + 5] = (float) (maxZ - this.camera.z) + margin;
         this.queue[this.queued++] = target;
      }
      return hides;
   }

   public void test(RenderPass pass) {
      if (!this.enabled || this.used || this.queued == 0 || !FrameView.isReady()) {
         return;
      }
      if (this.written == null) {
         this.written = new NativeBuffer(SectionTester.BOX_SIZE * 256L);
      }
      this.written.clear();
      Matrix4f clip = FrameView.clip();
      Target[] list = this.tested[this.slot];
      if (list.length < this.queued) {
         list = new Target[this.queue.length];
         this.tested[this.slot] = list;
      }
      int count = 0;
      for (int i = 0; i < this.queued; i++) {
         int at = i * VALUES;
         if (isOnScreen(clip, this.boxes, at)) {
            long p = this.written.reserve(SectionTester.BOX_SIZE);
            for (int v = 0; v < VALUES; v++) {
               MemoryUtil.memPutFloat(p + v * 4L, this.boxes[at + v]);
            }
            MemoryUtil.memPutInt(p + 24L, 0);
            MemoryUtil.memPutInt(p + 28L, 0);
            MemoryUtil.memPutInt(p + 32L, 0);
            MemoryUtil.memPutInt(p + 36L, count + 1);
            list[count++] = this.queue[i];
         }
      }
      Arrays.fill(this.queue, 0, this.queued, null);
      this.queued = 0;
      if (count == 0) {
         return;
      }
      this.used = true;
      long boxBytes = this.written.size(), resultBytes = (count + 1) * 4L;
      this.boxRing = fit(this.boxRing, "Titanium hidden mob boxes", BOX_USAGE, boxBytes);
      MappableRingBuffer results = fit(this.resultRing, "Titanium hidden mob tests", RESULT_USAGE, resultBytes);
      if (results != this.resultRing) {
         this.resultRing = results;
         Arrays.fill(this.testedCount, 0);
      }
      GpuBufferSlice boxSlice = this.boxRing.currentBuffer().slice(0L, boxBytes), resultSlice = results.currentBuffer().slice(0L, resultBytes);
      try (GpuBufferSlice.MappedView boxView = boxSlice.map(false, true); GpuBufferSlice.MappedView resultView = resultSlice.map(false, true)) {
         this.written.copyTo(MemoryUtil.memAddress(boxView.data()));
         MemoryUtil.memSet(MemoryUtil.memAddress(resultView.data()), 0, resultBytes);
      }
      this.testedCount[this.slot] = count;
      this.testedFrame[this.slot] = this.frame;
      SectionTester.test(pass, boxSlice, count, resultSlice, clip, 0.0F, false);
   }

   private static MappableRingBuffer fit(MappableRingBuffer ring, String name, int usage, long bytes) {
      if (ring != null && ring.size() >= bytes) {
         return ring;
      }
      if (ring != null) {
         ring.close();
      }
      return new MappableRingBuffer(() -> name, usage, Math.toIntExact(Math.max(1L << 14, Long.highestOneBit(bytes) << 2)));
   }

   private static boolean isOnScreen(Matrix4f m, float[] box, int at) {
      for (int corner = 0; corner < 8; corner++) {
         float x = box[at + (corner & 1) * 3], y = box[at + 1 + (corner >> 1 & 1) * 3], z = box[at + 2 + (corner >> 2) * 3];
         float w = m.m03() * x + m.m13() * y + m.m23() * z + m.m33();
         if (w < NEAREST || Math.abs(m.m00() * x + m.m10() * y + m.m20() * z + m.m30()) > w || Math.abs(m.m01() * x + m.m11() * y + m.m21() * z + m.m31()) > w) {
            return false;
         }
      }
      return true;
   }

   public void endFrame() {
      if (this.used) {
         this.boxRing.rotate();
         this.resultRing.rotate();
         this.slot = (this.slot + 1) % RING;
         this.used = false;
      }
   }

   public void close() {
      this.forget();
      this.used = false;
      if (this.boxRing != null) {
         this.boxRing.close();
         this.boxRing = null;
      }
      if (this.resultRing != null) {
         this.resultRing.close();
         this.resultRing = null;
      }
   }

   public String describe() {
      return this.enabled && this.entities ? "hidden mobs and chests skipped: " + this.hidden + " of " + this.considered : "hidden mobs and chests drawn";
   }
}
