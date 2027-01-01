package dev.titanium.vulkan;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanUtils;
import dev.titanium.core.config.Switches;
import java.nio.LongBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkBufferViewCreateInfo;

public final class BufferViews {
   private BufferViews() {
   }

   public static int format(GpuFormat format) {
      return VulkanConst.toVk(format);
   }

   public static long get(VulkanDevice device, GpuBufferSlice slice, int format) {
      VulkanGpuBuffer buffer = (VulkanGpuBuffer) slice.buffer();
      ViewCache cache = Switches.bufferViews && buffer instanceof ViewCacheHolder holder ? holder.titanium$viewCache() : null;
      if (cache != null) {
         long cached = cache.find(slice.offset(), slice.length(), format);
         if (cached != 0L) {
            return cached;
         }
      }
      long view = create(device, buffer.vkBuffer(), slice.offset(), slice.length(), format);
      if (cache == null || !cache.store(slice.offset(), slice.length(), format, view)) {
         device.createCommandEncoder().queueForDestroy(() -> VK10.vkDestroyBufferView(device.vkDevice(), view, null));
      }
      return view;
   }

   private static long create(VulkanDevice device, long buffer, long offset, long length, int format) {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         VkBufferViewCreateInfo info = VkBufferViewCreateInfo.calloc(stack).sType$Default().buffer(buffer).offset(offset).range(length).format(format);
         LongBuffer pointer = stack.callocLong(1);
         VulkanUtils.crashIfFailure(device, VK10.vkCreateBufferView(device.vkDevice(), info, null, pointer), "Couldn't create buffer view for texel buffer");
         return pointer.get(0);
      }
   }
}
