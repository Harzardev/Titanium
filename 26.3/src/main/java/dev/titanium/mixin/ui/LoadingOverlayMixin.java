package dev.titanium.mixin.ui;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.titanium.intro.Intro;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
   @Shadow
   @Final
   private Minecraft minecraft;
   @Shadow
   @Final
   private boolean fadeIn;
   @Shadow
   private long fadeOutStart;

   @ModifyExpressionValue(
      method = "extractRenderState", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I"), require = 0
   )
   private int titanium$dark(int color) {
      return QualityOfLife.INTRO.on() ? Intro.DARK : color;
   }

   @Inject(method = "tick", at = @At("RETURN"), require = 0)
   private void titanium$intro(CallbackInfo ci) {
      if (!this.fadeIn && this.fadeOutStart != -1L && this.minecraft.gui.overlay() == (Object) this && Intro.isWanted()) {
         Intro.begin(this.minecraft);
      }
   }
}
