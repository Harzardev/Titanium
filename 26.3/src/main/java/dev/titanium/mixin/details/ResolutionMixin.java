package dev.titanium.mixin.details;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.resource.GraphicsResourceAllocator;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.titanium.intro.Picture;
import dev.titanium.render.ResolutionScale;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
abstract class ResolutionMixin {
   @Shadow
   @Final
   private RenderTarget mainRenderTarget;

   @Inject(method = "mainRenderTarget", at = @At("HEAD"), cancellable = true)
   private void titanium$scaled(CallbackInfoReturnable<RenderTarget> cir) {
      RenderTarget scaled = ResolutionScale.current() == null ? Picture.current() : ResolutionScale.current();
      if (scaled != null) {
         cir.setReturnValue(scaled);
      }
   }

   @WrapOperation(
      method = "renderLevel",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/LevelRenderer;render(Lcom/mojang/blaze3d/resource/GraphicsResourceAllocator;ZLnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V"
      )
   )
   private void titanium$world(
      LevelRenderer renderer, GraphicsResourceAllocator allocator, boolean outline, CameraRenderState camera, GpuBufferSlice fog, Vector4f fogColor, boolean sky,
      boolean consistentDepth, Operation<Void> original
   ) {
      if (!consistentDepth) {
         ResolutionScale.begin(this.mainRenderTarget);
      }
      original.call(renderer, allocator, outline, camera, fog, fogColor, sky, consistentDepth);
      ResolutionScale.end(this.mainRenderTarget);
   }
}
