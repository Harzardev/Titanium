package dev.titanium.mixin.far;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.titanium.far.FarTerrain;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Camera.class)
abstract class CameraMixin {
   @ModifyExpressionValue(method = "update", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0))
   private float titanium$further(float distance) {
      return Math.max(distance, FarTerrain.reach() * 32.0F);
   }
}
