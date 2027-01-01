package dev.titanium.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.blaze3d.vertex.UberGpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import dev.titanium.core.config.Switches;
import dev.titanium.core.geometry.FaceBins;
import dev.titanium.core.math.ViewPlanes;
import dev.titanium.core.memory.NativeBuffer;
import dev.titanium.shaders.Shaders;
import dev.titanium.vulkan.DirectDraws;
import dev.titanium.vulkan.SectionTester;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.DynamicGpuData;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;

public final class TerrainDrawList {
   private static final ChunkSectionLayer[] LAYERS = ChunkSectionLayer.values();
   private static final float EYE_MARGIN = 0.5F;
   private static final float DEPTH_BIAS = 1.5F;
   private static final float SECTION_SIZE = 16.0F;
   private static final int USAGE = GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_INDIRECT_PARAMETERS;
   private static final TerrainDrawList INSTANCE = new TerrainDrawList(false);
   private static final TerrainDrawList SHADOW = new TerrainDrawList(true);
   private final boolean complete;
   private final int infoSize = DynamicGpuData.CHUNK_SECTION_UBO_SIZE;
   private final NativeBuffer infos = new NativeBuffer(this.infoSize * 4096L);
   private final List<List<DrawGroup>> groups = new ArrayList<>();
   private final int[] used = new int[LAYERS.length * 2];
   private final FaceListArena arena = new FaceListArena();
   private final SectionCuller culler = new SectionCuller();
   private DrawGroup[] linkGroup = new DrawGroup[256];
   private int[] linkData = new int[512];
   private int links;
   private final NativeBuffer direct = new NativeBuffer(1L << 14);
   private Pending pending;
   private final List<MappableRingBuffer> retired = new ArrayList<>();
   private MappableRingBuffer ring;
   private long offset;
   private int sections;
   private int visited;
   private int draws;
   private int drawnFaces;
   private int totalFaces;
   private boolean built;
   private boolean facing;

   private TerrainDrawList(boolean complete) {
      this.complete = complete;
      for (int i = 0; i < LAYERS.length * 2; i++) {
         this.groups.add(new ArrayList<>());
      }
   }

   public static TerrainDrawList get() {
      return INSTANCE;
   }

   public static TerrainDrawList shadow() {
      return SHADOW;
   }

   public ChunkSectionsToRender build(
      SectionRenderDispatcher dispatcher, List<SectionRenderDispatcher.RenderSection> visible, Vec3 camera, ViewPlanes planes,
      GpuBufferSlice terrainTransform, GpuBufferSlice fastTransform, boolean supersampled, long now, long fade, boolean ordered
   ) {
      this.infos.clear();
      Arrays.fill(this.used, 0);
      this.sections = 0;
      this.visited = 0;
      this.draws = 0;
      this.drawnFaces = 0;
      this.totalFaces = 0;
      int largest = 0;
      this.built = true;
      this.facing = !this.complete && Switches.facing && Tuner.faceSkipping();
      if (this.facing) {
         this.arena.begin();
      }
      this.links = 0;
      this.pending = null;
      this.culler.begin(!this.complete && !Shaders.isActive() && planes.isValid());
      if (dispatcher != null) {
         dispatcher.lock();
         try {
            largest = this.collect(visible, camera, planes, now, fade, ordered);
         } finally {
            dispatcher.unlock();
         }
      }
      this.culler.finish();
      ChunkSectionsToRender result = this.upload(terrainTransform, fastTransform, supersampled, largest, ordered);
      if (largest != 0) {
         RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(largest);
      }
      return result;
   }

