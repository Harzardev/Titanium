package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import dev.titanium.vulkan.VolumeTexture;
import java.nio.LongBuffer;
import org.lwjgl.PointerBuffer;
import org.lwjgl.util.vma.VmaAllocationCreateInfo;
import org.lwjgl.util.vma.VmaAllocationInfo;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VkImageCreateInfo;
import org.lwjgl.vulkan.VkImageSubresourceRange;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanGpuTexture.class)
abstract class VulkanGpuTextureMixin implements VolumeTexture {
   @Unique
   private boolean titanium$volume;

   @Override
   public boolean titanium$isVolume() {
      return this.titanium$volume;
   }

   @WrapOperation(
      method = "<init>",
      at = @At(
         value = "INVOKE",
         target = "Lorg/lwjgl/util/vma/Vma;vmaCreateImage(JLorg/lwjgl/vulkan/VkImageCreateInfo;Lorg/lwjgl/util/vma/VmaAllocationCreateInfo;Ljava/nio/LongBuffer;Lorg/lwjgl/PointerBuffer;Lorg/lwjgl/util/vma/VmaAllocationInfo;)I"
      )
   )
   private int titanium$create(
      long allocator, VkImageCreateInfo info, VmaAllocationCreateInfo allocation, LongBuffer image, PointerBuffer memory, VmaAllocationInfo result,
      Operation<Integer> original
   ) {
      if (VolumeTexture.isCreating()) {
         this.titanium$volume = true;
         info.imageType(VK10.VK_IMAGE_TYPE_3D).arrayLayers(1).extent().depth(((VulkanGpuTexture) (Object) this).getDepthOrLayers());
      }
      return original.call(allocator, info, allocation, image, memory, result);
   }

   @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkImageSubresourceRange;layerCount(I)Lorg/lwjgl/vulkan/VkImageSubresourceRange;"))
   private VkImageSubresourceRange titanium$layers(VkImageSubresourceRange range, int count, Operation<VkImageSubresourceRange> original) {
      return original.call(range, this.titanium$volume ? 1 : count);
   }
}
