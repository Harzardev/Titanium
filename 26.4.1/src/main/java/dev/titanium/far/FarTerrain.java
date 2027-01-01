package dev.titanium.far;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import dev.titanium.bench.Benchmark;
import dev.titanium.core.config.Switches;
import dev.titanium.core.math.ViewPlanes;
import dev.titanium.core.memory.NativeBuffer;
import dev.titanium.core.TitaniumCore;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.render.EntityCuller;
import dev.titanium.shaders.Shaders;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

public final class FarTerrain {
   public static final int LARGEST_REACH = 64;
   static final int LEVELS = 4;
   private static final int USAGE = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_INDIRECT_PARAMETERS;
   private static final int TILE_BYTES = 12;
   private static final int COMMAND_BYTES = 20;
   private static final NativeBuffer TILES = new NativeBuffer(TILE_BYTES * 1024L);
   private static final NativeBuffer LAND = new NativeBuffer(COMMAND_BYTES * 2048L);
   private static final NativeBuffer SEA = new NativeBuffer(COMMAND_BYTES * 512L);
   private static final QuadBuffer BUFFER = new QuadBuffer();
   private static FarWorld world;
   private static MappableRingBuffer ring;
   private static GpuBufferSlice transform;
   private static int landCount;
   private static int seaCount;
   private static int largest;
   private static int tiles;
   private static int hidden;
   private static int faces;
   private static boolean used;
   private static boolean broken;

   private FarTerrain() {
   }

   static int level(double distance, int detail) {
      double full = FarDetail.values()[detail].full;
      return distance < full ? 0 : distance < full * 2.4 ? 1 : distance < full * 5.5 ? 2 : 3;
   }

   public static int reach() {
      Minecraft minecraft = Minecraft.getInstance();
      ClientLevel level = minecraft.level;
      int reach = QualityOfLife.FAR_DISTANCE.get();
      if (TitaniumCore.SODIUM || level == null || broken || !RenderSystem.isMultidrawIndirectAvailable() || reach <= minecraft.options.getEffectiveRenderDistance() || !Switches.fastList || Benchmark.isActive() || level.dimensionType().hasCeiling()) {
         return 0;
      }
      return reach;
   }

   public static boolean isActive() {
      return reach() != 0;
   }

   public static void loaded(LevelChunk chunk) {
      if (world != null && chunk.getLevel() == world.level) {
         world.loaded(chunk);
      }
   }

   public static void dropped(LevelChunk chunk) {
      if (world != null && chunk.getLevel() == world.level) {
         world.dropped(chunk);
      }
   }

   public static void edited(LevelChunk chunk) {
      if (world != null && chunk.getLevel() == world.level && Minecraft.getInstance().isSameThread()) {
         world.edited(chunk);
      }
   }

   public static void enter(ClientLevel level) {
      boolean wanted = QualityOfLife.FAR_DISTANCE.get() != 0;
      if (world != null && world.level == level && wanted) {
         return;
      }
      if (world != null) {
         world.close(BUFFER);
         world = null;
      }
      if (level == null || !wanted) {
         BUFFER.close();
      } else if (!level.dimensionType().hasCeiling()) {
         world = new FarWorld(level);
      }
   }

   public static void reloaded() {
      FarStores.forgetMaterials();
      if (world != null) {
         world.rebuild();
      }
   }

   public static void finish() {
      FarStores.saveAll();
   }

   public static void prepare(ViewArea area, Vec3 camera, ViewPlanes planes, GpuBufferSlice terrainTransform) {
      landCount = 0;
      seaCount = 0;
      tiles = 0;
      hidden = 0;
      faces = 0;
      transform = null;
      ClientLevel level = Minecraft.getInstance().level;
      enter(level);
      int reach = reach();
      if (world == null || reach == 0 || area == null) {
         return;
      }
      try {
         world.update(camera.x, camera.z, area, reach, QualityOfLife.FAR_DETAIL.get().ordinal(), Shaders.isActive(), BUFFER);
         collect(level, camera, planes);
         transform = terrainTransform;
      } catch (RuntimeException e) {
         broken = true;
         landCount = 0;
         seaCount = 0;
         TitaniumCore.LOGGER.error("Far terrain stopped working and is off until the next start", e);
      }
   }

