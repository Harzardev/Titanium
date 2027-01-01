package dev.titanium.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.TlsfAllocator;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import dev.titanium.core.geometry.FaceBins;
import dev.titanium.core.memory.NativeBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.lwjgl.system.MemoryUtil;

public final class FaceListArena {
   private static final ConcurrentLinkedQueue<FaceList> RELEASED = new ConcurrentLinkedQueue<>();
   private static final long INITIAL_CAPACITY = 8L << 20;
   private static final long MAX_CAPACITY = 128L << 20;
   private static final int ALIGNMENT = 32;
   private static final int FACES_PER_FRAME = 1 << 16;
   private static final int STALE_FRAMES = 600;
   private static final float SLACK = 1.5F;
   private final List<FaceList> live = new ArrayList<>();
   private final NativeBuffer scratch = new NativeBuffer(1L << 16);
   private GpuBuffer buffer;
   private TlsfAllocator allocator;
   private long capacity;
   private int sequentialFirstIndex;
   private int generation;
   private int frame;
   private int budget;
   private int lastEviction;
   private boolean full;

   public static void release(FaceList list) {
      RELEASED.add(list);
   }

   void begin() {
      this.frame++;
      this.budget = FACES_PER_FRAME;
      if (this.buffer == null) {
         this.create(INITIAL_CAPACITY);
      } else if (this.full && this.capacity < MAX_CAPACITY) {
         this.create(this.capacity * 2L);
      }
      this.full = false;
   }

   void endFrame(boolean used) {
      this.drain();
      if (!used && this.buffer != null && this.live.isEmpty()) {
         this.close();
      }
   }

   private void drain() {
      FaceList list;
      while ((list = RELEASED.poll()) != null) {
         this.free(list);
         if (list.seen != null) {
            this.free(list.seen);
            this.free(list.unseen);
         }
      }
   }

   private void create(long capacity) {
      this.close();
      this.capacity = capacity;
      this.buffer = RenderSystem.getDevice().createBuffer(() -> "Titanium face lists", GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_COPY_DST, capacity);
      this.allocator = new TlsfAllocator(new TlsfAllocator.Heap(capacity));
      long bytes = (long) FaceBins.MAX_INDEXED_FACES * FaceBins.BYTES_PER_FACE;
      long offset = this.allocator.allocate(bytes, ALIGNMENT).getOffsetFromHeap();
      this.sequentialFirstIndex = (int) (offset >> 1);
      this.scratch.clear();
      long address = this.scratch.reserve(bytes);
      FaceBins.writeSequential(address, FaceBins.MAX_INDEXED_FACES);
      this.upload(offset, address, bytes);
   }

   void close() {
      for (FaceList list : this.live) {
         list.allocation = null;
         list.built = false;
         list.slot = -1;
      }
      this.live.clear();
      if (this.buffer != null) {
         this.buffer.close();
         this.buffer = null;
         this.allocator = null;
         this.capacity = 0L;
      }
      this.generation++;
      this.full = false;
   }

   GpuBuffer buffer() {
      return this.buffer;
   }

   int sequentialFirstIndex() {
      return this.sequentialFirstIndex;
   }

   int firstIndex(FaceList list) {
      return list.allocation == null ? 0 : (int) (list.allocation.getOffsetFromHeap() >> 1);
   }

   boolean resolve(FaceList list, int mask, int pieces, float x, float y, float z, float margin) {
      list.lastUsed = this.frame;
      boolean covers = list.built && list.generation == this.generation && list.pieces == pieces && (mask & ~list.mask) == 0;
      if (covers && list.mask == mask) {
         return true;
      }
      int wanted = list.bins.visibleMask(x, y, z, margin + SLACK);
      if (covers && (list.mask & ~wanted) == 0) {
         return true;
      }
      if (wanted == list.bins.present && pieces == FaceBins.ALL_PIECES) {
         this.free(list);
         return false;
      }
      return this.build(list, wanted, pieces) || covers;
   }

   private boolean build(FaceList list, int mask, int pieces) {
      int count = list.bins.count(mask, pieces);
      if (this.budget < count) {
         return false;
      }
      if (count == 0) {
         this.free(list);
         this.remember(list, mask, pieces, 0);
         return true;
      }
      long bytes = (long) count * FaceBins.BYTES_PER_FACE;
      TlsfAllocator.Allocation allocation = this.allocator.allocate(bytes, ALIGNMENT);
      if (allocation == null) {
         if (!this.evict()) {
            this.full = true;
            return false;
         }
         allocation = this.allocator.allocate(bytes, ALIGNMENT);
         if (allocation == null) {
            this.full = true;
            return false;
         }
      }
      this.budget -= count;
      this.free(list);
      list.allocation = allocation;
      this.remember(list, mask, pieces, count);
      list.slot = this.live.size();
      this.live.add(list);
      this.scratch.clear();
      long address = this.scratch.reserve(bytes);
      list.bins.writeIndices(address, mask, pieces);
      this.upload(allocation.getOffsetFromHeap(), address, bytes);
      return true;
   }

   private void remember(FaceList list, int mask, int pieces, int count) {
      list.built = true;
      list.mask = mask;
      list.pieces = pieces;
      list.count = count;
      list.generation = this.generation;
   }

   private void upload(long offset, long address, long bytes) {
      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.buffer.slice(offset, bytes), MemoryUtil.memByteBuffer(address, (int) bytes));
   }

   private boolean evict() {
      if (this.frame - this.lastEviction < STALE_FRAMES / 4) {
         return false;
      }
      this.lastEviction = this.frame;
      boolean freed = false;
      for (int i = this.live.size() - 1; i >= 0; i--) {
         FaceList list = this.live.get(i);
         if (this.frame - list.lastUsed > STALE_FRAMES) {
            this.free(list);
            freed = true;
         }
      }
      return freed;
   }

   private void free(FaceList list) {
      list.built = false;
      if (list.allocation == null) {
         return;
      }
      this.allocator.free(list.allocation);
      list.allocation = null;
      FaceList last = this.live.removeLast();
      if (last != list) {
         this.live.set(list.slot, last);
         last.slot = list.slot;
      }
      list.slot = -1;
   }

   String describe() {
      long bytes = 0L;
      for (FaceList list : this.live) {
         bytes += (long) list.count * FaceBins.BYTES_PER_FACE;
      }
      return String.format(Locale.ROOT, "%d face lists, %.1f of %d MB", this.live.size(), bytes / 1048576.0, this.capacity >> 20);
   }
}
