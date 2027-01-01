package dev.titanium.mixin.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.titanium.shaders.Shaders;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSystem.class)
abstract class RenderSystemMixin {
   @Inject(method = "getCompiledPipelineNullable", at = @At("HEAD"), cancellable = true)
   private static void titanium$shaderPack(RenderPipeline pipeline, CallbackInfoReturnable<CompiledRenderPipeline> cir) {
      if (Shaders.isActive() && Shaders.renderer().isDrawing()) {
         cir.setReturnValue(Shaders.renderer().pipeline(pipeline));
      }
   }
}