   private static void collect(ClientLevel level, Vec3 camera, ViewPlanes planes) {
      TILES.clear();
      LAND.clear();
      SEA.clear();
      largest = 0;
      int minY = level.getMinY();
      boolean clipped = planes.isValid(), pack = Shaders.isActive();
      float eyeY = (float) (camera.y - minY);
      EntityCuller culler = EntityCuller.get();
      for (FarWorld.Root root : world.ordered()) {
         for (Node node : root.drawn) {
            if (node.quads == 0 || node.covered) {
               continue;
            }
            float width = 16 << node.size, x = (float) (camera.x - node.x * 16.0), z = (float) (camera.z - node.z * 16.0);
            if (clipped && !planes.intersects(-x, node.bottom - eyeY, -z, width - x, node.top - eyeY, width - z)) {
               continue;
            }
            if (culler.hidesFar(node, node.x * 16.0, minY + node.bottom, node.z * 16.0, node.x * 16.0 + width, minY + node.top, node.z * 16.0 + width)) {
               hidden++;
               continue;
            }
            int instance = (int) (TILES.size() / TILE_BYTES);
            long p = TILES.reserve(TILE_BYTES);
            MemoryUtil.memPutFloat(p, -x);
            MemoryUtil.memPutFloat(p + 4L, -eyeY);
            MemoryUtil.memPutFloat(p + 8L, -z);
            tiles++;
            int mask = (x < width ? 1 << Mesh.WEST : 0) | (z < width ? 1 << Mesh.NORTH : 0) | (eyeY > node.bottom ? 1 << Mesh.UP : 0) | (z > 0.0F ? 1 << Mesh.SOUTH : 0)
               | (x > 0.0F ? 1 << Mesh.EAST : 0) | (eyeY < node.top ? 1 << Mesh.DOWN : 0) | (node.edge ? 1 << Mesh.FLOOR : 0)
               | (pack || node.afloat ? 0 : 1 << Mesh.WATER);
            int from = -1;
            for (int group = 0; group < Mesh.GROUPS; group++) {
               int start = group == 0 ? 0 : node.ends[group - 1], end = node.ends[group];
               if ((mask >> group & 1) != 0) {
                  from = from < 0 ? start : from;
               } else if (from >= 0) {
                  landCount += add(LAND, node, from, start, instance);
                  from = -1;
               }
               if (group == Mesh.GROUPS - 1 && from >= 0) {
                  landCount += add(LAND, node, from, end, instance);
               }
            }
            if (pack && !node.afloat) {
               seaCount += add(SEA, node, node.ends[Mesh.WATER - 1], node.ends[Mesh.WATER], instance);
            }
         }
      }
      if (largest != 0) {
         RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(largest);
         write();
      }
   }

   private static int add(NativeBuffer commands, Node node, int from, int to, int instance) {
      if (to <= from) {
         return 0;
      }
      int indices = (to - from) * 6;
      long p = commands.reserve(COMMAND_BYTES);
      MemoryUtil.memPutInt(p, indices);
      MemoryUtil.memPutInt(p + 4L, 1);
      MemoryUtil.memPutInt(p + 8L, 0);
      MemoryUtil.memPutInt(p + 12L, (node.offset + from) * 4);
      MemoryUtil.memPutInt(p + 16L, instance);
      largest = Math.max(largest, indices);
      faces += to - from;
      return 1;
   }

   private static void write() {
      long total = TILES.size() + LAND.size() + SEA.size();
      if (ring == null || ring.size() < total) {
         if (ring != null) {
            ring.close();
         }
         ring = new MappableRingBuffer(() -> "Titanium far terrain draws", USAGE, Math.toIntExact(Math.max(1L << 16, Long.highestOneBit(total) << 2)));
      }
      try (GpuBufferSlice.MappedView view = ring.currentBuffer().slice(0L, total).map(false, true)) {
         long address = MemoryUtil.memAddress(view.data());
         TILES.copyTo(address);
         LAND.copyTo(address + TILES.size());
         SEA.copyTo(address + TILES.size() + LAND.size());
      }
      used = true;
   }

   public static void draw(RenderPass pass) {
      if (Switches.isEmptyWorld()) {
         return;
      }
      draw(pass, landCount == 0 ? null : compiled(pass, false), TILES.size(), landCount);
   }

   public static void drawWater(RenderPass pass) {
      if (Switches.isEmptyWorld()) {
         return;
      }
      draw(pass, seaCount == 0 ? null : compiled(pass, true), TILES.size() + LAND.size(), seaCount);
   }

   private static CompiledRenderPipeline compiled(RenderPass pass, boolean water) {
      return transform == null ? null : RenderSystem.getCompiledPipeline(water ? FarPipelines.WATER : FarPipelines.SOLID, pass.activeSubpass());
   }

   private static void draw(RenderPass pass, CompiledRenderPipeline pipeline, long offset, int count) {
      if (transform == null || pipeline == null || count == 0) {
         return;
      }
      Minecraft minecraft = Minecraft.getInstance();
      pass.pushDebugGroup(() -> "Titanium far terrain");
      pass.setPipeline(pipeline);
      pass.setUniform("TerrainUniform", transform);
      pass.setUniform(FarPipelines.QUADS, BUFFER.buffer());
      pass.setUniform("Sampler2", minecraft.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
      if (Shaders.isActive()) {
         Shaders.renderer().bindPlainTexture(pass);
      }
      RenderSystem.AutoStorageIndexBuffer indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
      GpuBuffer buffer = ring.currentBuffer();
      pass.setVertexBuffer(0, buffer.slice(0L, TILES.size()));
      pass.setIndexBuffer(indices.getBuffer(), indices.type());
      int most = RenderSystem.getDevice().getDeviceInfo().limits().maxDrawIndirectDrawCount();
      for (int done = 0; done < count; done += most) {
         int now = Math.min(most, count - done);
         pass.drawIndexedIndirect(buffer.slice(offset + (long) done * COMMAND_BYTES, (long) now * COMMAND_BYTES), now);
      }
      pass.popDebugGroup();
   }

   public static void endFrame() {
      if (used) {
         ring.rotate();
         used = false;
      }
   }

   public static String describe() {
      if (reach() == 0 || world == null) {
         return broken ? "far terrain stopped after an error, see the log" : "far terrain off";
      }
      return String.format(
         Locale.ROOT, "far terrain to %d chunks: %d tiles drawn, %d behind hills skipped, %d faces, %.1f MB on the graphics card, %s", reach(), tiles, hidden, faces,
         BUFFER.bytes() / 1048576.0, world.progress()
      );
   }
}
