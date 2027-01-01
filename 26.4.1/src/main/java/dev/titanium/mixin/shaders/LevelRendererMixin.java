package dev.titanium.mixin.shaders;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.far.FarTerrain;
import dev.titanium.shaders.HandRenderer;
import dev.titanium.shaders.Shaders;
import dev.titanium.shaders.WorldPass;
import java.util.function.Supplier;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.ViewArea;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
   @Shadow
   @Final
   private GameRenderer gameRenderer;
   @Shadow
   @Final
   private LevelRenderState levelRenderState;
   @Shadow
   @Final
   private OptionsRenderState optionsRenderState;
   @Shadow
   private ViewArea viewArea;
   @Shadow
   private SectionRenderDispatcher sectionRenderDispatcher;
   @Shadow
   private GpuSampler chunkLayerSampler;
   @Shadow
   @Final
   private LevelTargetBundle targets;

   @Inject(method = "render", at = @At("HEAD"))
   private void titanium$begin(CallbackInfo ci) {
      RenderTarget target = this.gameRenderer.mainRenderTarget();
      Shaders.beginFrame(target.width, target.height);
      if (Shaders.isActive()) {
         this.optionsRenderState.improvedFog = false;
         this.optionsRenderState.improvedTransparency = false;
         this.levelRenderState.shouldUseMultiDrawIndirectForTerrain = true;
      }
   }

   @Inject(method = "shouldRenderClouds", at = @At("HEAD"), cancellable = true)
   private void titanium$clouds(CallbackInfoReturnable<Boolean> cir) {
      if (Shaders.isActive() && Shaders.renderer().pack.properties.get("clouds", "").equals("off")) {
         cir.setReturnValue(false);
      }
   }

   @WrapOperation(
      method = "lambda$addMainPass$0",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"
      )
   )
   private RenderPass titanium$open(
      CommandEncoder encoder, Supplier<String> label, RenderPassLayout layout, GpuTextureView color, Optional<Vector4fc> clearColor, GpuTextureView depth,
      OptionalDouble clearDepth, Operation<RenderPass> original, @Local(argsOnly = true) FeatureRenderDispatcher.PreparedFrame features
   ) {
      if (Shaders.isActive()) {
         RenderPass pass = WorldPass.begin(
            this.levelRenderState, this.optionsRenderState, this.viewArea, this.sectionRenderDispatcher, this.chunkLayerSampler, features, new Vector4f(clearColor.orElseThrow())
         );
         if (pass != null) {
            return pass;
         }
      }
      return original.call(encoder, label, layout, color, clearColor, depth, clearDepth);
   }

   @WrapOperation(
      method = "lambda$addMainPass$0",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/LevelRenderer;executeClassicTransparency(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender$ImprovedFogTextures;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;Z)V"
      )
   )
   private void titanium$translucent(
      LevelRenderer renderer, ChunkSectionsToRender sections, ChunkSectionsToRender.ImprovedFogTextures fog, FeatureRenderDispatcher.PreparedFrame features,
      RenderPass pass, boolean waterMask, Operation<Void> original
   ) {
      if (!Shaders.isActive()) {
         original.call(renderer, sections, fog, features, pass, waterMask);
         return;
      }
      pass.close();
      try {
         Shaders.renderer().beforeHand();
         ((HandRenderer) this.gameRenderer).titanium$drawHand();
         try (RenderPass next = Shaders.renderer().openTranslucent()) {
            next.setUniform("WaterMaskSampler", this.targets.waterMask.get().getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            FarTerrain.drawWater(next);
            original.call(renderer, sections, fog, features, next, waterMask);
         }
         Shaders.renderer().finish(this.gameRenderer.mainRenderTarget());
      } catch (RuntimeException e) {
         Shaders.fail(e);
      }
   }
}
