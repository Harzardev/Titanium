package dev.titanium.mixin.far;

import dev.titanium.far.FarTerrain;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
   @Unique
   private static final float titanium$NEVER = 1.0E6F;

   @ModifyVariable(method = "setupFog", at = @At("HEAD"), argsOnly = true, ordinal = 0)
   private int titanium$further(int chunks) {
      return Math.max(chunks, FarTerrain.reach());
   }

   @Inject(method = "setupFog", at = @At("RETURN"))
   private void titanium$softer(CallbackInfoReturnable<FogData> cir) {
      FogData fog = cir.getReturnValue();
      if (FarTerrain.isActive()) {
         fog.renderDistanceStart = fog.renderDistanceEnd * 0.86F;
      }
      if (!QualityOfLife.DISTANCE_FOG.on()) {
         fog.renderDistanceStart = titanium$NEVER;
         fog.renderDistanceEnd = titanium$NEVER * 2.0F;
      }
   }
}
