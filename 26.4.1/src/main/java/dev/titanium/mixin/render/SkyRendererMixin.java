package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import dev.titanium.render.LateSky;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin {
   @WrapOperation(
      method = {"renderSkyDisc", "renderSkyOccluder", "drawCelestialBody", "renderStars", "renderSunriseAndSunset", "renderEndSky"},
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/systems/RenderSystem;getCompiledPipeline(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Subpass;)Lcom/mojang/renderpearl/api/pipeline/CompiledRenderPipeline;"
      )
   )
   private CompiledRenderPipeline titanium$behind(RenderPipeline pipeline, RenderPassLayout.Subpass subpass, Operation<CompiledRenderPipeline> original) {
      return LateSky.expect(original.call(LateSky.behind(pipeline), subpass));
   }
}
