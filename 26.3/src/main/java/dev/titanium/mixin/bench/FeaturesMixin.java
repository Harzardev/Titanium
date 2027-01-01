package dev.titanium.mixin.bench;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import dev.titanium.core.config.Switches;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticlesRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LevelRenderer.class)
abstract class FeaturesMixin {
   @Inject(
      method = {"submitEntities", "submitBlockEntities", "submitBlockDestroyAnimation", "submitTransientBlocks", "submitBlockOutline"}, at = @At("HEAD"),
      cancellable = true
   )
   private void titanium$hide(CallbackInfo ci) {
      if (Switches.isEmptyWorld()) {
         ci.cancel();
      }
   }

   @WrapWithCondition(
      method = "submitFeatures",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/state/level/ParticlesRenderState;submit(Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"
      )
   )
   private boolean titanium$particles(ParticlesRenderState particles, SubmitNodeCollector output, CameraRenderState camera) {
      return !Switches.isEmptyWorld();
   }
}
