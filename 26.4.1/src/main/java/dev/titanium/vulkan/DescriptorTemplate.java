package dev.titanium.vulkan;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.backend.vulkan.VulkanDevice;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import com.mojang.renderpearl.util.TextureViewAndSampler;
import java.util.List;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

public final class DescriptorTemplate {
   private static final int INFO_SIZE = 32;
   private static final int BUFFER = 0;
   private static final int IMAGE = 1;
   private static final int TEXEL = 2;
   private static final int INPUT = 3;
   private final int count;
   private final int[] bindings;
   private final int[] kinds;
   private final int[] formats;
   private long memory;
   private final long writes;
   private final long scratch;
   private final long infos;

   public DescriptorTemplate(List<CompiledRenderPipeline.CreateInfo.Uniform> uniforms) {
      this.count = uniforms.size();
      this.bindings = new int[this.count];
      this.kinds = new int[this.count];
      this.formats = new int[this.count];
      long writeBytes = (long) VkWriteDescriptorSet.SIZEOF * Math.max(1, this.count);
      this.memory = MemoryUtil.nmemCallocChecked(1L, writeBytes * 2L + (long) INFO_SIZE * Math.max(1, this.count));
      this.writes = this.memory;
      this.scratch = this.memory + writeBytes;
      this.infos = this.scratch + writeBytes;
      for (int i = 0; i < this.count; i++) {
         CompiledRenderPipeline.CreateInfo.Uniform uniform = uniforms.get(i);
         this.bindings[i] = uniform.binding();
         long write = this.writes + (long) i * VkWriteDescriptorSet.SIZEOF;
         long info = this.infos + (long) i * INFO_SIZE;
         VkWriteDescriptorSet.nsType(write, 35);
         VkWriteDescriptorSet.ndstBinding(write, uniform.binding());
         VkWriteDescriptorSet.ndescriptorCount(write, 1);
         UniformType type = uniform.type();
         if (type == UniformType.UNIFORM_BUFFER) {
            this.kinds[i] = BUFFER;
            VkWriteDescriptorSet.ndescriptorType(write, 6);
            MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PBUFFERINFO, info);
         } else if (type == UniformType.COMBINED_IMAGE_SAMPLER) {
            this.kinds[i] = IMAGE;
            VkWriteDescriptorSet.ndescriptorType(write, 1);
            MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PIMAGEINFO, info);
            MemoryUtil.memPutInt(info + VkDescriptorImageInfo.IMAGELAYOUT, 1);
         } else if (type == UniformType.TEXEL_BUFFER) {
            this.kinds[i] = TEXEL;
            this.formats[i] = BufferViews.format(uniform.gpuFormat());
            VkWriteDescriptorSet.ndescriptorType(write, 4);
            MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PTEXELBUFFERVIEW, info);
         } else {
            this.kinds[i] = INPUT;
            VkWriteDescriptorSet.ndescriptorType(write, 10);
            MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PIMAGEINFO, info);
            MemoryUtil.memPutInt(info + VkDescriptorImageInfo.IMAGELAYOUT, 1);
         }
      }
   }

   public int update(VulkanDevice device, List<?> values, boolean full) {
      int changed = 0;
      for (int i = 0; i < this.count; i++) {
         Object value = values.get(this.bindings[i]);
         if (value == null) {
            throw new IllegalStateException("Missing uniform binding(" + this.bindings[i] + ")");
         }
         long info = this.infos + (long) i * INFO_SIZE;
         boolean dirty = full;
         switch (this.kinds[i]) {
            case BUFFER -> {
               GpuBufferSlice slice = (GpuBufferSlice) value;
               dirty |= put(info + VkDescriptorBufferInfo.BUFFER, ((VulkanGpuBuffer) slice.buffer()).vkBuffer());
               dirty |= put(info + VkDescriptorBufferInfo.OFFSET, slice.offset());
               dirty |= put(info + VkDescriptorBufferInfo.RANGE, slice.length());
            }
            case IMAGE -> {
               TextureViewAndSampler binding = (TextureViewAndSampler) value;
               dirty |= put(info + VkDescriptorImageInfo.SAMPLER, ((VulkanGpuSampler) binding.sampler()).vkSampler());
               dirty |= put(info + VkDescriptorImageInfo.IMAGEVIEW, ((VulkanGpuTextureView) binding.view()).vkImageView());
            }
            case TEXEL -> dirty |= put(info, BufferViews.get(device, (GpuBufferSlice) value, this.formats[i]));
            default -> dirty |= put(info + VkDescriptorImageInfo.IMAGEVIEW, ((VulkanGpuTextureView) value).vkImageView());
         }
         if (dirty) {
            if (!full) {
               MemoryUtil.memCopy(this.writes + (long) i * VkWriteDescriptorSet.SIZEOF, this.scratch + (long) changed * VkWriteDescriptorSet.SIZEOF, VkWriteDescriptorSet.SIZEOF);
            }
            changed++;
         }
      }
      return changed;
   }

   private static boolean put(long address, long value) {
      if (MemoryUtil.memGetLong(address) == value) {
         return false;
      }
      MemoryUtil.memPutLong(address, value);
      return true;
   }

   public long address(boolean full) {
      return full ? this.writes : this.scratch;
   }

   public void free() {
      if (this.memory != 0L) {
         MemoryUtil.nmemFree(this.memory);
         this.memory = 0L;
      }
   }
}
