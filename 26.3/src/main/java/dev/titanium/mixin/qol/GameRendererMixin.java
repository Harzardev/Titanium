package dev.titanium.mixin.qol;

import dev.titanium.qol.Zoom;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GameRenderer.class)
abstract class GameRendererMixin {
   @ModifyVariable(method = "bobView", at = @At("STORE"), ordinal = 1)
   private float titanium$bobbing(float amount) {
      return Zoom.bobbing(amount);
   }
}
