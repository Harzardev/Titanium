package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTextureView;
import dev.titanium.vulkan.VolumeTexture;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkImageViewCreateInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanGpuTextureView.class)
abstract class VulkanGpuTextureViewMixin {
   @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkImageViewCreateInfo;viewType(I)Lorg/lwjgl/vulkan/VkImageViewCreateInfo;"))
   private VkImageViewCreateInfo titanium$volume(
      VkImageViewCreateInfo info, int type, Operation<VkImageViewCreateInfo> original, @Local(argsOnly = true) VulkanGpuTexture texture
   ) {
      return original.call(info, ((VolumeTexture) texture).titanium$isVolume() ? VK10.VK_IMAGE_VIEW_TYPE_3D : type);
   }
}
