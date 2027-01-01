package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuSampler;
import dev.titanium.vulkan.CompareSampler;
import java.nio.LongBuffer;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkAllocationCallbacks;
import org.lwjgl.vulkan.VkDevice;
import org.lwjgl.vulkan.VkSamplerCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanGpuSampler.class)
abstract class VulkanGpuSamplerMixin {
   @WrapOperation(
      method = "<init>",
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/vulkan/VK12;vkCreateSampler(Lorg/lwjgl/vulkan/VkDevice;Lorg/lwjgl/vulkan/VkSamplerCreateInfo;Lorg/lwjgl/vulkan/VkAllocationCallbacks;Ljava/nio/LongBuffer;)I"
      )
   )
   private int titanium$compare(VkDevice device, VkSamplerCreateInfo info, VkAllocationCallbacks callbacks, LongBuffer result, Operation<Integer> original) {
      if (CompareSampler.isCreating()) {
         info.compareEnable(true).compareOp(VK10.VK_COMPARE_OP_LESS_OR_EQUAL);
      }
      return original.call(device, info, callbacks, result);
   }
}