   private int collect(List<SectionRenderDispatcher.RenderSection> visible, Vec3 camera, ViewPlanes planes, long now, long fade, boolean ordered) {
      boolean tight = !this.complete && Switches.tight && planes.isValid();
      double camX = camera.x, camY = camera.y, camZ = camera.z;
      int texel = BindGroupLayouts.TERRAIN_VERTEX_TEXEL_FORMAT.blockSize();
      int layerCount = LAYERS.length;
      int largest = 0;
      boolean facing = this.facing;
      float snapMargin = FrameView.snapMargin();
      SectionCuller culler = this.culler;
      boolean culling = culler.enabled();
      for (int i = 0, size = visible.size(); i < size; i++) {
         SectionRenderDispatcher.RenderSection section = visible.get(i);
         if (!(section.getSectionMesh() instanceof TitaniumMesh mesh)) {
            continue;
         }
         this.visited++;
         BlockPos origin = section.getRenderOrigin();
         float x = (float) (camX - origin.getX());
         float y = (float) (camY - origin.getY());
         float z = (float) (camZ - origin.getZ());
         float margin = EYE_MARGIN + snapMargin * farthest(x, y, z);
         float visibility = 0.0F;
         boolean any = false;
         int state = SectionCuller.DRAW;
         int box = -1;
         int unseen = 0;
         int firstPiece = 0;
         for (int l = 0; l < layerCount; l++) {
            SectionMesh.SectionDraw draw = mesh.titanium$draw(l);
            if (draw == null) {
               continue;
            }
            TlsfAllocator.Allocation vertices = mesh.titanium$allocation(l << 1);
            if (vertices == null) {
               continue;
            }
            boolean custom = draw.hasCustomIndexBuffer();
            TlsfAllocator.Allocation indices = custom ? mesh.titanium$allocation(l << 1 | 1) : null;
            if (custom && indices == null) {
               continue;
            }
            int indexCount = draw.indexCount();
            int faces = indexCount / 6;
            this.totalFaces += faces;
            FaceList list = mesh.titanium$faces(l);
            FaceBins bins = list == null ? null : list.bins;
            if (tight && bins != null && !planes.intersects(bins.minX - x, bins.minY - y, bins.minZ - z, bins.maxX - x, bins.maxY - y, bins.maxZ - z)) {
               continue;
            }
            int mask = 0;
            boolean indexed = !custom && facing && bins != null && faces <= FaceBins.MAX_INDEXED_FACES;
            if (indexed) {
               mask = bins.visibleMask(x, y, z, margin);
               if (mask == 0) {
                  continue;
               }
            }
            if (!any) {
               any = true;
               visibility = section.getVisibility(now, fade);
               this.sections++;
               if (culling) {
                  state = culler.classify(mesh, x, y, z);
                  if (state != SectionCuller.DRAW) {
                     box = culler.count;
                     culler.add(mesh, x, y, z);
                  }
                  if (mesh.titanium$hidden()) {
                     culler.hiddenSections++;
                  }
                  if (state != SectionCuller.HIDE_AND_TEST) {
                     unseen = culler.split(mesh, x, y, z);
                     firstPiece = culler.firstPiece;
                  }
               }
            }
            ChunkSectionLayer layer = LAYERS[l];
            GpuBuffer vertexBuffer = ((UberGpuBuffer.UberGpuBufferHeap) vertices.getHeap()).gpuBuffer;
            GpuBuffer indexBuffer = null;
            IndexType indexType = null;
            int firstIndex = 0;
            FaceList rest = null;
            if (custom) {
               indexBuffer = ((UberGpuBuffer.UberGpuBufferHeap) indices.getHeap()).gpuBuffer;
               indexType = draw.indexType();
               firstIndex = (int) (indices.getOffsetFromHeap() / indexType.bytes);
            } else if (indexed) {
               indexBuffer = this.arena.buffer();
               indexType = IndexType.SHORT;
               if (unseen != 0 && !layer.translucent() && this.split(list, mask, unseen, x, y, z, margin)) {
                  rest = list.unseen;
                  firstIndex = this.arena.firstIndex(list.seen);
                  indexCount = list.seen.count * 6;
               } else if (mask != bins.present && this.arena.resolve(list, mask, FaceBins.ALL_PIECES, x, y, z, margin)) {
                  firstIndex = this.arena.firstIndex(list);
                  indexCount = list.count * 6;
               } else {
                  firstIndex = this.arena.sequentialFirstIndex();
               }
            } else if (indexCount > largest) {
               largest = indexCount;
            }
            long vertexOffset = vertices.getOffsetFromHeap();
            int instance = (int) (this.infos.size() / this.infoSize);
            long p = this.infos.reserve(this.infoSize);
            MemoryUtil.memPutInt(p, origin.getX());
            MemoryUtil.memPutInt(p + 4L, origin.getY());
            MemoryUtil.memPutInt(p + 8L, origin.getZ());
            MemoryUtil.memPutFloat(p + 12L, visibility);
            MemoryUtil.memPutInt(p + 16L, (int) (vertexOffset / texel));
            MemoryUtil.memPutInt(p + 20L, (int) ((vertexOffset + (long) faces * layer.vertexBufferFaceSize()) / texel));
            if (rest != null && rest.count != 0) {
               DrawGroup group = this.group(l + layerCount, vertexBuffer, indexBuffer, indexType, false);
               for (int n = 0, count = Integer.bitCount(unseen); n < count; n++) {
                  this.link(group, firstPiece + n, l);
               }
               group.add(rest.count * 6, 0, this.arena.firstIndex(rest), instance);
               this.draws++;
               culler.hiddenPieceFaces += rest.count;
            }
            if (indexCount == 0) {
               continue;
            }
            boolean hide = state == SectionCuller.HIDE_AND_TEST && !layer.translucent();
            int bucket = hide ? l + layerCount : l;
            DrawGroup group = this.group(bucket, vertexBuffer, indexBuffer, indexType, ordered && layer.translucent());
            this.draws++;
            if (hide) {
               this.link(group, box, l);
            } else {
               this.drawnFaces += indexCount / 6;
            }
            if (culling && !layer.translucent() && mesh.titanium$hidden()) {
               culler.hiddenFaces += indexCount / 6;
            }
            group.add(indexCount, hide ? 0 : 1, firstIndex, instance);
         }
      }
      return largest;
   }

