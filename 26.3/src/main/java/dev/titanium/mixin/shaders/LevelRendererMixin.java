package dev.titanium.mixin.shaders;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.far.FarTerrain;
import dev.titanium.shaders.HandRenderer;
import dev.titanium.shaders.Shaders;
import dev.titanium.shaders.SkyPainter;
import dev.titanium.shaders.WorldPass;
import java.util.function.Supplier;
import java.util.Optional;
import java.util.OptionalDouble;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.ViewArea;
import org.joml.Vector4f;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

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
   private SkyRenderer skyRenderer;
   @Unique
   private Vector4f titanium$fogColor;
   @Unique
   private GpuBufferSlice titanium$skyFog;

   @Inject(method = "render", at = @At("HEAD"))
   private void titanium$begin(CallbackInfo ci, @Local(argsOnly = true) Vector4f fogColor) {
      RenderTarget target = this.gameRenderer.mainRenderTarget();
      Shaders.beginFrame(target.width, target.height);
      this.titanium$fogColor = fogColor;
      this.titanium$skyFog = null;
      if (Shaders.isActive()) {
         this.optionsRenderState.improvedTransparency = false;
         this.levelRenderState.shouldUseMultiDrawIndirectForTerrain = true;
         if (Shaders.renderer().pack.properties.get("clouds", "").equals("off")) {
            this.optionsRenderState.cloudStatus = CloudStatus.OFF;
         }
      }
   }

   @WrapOperation(
      method = "lambda$addSkyPass$0",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/SkyRenderer;render(Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lnet/minecraft/client/renderer/state/level/SkyRenderState;)V"
      )
   )
   private void titanium$sky(SkyRenderer renderer, GpuBufferSlice fog, SkyRenderState state, Operation<Void> original) {
      if (Shaders.isActive()) {
         this.titanium$skyFog = fog;
      } else {
         original.call(renderer, fog, state);
      }
   }

   @WrapOperation(
      method = "lambda$addMainPass$0",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"
      )
   )
   private RenderPass titanium$open(
      CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor, GpuTextureView depth, OptionalDouble clearDepth,
      Operation<RenderPass> original, @Local(argsOnly = true) FeatureRenderDispatcher.PreparedFrame features, @Local(argsOnly = true) GpuBufferSlice fog
   ) {
      if (Shaders.isActive()) {
         RenderPass pass = WorldPass.begin(
            this.levelRenderState, this.optionsRenderState, this.viewArea, this.sectionRenderDispatcher, this.chunkLayerSampler, features, this.titanium$fogColor
         );
         if (pass != null) {
            if (this.titanium$skyFog != null) {
               RenderSystem.setShaderFog(this.titanium$skyFog);
               ((SkyPainter) this.skyRenderer).titanium$paint(pass, this.levelRenderState.skyRenderState);
               RenderSystem.setShaderFog(fog);
            }
            return pass;
         }
      }
      return original.call(encoder, label, color, clearColor, depth, clearDepth);
   }

   @WrapOperation(
      method = "lambda$addMainPass$0",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/LevelRenderer;executeClassicTransparency(Lnet/minecraft/client/renderer/chunk/ChunkSectionsToRender;Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;Lcom/mojang/renderpearl/api/commands/RenderPass;)V"
      )
   )
   private void titanium$translucent(
      LevelRenderer renderer, ChunkSectionsToRender sections, FeatureRenderDispatcher.PreparedFrame features, RenderPass pass, Operation<Void> original
   ) {
      if (!Shaders.isActive()) {
         original.call(renderer, sections, features, pass);
         return;
      }
      pass.close();
      try {
         Shaders.renderer().beforeHand();
         ((HandRenderer) this.gameRenderer).titanium$drawHand();
         try (RenderPass next = Shaders.renderer().openTranslucent()) {
            FarTerrain.drawWater(next);
            original.call(renderer, sections, features, next);
         }
         Shaders.renderer().finish(this.gameRenderer.mainRenderTarget());
      } catch (RuntimeException e) {
         Shaders.fail(e);
      }
   }
}
