package dev.titanium.render;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.pipeline.IndexType;
import dev.titanium.core.memory.NativeBuffer;
import org.lwjgl.system.MemoryUtil;

final class DrawGroup {
   static final int COMMAND_SIZE = 20;
   final NativeBuffer commands = new NativeBuffer(COMMAND_SIZE * 1024L);
   GpuBuffer vertexBuffer;
   GpuBuffer indexBuffer;
   IndexType indexType;
   int count;
   long base;

   void begin(GpuBuffer vertexBuffer, GpuBuffer indexBuffer, IndexType indexType) {
      this.vertexBuffer = vertexBuffer;
      this.indexBuffer = indexBuffer;
      this.indexType = indexType;
      this.count = 0;
      this.commands.clear();
   }

   boolean matches(GpuBuffer vertexBuffer, GpuBuffer indexBuffer, IndexType indexType) {
      return this.vertexBuffer == vertexBuffer && this.indexBuffer == indexBuffer && this.indexType == indexType;
   }

   void add(int indexCount, int instanceCount, int firstIndex, int vertexOffset, int instance) {
      long p = this.commands.reserve(COMMAND_SIZE);
      MemoryUtil.memPutInt(p, indexCount);
      MemoryUtil.memPutInt(p + 4L, instanceCount);
      MemoryUtil.memPutInt(p + 8L, firstIndex);
      MemoryUtil.memPutInt(p + 12L, vertexOffset);
      MemoryUtil.memPutInt(p + 16L, instance);
      this.count++;
   }

   void write(long destination, boolean reversed) {
      if (!reversed) {
         this.commands.copyTo(destination);
         return;
      }
      long source = this.commands.address() + (long) (this.count - 1) * COMMAND_SIZE;
      for (int i = 0; i < this.count; i++) {
         MemoryUtil.memPutLong(destination, MemoryUtil.memGetLong(source));
         MemoryUtil.memPutLong(destination + 8L, MemoryUtil.memGetLong(source + 8L));
         MemoryUtil.memPutInt(destination + 16L, MemoryUtil.memGetInt(source + 16L));
         destination += COMMAND_SIZE;
         source -= COMMAND_SIZE;
      }
   }

   int instanceCountWord(int command) {
      return (int) (this.base + (long) command * COMMAND_SIZE + 4L >> 2);
   }

   void release() {
      this.vertexBuffer = null;
      this.indexBuffer = null;
      this.indexType = null;
   }
}