   private boolean split(FaceList list, int mask, int unseen, float x, float y, float z, float margin) {
      list.split();
      return this.arena.resolve(list.seen, mask, FaceBins.ALL_PIECES & ~unseen, x, y, z, margin) && this.arena.resolve(list.unseen, mask, unseen, x, y, z, margin);
   }

   private static float farthest(float x, float y, float z) {
      float dx = Math.max(Math.abs(x), Math.abs(x - SECTION_SIZE));
      float dy = Math.max(Math.abs(y), Math.abs(y - SECTION_SIZE));
      float dz = Math.max(Math.abs(z), Math.abs(z - SECTION_SIZE));
      return dx * dx + dy * dy + dz * dz;
   }

   private void link(DrawGroup group, int box, int layer) {
      if (this.links == this.linkGroup.length) {
         this.linkGroup = Arrays.copyOf(this.linkGroup, this.links * 2);
         this.linkData = Arrays.copyOf(this.linkData, this.links * 4);
      }
      this.linkGroup[this.links] = group;
      this.linkData[this.links * 2] = box * SectionTester.BOX_SIZE + 24 + layer * 4;
      this.linkData[this.links * 2 + 1] = group.count;
      this.links++;
   }

   private DrawGroup group(int layer, GpuBuffer vertexBuffer, GpuBuffer indexBuffer, IndexType indexType, boolean ordered) {
      List<DrawGroup> list = this.groups.get(layer);
      int count = this.used[layer];
      if (ordered) {
         if (count != 0) {
            DrawGroup last = list.get(count - 1);
            if (last.matches(vertexBuffer, indexBuffer, indexType)) {
               return last;
            }
         }
      } else {
         for (int i = 0; i < count; i++) {
            DrawGroup group = list.get(i);
            if (group.matches(vertexBuffer, indexBuffer, indexType)) {
               return group;
            }
         }
      }
      DrawGroup group;
      if (count == list.size()) {
         group = new DrawGroup();
         list.add(group);
      } else {
         group = list.get(count);
      }
      this.used[layer] = count + 1;
      group.begin(vertexBuffer, indexBuffer, indexType);
      return group;
   }

