package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.backend.vulkan.checkpoints.CheckpointExtension;
import dev.titanium.core.config.Switches;
import java.util.function.Supplier;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "com.mojang.renderpearl.backend.vulkan.checkpoints.AbstractCheckpointStorage")
abstract class CheckpointStorageMixin {
   @Inject(
      method = "recordCheckpoint(Lorg/lwjgl/vulkan/VkCommandBuffer;Lcom/mojang/renderpearl/backend/vulkan/checkpoints/CheckpointExtension$CheckpointType;Ljava/util/function/Supplier;)V",
      at = @At("HEAD"),
      cancellable = true
   )
   private void titanium$record(VkCommandBuffer commands, CheckpointExtension.CheckpointType type, Supplier<String> label, CallbackInfo ci) {
      if (!Switches.markers) {
         ci.cancel();
      }
   }
}
