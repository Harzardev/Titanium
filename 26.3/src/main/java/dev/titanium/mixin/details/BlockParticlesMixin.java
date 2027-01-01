package dev.titanium.mixin.details;

import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class BlockParticlesMixin {
   @Inject(method = {"addDestroyBlockEffect", "addBreakingParticles"}, at = @At("HEAD"), cancellable = true)
   private void titanium$none(CallbackInfo ci) {
      if (!QualityOfLife.BLOCK_PARTICLES.on()) {
         ci.cancel();
      }
   }
}