   private ChunkSectionsToRender upload(GpuBufferSlice terrainTransform, GpuBufferSlice fastTransform, boolean supersampled, int largest, boolean ordered) {
      long infoBytes = this.infos.size();
      if (infoBytes == 0L) {
         EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> none = new EnumMap<>(ChunkSectionLayer.class);
         for (ChunkSectionLayer layer : LAYERS) {
            none.put(layer, List.of());
         }
         return new ChunkSectionsToRender.DrawIndirect(terrainTransform, none, largest, new GpuBufferSlice(null, 0L, 0L));
      }
      int tests = this.culler.count;
      boolean split = this.links != 0;
      long testBytes = tests * (long) SectionTester.BOX_SIZE;
      long commandStart = infoBytes + 15L & -16L;
      long staticEnd = commandStart;
      long resultEnd = (tests + 1) * 4L + 15L & -16L;
      for (int bucket = 0; bucket < this.used.length; bucket++) {
         boolean marked = bucket >= LAYERS.length;
         List<DrawGroup> list = this.groups.get(bucket);
         boolean reversed = this.isReversed(bucket, ordered);
         int count = this.used[bucket];
         for (int g = 0; g < count; g++) {
            DrawGroup group = list.get(reversed ? count - 1 - g : g);
            if (marked) {
               group.base = resultEnd;
               resultEnd += group.commands.size();
            } else {
               group.base = staticEnd;
               staticEnd += group.commands.size();
            }
         }
      }
      long boxStart = staticEnd;
      boolean direct = Switches.direct && Tuner.directDraws() && DirectDraws.preferred();
      if (direct) {
         this.direct.clear();
         this.direct.reserve(Math.max(64L, boxStart - commandStart));
      }
      long total = staticEnd + testBytes;
      GpuBufferSlice results = tests == 0 ? null : this.culler.allocate(resultEnd);
      long base = this.allocate(total);
      GpuBuffer buffer = this.ring.currentBuffer();
      EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> first = new EnumMap<>(ChunkSectionLayer.class);
      EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> second = split ? new EnumMap<>(ChunkSectionLayer.class) : null;
      try (GpuBufferSlice.MappedView view = buffer.slice(base, total).map(false, true);
           GpuBufferSlice.MappedView resultView = results == null ? null : results.map(false, true)) {
         long address = MemoryUtil.memAddress(view.data());
         long resultAddress = resultView == null ? 0L : MemoryUtil.memAddress(resultView.data());
         this.infos.copyTo(address);
         if (tests != 0) {
            MemoryUtil.memSet(resultAddress, 0, (tests + 1) * 4L);
            long boxes = this.culler.boxes.address();
            for (int i = 0; i < this.links; i++) {
               MemoryUtil.memPutInt(boxes + this.linkData[i * 2], this.linkGroup[i].instanceCountWord(this.linkData[i * 2 + 1]));
               this.linkGroup[i] = null;
            }
            this.culler.boxes.copyTo(address + boxStart);
         }
         for (int bucket = 0; bucket < this.used.length; bucket++) {
            boolean marked = bucket >= LAYERS.length;
            boolean reversed = this.isReversed(bucket, ordered);
            List<DrawGroup> list = this.groups.get(bucket);
            int count = this.used[bucket];
            List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect> output = new ArrayList<>(count);
            for (int g = 0; g < count; g++) {
               DrawGroup group = list.get(reversed ? count - 1 - g : g);
               long bytes = group.commands.size();
               group.write((marked ? resultAddress : address) + group.base, reversed);
               if (direct && !marked) {
                  group.write(this.direct.address() + group.base - commandStart, reversed);
               }
               output.add(
                  new ChunkSectionsToRender.GpuMultiDrawIndexedIndirect(
                     group.vertexBuffer.slice(), group.indexBuffer != null ? group.indexBuffer.slice() : null, group.indexType,
                     marked ? results.buffer().slice(results.offset() + group.base, bytes) : buffer.slice(base + group.base, bytes), group.count
                  )
               );
               group.release();
            }
            if (bucket < LAYERS.length) {
               first.put(LAYERS[bucket], output);
            } else if (split) {
               second.put(LAYERS[bucket - LAYERS.length], output);
            }
         }
      }
      GpuBufferSlice infoSlice = buffer.slice(base, infoBytes);
      if (direct) {
         DirectDraws.publish(buffer.slice(base + commandStart, boxStart - commandStart), this.direct.address());
      }
      ChunkSectionsToRender result = sections(terrainTransform, fastTransform, supersampled, first, largest, infoSlice);
      if (tests != 0) {
         ChunkSectionsToRender rest = split ? sections(terrainTransform, fastTransform, supersampled, second, largest, infoSlice) : null;
         this.pending = new Pending(result, rest, buffer.slice(base + boxStart, testBytes), tests, results);
      }
      return result;
   }

