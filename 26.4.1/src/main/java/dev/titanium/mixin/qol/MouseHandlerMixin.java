package dev.titanium.mixin.qol;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.qol.Zoom;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.ScrollWheelHandler;
import org.joml.Vector2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MouseHandler.class)
abstract class MouseHandlerMixin {
   @ModifyVariable(method = "turnPlayer", at = @At("STORE"), ordinal = 2)
   private double titanium$turning(double speed) {
      return Zoom.turning(speed);
   }

   @ModifyExpressionValue(method = "turnPlayer", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;smoothCamera:Z"))
   private boolean titanium$smooth(boolean smooth) {
      return smooth || Zoom.isSmooth();
   }

   @WrapOperation(
      method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/ScrollWheelHandler;onMouseScroll(DD)Lorg/joml/Vector2i;")
   )
   private Vector2i titanium$scroll(ScrollWheelHandler handler, double x, double y, Operation<Vector2i> original) {
      return Zoom.scroll(y) ? new Vector2i() : original.call(handler, x, y);
   }
}
