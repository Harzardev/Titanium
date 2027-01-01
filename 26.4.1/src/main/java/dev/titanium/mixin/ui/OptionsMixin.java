package dev.titanium.mixin.ui;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
abstract class OptionsMixin {
   @Shadow
   @Final
   private OptionInstance<Boolean> preferDXGIPresent;
   @Shadow
   private boolean preferDXGIFromStartup;

   @Inject(method = "load", at = @At("RETURN"))
   private void titanium$plainPresent(CallbackInfo ci) {
      this.preferDXGIPresent.set(false);
      this.preferDXGIFromStartup = false;
   }
}
