package dev.titanium.vulkan;

import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import org.lwjgl.vulkan.VK10;

public final class ViewCache {
   private static final int LIMIT = 8;
   private final long[] offsets = new long[LIMIT];
   private final long[] lengths = new long[LIMIT];
   private final long[] views = new long[LIMIT];
   private final int[] formats = new int[LIMIT];
   private int count;

   public long find(long offset, long length, int format) {
      for (int i = 0; i < this.count; i++) {
         if (this.offsets[i] == offset && this.lengths[i] == length && this.formats[i] == format) {
            return this.views[i];
         }
      }
      return 0L;
   }

   public boolean store(long offset, long length, int format, long view) {
      if (this.count == LIMIT) {
         return false;
      }
      this.offsets[this.count] = offset;
      this.lengths[this.count] = length;
      this.formats[this.count] = format;
      this.views[this.count++] = view;
      return true;
   }

   public void destroy(VulkanDevice device) {
      for (int i = 0; i < this.count; i++) {
         VK10.vkDestroyBufferView(device.vkDevice(), this.views[i], null);
      }
      this.count = 0;
   }
}
