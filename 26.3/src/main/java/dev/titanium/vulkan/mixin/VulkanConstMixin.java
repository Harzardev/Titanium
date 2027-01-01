package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.backend.vulkan.VulkanConst;
import org.lwjgl.vulkan.VK10;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanConst.class)
abstract class VulkanConstMixin {
   @ModifyReturnValue(method = "bufferUsageToVk", at = @At("RETURN"))
   private static int titanium$usage(int original, int usage) {
      return (usage & GpuBuffer.USAGE_INDIRECT_PARAMETERS) != 0 ? original | VK10.VK_BUFFER_USAGE_STORAGE_BUFFER_BIT : original;
   }
}
