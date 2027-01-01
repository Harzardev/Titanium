package dev.titanium.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.titanium.core.config.Switches;
import dev.titanium.core.memory.NativeBuffer;
import dev.titanium.vulkan.SectionTester;
import java.util.Arrays;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.lwjgl.system.MemoryUtil;

final class SectionCuller {
   static final int DRAW = 0;
   static final int DRAW_AND_TEST = 1;
   static final int HIDE_AND_TEST = 2;
   private static final int USAGE = GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_INDIRECT_PARAMETERS;
   private static final int RING = 3;
   private static final int WASTEFUL_FRAMES = 90;
   private static final int PROBE_INTERVAL = 48;
   private static final int GROUPS = 8;
   private static final int NEAR_GROUPS = 32;
   private static final float NEAR = 56.0F * 56.0F;
   private static final float EYE_CLEARANCE = 2.5F;
   private static final float BOX_MARGIN = 0.03125F;
   private static final float BOX_MARGIN_PER_BLOCK = 1.0F / 2048.0F;
   private final TitaniumMesh[][] tested = new TitaniumMesh[RING][256];
   private final byte[][] testedPiece = new byte[RING][256];
   private final int[] testedCount = new int[RING];
   private final long[] testedOffset = new long[RING];
   private MappableRingBuffer ring;
   private int slot;
   private int frame;
   private int wasteful;
   private boolean enabled;
   private boolean active;
   private boolean used;
   NativeBuffer boxes;
   int count;
   int hiddenFaces;
   int hiddenSections;
   int hiddenPieces;
   int hiddenPieceFaces;
   int firstPiece;

   void begin(boolean possible) {
      this.count = 0;
      this.hiddenFaces = 0;
      this.hiddenSections = 0;
      this.hiddenPieces = 0;
      this.hiddenPieceFaces = 0;
      this.enabled = possible && !this.used && !Switches.skipTerrain && !Switches.geometryOnly
         && Switches.hidden && Tuner.hiddenTerrain() && SectionTester.ready(RenderSystem.getDevice(), GpuFormat.RGBA8_UNORM, GpuFormat.D32_FLOAT);
      if (!this.enabled) {
         return;
      }
      this.used = true;
      this.frame++;
      this.active |= Tuner.forcesHiddenTerrain();
      if (this.boxes == null) {
         this.boxes = new NativeBuffer(SectionTester.BOX_SIZE * 512L);
      }
      this.boxes.clear();
      this.read();
   }

   boolean enabled() {
      return this.enabled;
   }

   private void read() {
      int results = this.testedCount[this.slot];
      if (results == 0 || this.ring == null) {
         return;
      }
      this.testedCount[this.slot] = 0;
      TitaniumMesh[] meshes = this.tested[this.slot];
      GpuBuffer buffer = this.ring.currentBuffer();
      try (GpuBufferSlice.MappedView view = buffer.slice(this.testedOffset[this.slot], results * 4L).map(true, false)) {
         long address = MemoryUtil.memAddress(view.data());
         for (int i = 0; i < results; i++) {
            boolean hidden = MemoryUtil.memGetInt(address + ((long) i << 2)) == 0;
            int piece = this.testedPiece[this.slot][i];
            if (piece < 0) {
               meshes[i].titanium$setHidden(hidden);
            } else {
               Pieces pieces = meshes[i].titanium$pieces();
               pieces.hidden = hidden ? pieces.hidden | 1 << piece : pieces.hidden & ~(1 << piece);
            }
         }
      }
      Arrays.fill(meshes, 0, results, null);
   }

   int classify(TitaniumMesh mesh, float x, float y, float z) {
      float[] b = mesh.titanium$bounds();
      if (b == null) {
         return DRAW;
      }
      if (x > b[0] - EYE_CLEARANCE && x < b[3] + EYE_CLEARANCE && y > b[1] - EYE_CLEARANCE && y < b[4] + EYE_CLEARANCE
         && z > b[2] - EYE_CLEARANCE && z < b[5] + EYE_CLEARANCE) {
         return DRAW;
      }
      if (this.active && mesh.titanium$hidden()) {
         return HIDE_AND_TEST;
      }
      int phase = mesh.titanium$phase() + this.frame;
      if (this.active) {
         float dx = x - 8.0F, dy = y - 8.0F, dz = z - 8.0F;
         return phase % (dx * dx + dy * dy + dz * dz < NEAR ? NEAR_GROUPS : GROUPS) == 0 ? DRAW_AND_TEST : DRAW;
      }
      return this.frame % PROBE_INTERVAL < GROUPS && phase % GROUPS == 0 ? DRAW_AND_TEST : DRAW;
   }

   void add(TitaniumMesh mesh, float x, float y, float z) {
      this.add(mesh, mesh.titanium$bounds(), 0, -1, x, y, z);
   }

