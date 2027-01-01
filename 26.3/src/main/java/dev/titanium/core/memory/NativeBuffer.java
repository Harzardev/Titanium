package dev.titanium.core.memory;

import org.lwjgl.system.MemoryUtil;

public final class NativeBuffer implements AutoCloseable {
   private long address;
   private long capacity;
   private long size;

   public NativeBuffer(long capacity) {
      this.capacity = Math.max(64L, capacity);
      this.address = MemoryUtil.nmemAllocChecked(this.capacity);
   }

   public long reserve(long bytes) {
      long offset = this.size;
      long end = offset + bytes;
      if (end > this.capacity) {
         this.grow(end);
      }
      this.size = end;
      return this.address + offset;
   }

   private void grow(long required) {
      long next = Math.max(required, this.capacity * 2L);
      this.address = MemoryUtil.nmemReallocChecked(this.address, next);
      this.capacity = next;
   }

   public void clear() {
      this.size = 0L;
   }

   public long address() {
      return this.address;
   }

   public long size() {
      return this.size;
   }

   public void copyTo(long destination) {
      if (this.size != 0L) {
         MemoryUtil.memCopy(this.address, destination, this.size);
      }
   }

   @Override
   public void close() {
      if (this.address != 0L) {
         MemoryUtil.nmemFree(this.address);
         this.address = 0L;
         this.capacity = 0L;
         this.size = 0L;
      }
   }
}
