package dev.titanium.far;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import java.nio.ByteBuffer;
import java.util.Map;
import java.util.TreeMap;

final class QuadBuffer implements AutoCloseable {
   private static final int USAGE = GpuBuffer.USAGE_COPY_DST | GpuBuffer.USAGE_COPY_SRC | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER;
   private static final int FIRST_CAPACITY = 1 << 18;
   private static final int LARGEST_CAPACITY = 1 << 23;
   private static final int UNIT = 64;
   private final TreeMap<Integer, Integer> free = new TreeMap<>();
   private GpuBuffer buffer;
   private int capacity;
   private int used;

   GpuBuffer buffer() {
      return this.buffer;
   }

   long bytes() {
      return (long) this.capacity * Mesh.QUAD;
   }

   int used() {
      return this.used;
   }

   private static int rounded(int quads) {
      return quads + UNIT - 1 & -UNIT;
   }

   int upload(ByteBuffer data) {
      int quads = rounded(data.remaining() / Mesh.QUAD), offset = this.find(quads);
      while (offset < 0) {
         if (!this.grow(quads)) {
            return -1;
         }
         offset = this.find(quads);
      }
      this.used += quads;
      RenderSystem.getDevice().createCommandEncoder().writeToBuffer(this.buffer.slice((long) offset * Mesh.QUAD, data.remaining()), data);
      return offset;
   }

   private int find(int quads) {
      for (Map.Entry<Integer, Integer> entry : this.free.entrySet()) {
         if (entry.getValue() >= quads) {
            int offset = entry.getKey(), rest = entry.getValue() - quads;
            this.free.remove(offset);
            if (rest > 0) {
               this.free.put(offset + quads, rest);
            }
            return offset;
         }
      }
      return -1;
   }

   private boolean grow(int needed) {
      int larger = Math.max(FIRST_CAPACITY, this.capacity * 2);
      while (larger - this.capacity < needed) {
         larger *= 2;
      }
      if (larger > LARGEST_CAPACITY) {
         return false;
      }
      CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
      GpuBuffer next = RenderSystem.getDevice().createBuffer(() -> "Titanium far terrain", USAGE, (long) larger * Mesh.QUAD);
      if (this.buffer != null) {
         encoder.copyToBuffer(this.buffer.slice(), next.slice(0L, this.buffer.size()));
         this.buffer.close();
      }
      this.buffer = next;
      int from = this.capacity;
      this.capacity = larger;
      this.release(from, larger - from);
      return true;
   }

   void free(int offset, int quads) {
      int size = rounded(quads);
      this.used -= size;
      this.release(offset, size);
   }

   private void release(int offset, int size) {
      Map.Entry<Integer, Integer> before = this.free.lowerEntry(offset), after = this.free.higherEntry(offset);
      int from = offset, length = size;
      if (before != null && before.getKey() + before.getValue() == offset) {
         from = before.getKey();
         length += before.getValue();
      }
      if (after != null && after.getKey() == offset + size) {
         this.free.remove(after.getKey());
         length += after.getValue();
      }
      this.free.put(from, length);
   }

   @Override
   public void close() {
      if (this.buffer != null) {
         this.buffer.close();
         this.buffer = null;
      }
      this.free.clear();
      this.capacity = 0;
      this.used = 0;
   }
}
