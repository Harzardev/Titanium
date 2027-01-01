package dev.titanium.mixin.far;

import dev.titanium.far.FarThread;
import net.minecraft.server.level.WorldGenRegion;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(WorldGenRegion.class)
abstract class WorldGenRegionMixin {
   @Inject(method = "isOldChunkAround", at = @At("HEAD"), cancellable = true)
   private void titanium$noOldChunks(CallbackInfoReturnable<Boolean> cir) {
      if (FarThread.isCurrent()) {
         cir.setReturnValue(false);
      }
   }
}
