package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import com.mojang.renderpearl.backend.vulkan.VulkanTransientMemory;
import dev.titanium.core.config.Switches;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(VulkanTransientMemory.class)
abstract class VulkanTransientMemoryMixin {
   @Shadow
   @Final
   private boolean useDeviceMemoryForMappedGpuStaging;

   @WrapOperation(
      method = "beginSubmit",
      at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/vulkan/VulkanCommandEncoder;execute(Lorg/lwjgl/vulkan/VkCommandBuffer;)V")
   )
   private void titanium$execute(VulkanCommandEncoder encoder, VkCommandBuffer commands, Operation<Void> original) {
      if (!this.useDeviceMemoryForMappedGpuStaging || !Switches.coalesce) {
         original.call(encoder, commands);
      }
   }
}