   private static ChunkSectionsToRender sections(
      GpuBufferSlice terrainTransform, GpuBufferSlice fastTransform, boolean supersampled,
      EnumMap<ChunkSectionLayer, List<ChunkSectionsToRender.GpuMultiDrawIndexedIndirect>> groups, int largest, GpuBufferSlice infos
   ) {
      ChunkSectionsToRender.DrawIndirect sections = new ChunkSectionsToRender.DrawIndirect(terrainTransform, groups, largest, infos);
      ((FastTerrain) (Object) sections).titanium$fastTransform(fastTransform, supersampled);
      return sections;
   }

   private boolean isReversed(int bucket, boolean ordered) {
      return ordered && LAYERS[bucket % LAYERS.length].translucent();
   }

   public ChunkSectionsToRender afterOpaque(ChunkSectionsToRender drawn, RenderPass pass) {
      Pending pending = this.pending;
      if (pending == null || pending.first != drawn) {
         return null;
      }
      this.pending = null;
      SectionTester.test(pass, pending.boxes, pending.tests, pending.results, FrameView.clip(), DEPTH_BIAS, pending.rest != null);
      return pending.rest;
   }

   private record Pending(ChunkSectionsToRender first, ChunkSectionsToRender rest, GpuBufferSlice boxes, int tests, GpuBufferSlice results) {
   }

   private long allocate(long bytes) {
      long start = this.offset + 255L & -256L;
      if (this.ring == null || start + bytes > this.ring.size()) {
         int size = Math.toIntExact(Math.max(1L << 17, Long.highestOneBit(Math.max(1L, (start + bytes) * 2L - 1L)) << 1));
         if (this.ring != null) {
            this.retired.add(this.ring);
            size = Math.max(size, this.ring.size());
         }
         this.ring = new MappableRingBuffer(() -> "Titanium terrain draws", USAGE, size);
         start = 0L;
      }
      this.offset = start + bytes;
      return start;
   }

   public void endFrame() {
      if (this.ring != null && this.offset != 0L) {
         this.ring.rotate();
         this.offset = 0L;
      }
      if (!this.retired.isEmpty()) {
         this.retired.forEach(MappableRingBuffer::close);
         this.retired.clear();
      }
      if (!this.complete) {
         this.arena.endFrame(this.built);
      }
      this.culler.endFrame();
      DirectDraws.clear();
      this.built = false;
   }

   public void close() {
      this.arena.close();
      this.culler.close();
      this.retired.forEach(MappableRingBuffer::close);
      this.retired.clear();
      if (this.ring != null) {
         this.ring.close();
         this.ring = null;
      }
      this.offset = 0L;
   }

   int hiddenPieceFaces() {
      return this.culler.hiddenPieceFaces;
   }

   int hiddenCandidates() {
      return this.culler.hiddenFaces;
   }

   public String describe() {
      return String.format(
         Locale.ROOT,
         "sections drawn %d of %d, draws %d, faces drawn %d of %d (%.1f%% skipped), %s, %s",
         this.sections, this.visited, this.draws, this.drawnFaces, this.totalFaces,
         this.totalFaces == 0 ? 0.0 : 100.0 * (this.totalFaces - this.drawnFaces) / this.totalFaces, this.arena.describe(), this.culler.describe()
      );
   }
}
