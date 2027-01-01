package dev.titanium.mixin.shaders;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.shaders.ColorSplit;
import net.minecraft.client.renderer.block.FluidRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FluidRenderer.class)
abstract class FluidRendererMixin {
   @WrapOperation(method = "tesselate", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/ARGB;scaleRGB(IF)I"))
   private int titanium$split(int tint, float shade, Operation<Integer> original) {
      return ColorSplit.isActive() ? ColorSplit.join(Math.clamp(Math.round(shade * 255.0F), 0, 255), tint) : original.call(tint, shade);
   }
}