   int split(TitaniumMesh mesh, float x, float y, float z) {
      Pieces pieces = mesh.titanium$pieces();
      if (!this.active || pieces == null || !Switches.pieces || !Tuner.smallPieces() || !pieces.isUseful()) {
         return 0;
      }
      float[] b = mesh.titanium$bounds();
      if (x > b[0] - EYE_CLEARANCE && x < b[3] + EYE_CLEARANCE && y > b[1] - EYE_CLEARANCE && y < b[4] + EYE_CLEARANCE
         && z > b[2] - EYE_CLEARANCE && z < b[5] + EYE_CLEARANCE) {
         pieces.hidden = 0;
         return 0;
      }
      int hidden = pieces.hidden & pieces.present;
      this.firstPiece = this.count;
      for (int rest = hidden; rest != 0; rest &= rest - 1) {
         int piece = Integer.numberOfTrailingZeros(rest);
         this.add(mesh, pieces.bounds, piece * 6, piece, x, y, z);
         this.hiddenPieces++;
      }
      if ((mesh.titanium$phase() + this.frame) % GROUPS == GROUPS / 2) {
         for (int rest = pieces.present & ~hidden; rest != 0; rest &= rest - 1) {
            int piece = Integer.numberOfTrailingZeros(rest);
            this.add(mesh, pieces.bounds, piece * 6, piece, x, y, z);
         }
      }
      return hidden;
   }

   private void add(TitaniumMesh mesh, float[] b, int at, int piece, float x, float y, float z) {
      float margin = BOX_MARGIN + BOX_MARGIN_PER_BLOCK * (Math.abs(x - 8.0F) + Math.abs(y - 8.0F) + Math.abs(z - 8.0F));
      long p = this.boxes.reserve(SectionTester.BOX_SIZE);
      MemoryUtil.memPutFloat(p, b[at] - x - margin);
      MemoryUtil.memPutFloat(p + 4L, b[at + 1] - y - margin);
      MemoryUtil.memPutFloat(p + 8L, b[at + 2] - z - margin);
      MemoryUtil.memPutFloat(p + 12L, b[at + 3] - x + margin);
      MemoryUtil.memPutFloat(p + 16L, b[at + 4] - y + margin);
      MemoryUtil.memPutFloat(p + 20L, b[at + 5] - z + margin);
      MemoryUtil.memPutInt(p + 24L, 0);
      MemoryUtil.memPutInt(p + 28L, 0);
      MemoryUtil.memPutInt(p + 32L, 0);
      MemoryUtil.memPutInt(p + 36L, this.count + 1);
      TitaniumMesh[] meshes = this.tested[this.slot];
      if (this.count == meshes.length) {
         meshes = Arrays.copyOf(meshes, this.count * 2);
         this.tested[this.slot] = meshes;
         this.testedPiece[this.slot] = Arrays.copyOf(this.testedPiece[this.slot], meshes.length);
      }
      this.testedPiece[this.slot][this.count] = (byte) piece;
      meshes[this.count++] = mesh;
   }

   void finish() {
      if (this.active) {
         this.wasteful = this.hiddenFaces * 5 < Tuner.breakEven() * 2 ? this.wasteful + 1 : 0;
         if (this.wasteful > WASTEFUL_FRAMES) {
            this.active = false;
         }
      } else if (this.hiddenFaces > Tuner.breakEven()) {
         this.active = true;
         this.wasteful = 0;
      }
   }

   GpuBufferSlice allocate(long bytes) {
      if (this.ring == null || this.ring.size() < bytes) {
         if (this.ring != null) {
            this.ring.close();
            for (int i = 0; i < RING; i++) {
               if (i != this.slot) {
                  this.testedCount[i] = 0;
               }
            }
         }
         int size = Math.toIntExact(Math.max(1L << 16, Long.highestOneBit(bytes) << 2));
         this.ring = new MappableRingBuffer(() -> "Titanium section tests", USAGE, size);
      }
      this.testedCount[this.slot] = this.count;
      this.testedOffset[this.slot] = 4L;
      return this.ring.currentBuffer().slice(0L, bytes);
   }

   void endFrame() {
      if (this.used) {
         if (this.ring != null) {
            this.ring.rotate();
         }
         this.slot = (this.slot + 1) % RING;
         this.used = false;
      }
   }

   void close() {
      if (this.ring != null) {
         this.ring.close();
         this.ring = null;
      }
      Arrays.fill(this.testedCount, 0);
      this.active = false;
   }

   String describe() {
      if (!this.enabled) {
         return "hidden terrain test off";
      }
      return (this.active ? "hidden terrain skipped" : "hidden terrain not worth skipping here")
         + ": " + this.hiddenSections + " sections, " + this.hiddenFaces + " faces, " + this.hiddenPieces + " small pieces with " + this.hiddenPieceFaces + " faces, " + this.count + " tests";
   }

}
