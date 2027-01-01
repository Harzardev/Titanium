package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.frontend.shaders.PipelineBuilder;
import org.lwjgl.util.spvc.Spv;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PipelineBuilder.class)
abstract class PipelineBuilderMixin {
   @ModifyExpressionValue(
      method = "generateBackendCreateInfo", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/api/SpvModule$Reflection$Type;dimensions()I")
   )
   private int titanium$volumes(int dimensions) {
      return dimensions == Spv.SpvDim3D ? Spv.SpvDim2D : dimensions;
   }
}
