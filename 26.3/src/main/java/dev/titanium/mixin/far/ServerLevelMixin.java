package dev.titanium.mixin.far;

import dev.titanium.far.FarThread;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
   @Inject(method = "updatePOIOnBlockStateChange", at = @At("HEAD"), cancellable = true)
   private void titanium$keepWorld(CallbackInfo ci) {
      if (FarThread.isCurrent()) {
         ci.cancel();
      }
   }
}
