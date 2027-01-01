package dev.titanium.mixin.far;

import com.llamalad7.mixinextras.sugar.Local;
import dev.titanium.far.FarTerrain;
import net.minecraft.client.renderer.fog.environment.AtmosphericFogEnvironment;
import net.minecraft.client.renderer.fog.FogData;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AtmosphericFogEnvironment.class)
abstract class AtmosphericFogMixin {
   @Unique
   private static final float titanium$CLEAREST = 1024.0F;

   @Inject(method = "setupFog", at = @At("RETURN"))
   private void titanium$clearer(CallbackInfo ci, @Local(argsOnly = true) FogData fog) {
      float reach = FarTerrain.reach() * 16.0F;
      if (reach > 0.0F && fog.environmentalEnd > 128.0F) {
         float scale = Math.max(1.0F, reach * 2.0F / titanium$CLEAREST);
         fog.environmentalStart *= scale;
         fog.environmentalEnd *= scale;
      }
   }
}
