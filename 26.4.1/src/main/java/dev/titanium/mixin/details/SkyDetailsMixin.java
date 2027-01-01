package dev.titanium.mixin.details;

import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.renderer.SkyRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SkyRenderer.class)
abstract class SkyDetailsMixin {
   @Inject(method = {"renderSun", "renderMoon"}, at = @At("HEAD"), cancellable = true)
   private void titanium$bodies(CallbackInfo ci) {
      if (!QualityOfLife.SUN_AND_MOON.on()) {
         ci.cancel();
      }
   }

   @Inject(method = "renderStars", at = @At("HEAD"), cancellable = true)
   private void titanium$stars(CallbackInfo ci) {
      if (!QualityOfLife.STARS.on()) {
         ci.cancel();
      }
   }
}
