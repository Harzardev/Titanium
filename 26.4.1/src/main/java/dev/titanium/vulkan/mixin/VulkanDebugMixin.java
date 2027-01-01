package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanDebug;
import dev.titanium.core.config.Option;
import java.util.function.Supplier;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VulkanDebug.Enabled.class)
abstract class VulkanDebugMixin {
   @Unique
   private static final boolean TITANIUM$LABELS = Option.DEBUG_LABELS.on();

   @Inject(method = "beginDebugGroup", at = @At("HEAD"), cancellable = true)
   private void titanium$begin(VkCommandBuffer buffer, Supplier<String> label, CallbackInfo ci) {
      if (!TITANIUM$LABELS) {
         ci.cancel();
      }
   }

   @Inject(method = "endDebugGroup", at = @At("HEAD"), cancellable = true)
   private void titanium$end(VkCommandBuffer buffer, CallbackInfo ci) {
      if (!TITANIUM$LABELS) {
         ci.cancel();
      }
   }
}
