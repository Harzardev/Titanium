package dev.titanium.mixin.ui;

import dev.titanium.intro.Intro;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(KeyboardHandler.class)
abstract class KeyboardHandlerMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true, require = 0)
   private void titanium$skipIntro(long handle, int action, KeyEvent event, CallbackInfo ci) {
      if (action == 1 ? Intro.skip(this.minecraft) : action != 0 && Intro.isShown(this.minecraft)) {
         ci.cancel();
      }
   }
}
