package dev.titanium.mixin.ui;

import dev.titanium.intro.Intro;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(method = "onButton", at = @At("HEAD"), require = 0)
   private void titanium$skipIntro(long handle, MouseButtonInfo button, int action, CallbackInfo ci) {
      if (action == 1) {
         Intro.skip(this.minecraft);
      }
   }
}
