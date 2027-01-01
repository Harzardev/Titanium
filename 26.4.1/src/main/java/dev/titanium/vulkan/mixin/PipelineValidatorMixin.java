package dev.titanium.vulkan.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.frontend.shaders.PipelineValidator;
import org.lwjgl.util.spvc.Spv;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PipelineValidator.class)
abstract class PipelineValidatorMixin {
   @ModifyExpressionValue(method = "validatePipelineCreateInfo", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/pipeline/SpvModule$Reflection$Type;dimensions()I"))
   private static int titanium$volumes(int dimensions) {
      return dimensions == Spv.SpvDim3D ? Spv.SpvDim2D : dimensions;
   }
}
