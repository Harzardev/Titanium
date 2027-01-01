package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanGpuSurface;
import dev.titanium.core.config.Switches;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(VulkanGpuSurface.class)
abstract class VulkanGpuSurfaceMixin {
   @ModifyArg(
      method = "blitFromTexture",
      at = @At(value = "INVOKE", target = "Lorg/lwjgl/vulkan/VkMemoryBarrier2$Buffer;dstAccessMask(J)Lorg/lwjgl/vulkan/VkMemoryBarrier2$Buffer;")
   )
   private long titanium$access(long original) {
      return Switches.coalesce ? 0L : original;
   }
}
