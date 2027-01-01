package dev.titanium.mixin.shaders;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.shaders.HandRenderer;
import dev.titanium.shaders.Shaders;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ProjectionMatrixBuffer;
import net.minecraft.client.renderer.RenderBuffers;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.GameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin implements HandRenderer {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   @Final
   private GameRenderState gameRenderState;
   @Shadow
   @Final
   private Projection hudProjection;
   @Shadow
   @Final
   private ProjectionMatrixBuffer hud3dProjectionMatrixBuffer;
   @Unique
   private RenderBuffers titanium$buffers;
   @Unique
   private FeatureRenderDispatcher titanium$dispatcher;
   @Unique
   private boolean titanium$drawing;
   @Unique
   private boolean titanium$drawn;

   @Shadow
   private void renderItemInHand(CameraRenderState cameraState, PlayerRenderState playerState, GpuTextureView depthTextureView) {
   }

   @Override
   public void titanium$drawHand() {
      if (this.titanium$dispatcher == null) {
         this.titanium$buffers = new RenderBuffers(1);
         this.titanium$dispatcher = new FeatureRenderDispatcher(
            this.titanium$buffers, this.minecraft.getModelManager(), this.minecraft.getAtlasManager(), this.minecraft.font, this.gameRenderState
         );
      } else {
         this.titanium$buffers.endFrame();
      }
      CameraRenderState camera = this.gameRenderState.levelRenderState.cameraRenderState;
      GpuBufferSlice projection = RenderSystem.getProjectionMatrixBuffer();
      ProjectionType type = RenderSystem.getProjectionType();
      this.hudProjection.setupPerspective(
         0.05F, camera.depthFar, camera.hudFov, this.gameRenderState.windowRenderState.width, this.gameRenderState.windowRenderState.height
      );
      RenderSystem.setProjectionMatrix(this.hud3dProjectionMatrixBuffer.getBuffer(this.hudProjection), ProjectionType.PERSPECTIVE);
      RenderSystem.getModelViewStack().pushMatrix().identity();
      this.titanium$drawing = true;
      try {
         this.renderItemInHand(camera, this.gameRenderState.levelRenderState.playerRenderState, null);
      } finally {
         this.titanium$drawing = false;
         this.titanium$drawn = true;
         RenderSystem.getModelViewStack().popMatrix();
         RenderSystem.setProjectionMatrix(projection, type);
      }
   }

   @WrapWithCondition(
      method = "render3dHud",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/GameRenderer;renderItemInHand(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lcom/mojang/renderpearl/api/textures/GpuTextureView;)V"
      )
   )
   private boolean titanium$handOnce(GameRenderer renderer, CameraRenderState camera, PlayerRenderState player, GpuTextureView depth) {
      boolean drawn = this.titanium$drawn;
      this.titanium$drawn = false;
      return !drawn;
   }

   @WrapOperation(
      method = "renderItemInHand",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;prepareFrame(Lnet/minecraft/client/renderer/SubmitNodeStorage;)Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher$PreparedFrame;"
      )
   )
   private FeatureRenderDispatcher.PreparedFrame titanium$prepare(
      FeatureRenderDispatcher dispatcher, SubmitNodeStorage storage, Operation<FeatureRenderDispatcher.PreparedFrame> original
   ) {
      return original.call(this.titanium$drawing ? this.titanium$dispatcher : dispatcher, storage);
   }

   @WrapOperation(
      method = "renderItemInHand",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/renderpearl/api/commands/CommandEncoder;createRenderPass(Ljava/util/function/Supplier;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/Optional;Lcom/mojang/renderpearl/api/textures/GpuTextureView;Ljava/util/OptionalDouble;)Lcom/mojang/renderpearl/api/commands/RenderPass;"
      )
   )
   private RenderPass titanium$pass(
      CommandEncoder encoder, Supplier<String> label, GpuTextureView color, Optional<Vector4fc> clearColor, GpuTextureView depth, OptionalDouble clearDepth,
      Operation<RenderPass> original
   ) {
      return this.titanium$drawing ? Shaders.renderer().openHand() : original.call(encoder, label, color, clearColor, depth, clearDepth);
   }

   @Inject(method = "close", at = @At("RETURN"))
   private void titanium$close(CallbackInfo ci) {
      if (this.titanium$dispatcher != null) {
         this.titanium$dispatcher.close();
         this.titanium$buffers.close();
         this.titanium$dispatcher = null;
      }
   }
}
