package dev.titanium.mixin.details;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LevelRenderer.class)
abstract class SolidBackgroundMixin {
   @ModifyArg(method = "lambda$render$0", at = @At(value = "INVOKE", target = "Lorg/joml/Vector4f;<init>(FFFF)V"), index = 3)
   private float titanium$solid(float alpha) {
      return 1.0F;
   }
}
