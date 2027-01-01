package dev.titanium.mixin.start;

import dev.titanium.start.Preloader;
import net.minecraft.client.main.Main;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Main.class)
abstract class MainMixin {
   @Inject(method = "main", at = @At("HEAD"), require = 0)
   private static void titanium$start(String[] arguments, CallbackInfo ci) {
      Preloader.start();
   }
}
