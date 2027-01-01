package dev.titanium.mixin.qol;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.titanium.qol.Zoom;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class CameraMixin {
   @ModifyReturnValue(method = "calculateFov", at = @At("RETURN"))
   private float titanium$zoom(float fov) {
      Zoom.update();
      return Zoom.fov(fov);
   }

   @ModifyReturnValue(method = "calculateHudFov", at = @At("RETURN"))
   private float titanium$zoomHand(float fov) {
      return Zoom.handFov(fov);
   }
}
