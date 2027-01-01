package dev.titanium.vulkan;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkCommandBuffer;

public final class DirectDraws {
   private static final int COMMAND_SIZE = 20;
   private static final int LISTS = 2;
   private static final GpuBuffer[] BUFFERS = new GpuBuffer[LISTS];
   private static final long[] STARTS = new long[LISTS];
   private static final long[] ENDS = new long[LISTS];
   private static final long[] ADDRESSES = new long[LISTS];
   private static int published;
   private static int matched;
   private static boolean preferred;

   private DirectDraws() {
   }

   public static boolean preferred() {
      return preferred;
   }

   public static void setPreferred(boolean value) {
      preferred = value;
   }

   public static void publish(GpuBufferSlice commands, long memory) {
      if (published < LISTS) {
         BUFFERS[published] = commands.buffer();
         STARTS[published] = commands.offset();
         ENDS[published] = commands.offset() + commands.length();
         ADDRESSES[published] = memory;
         published++;
      }
   }

   public static void clear() {
      for (int i = 0; i < published; i++) {
         BUFFERS[i] = null;
      }
      published = 0;
   }

   public static boolean covers(GpuBufferSlice commands) {
      for (int i = 0; i < published; i++) {
         if (commands.buffer() == BUFFERS[i] && commands.offset() >= STARTS[i] && commands.offset() + commands.length() <= ENDS[i]) {
            matched = i;
            return true;
         }
      }
      return false;
   }

   public static void draw(VkCommandBuffer target, GpuBufferSlice commands, int count) {
      long p = ADDRESSES[matched] + commands.offset() - STARTS[matched];
      for (int i = 0; i < count; i++) {
         VK10.vkCmdDrawIndexed(
            target, MemoryUtil.memGetInt(p), MemoryUtil.memGetInt(p + 4L), MemoryUtil.memGetInt(p + 8L), MemoryUtil.memGetInt(p + 12L),
            MemoryUtil.memGetInt(p + 16L)
         );
         p += COMMAND_SIZE;
      }
   }
}
