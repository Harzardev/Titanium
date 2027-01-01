package dev.titanium.mixin.far;

import dev.titanium.far.FarThread;
import java.util.concurrent.Executor;
import net.minecraft.TracingExecutor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TracingExecutor.class)
abstract class TracingExecutorMixin {
   @Inject(method = "forName", at = @At("HEAD"), cancellable = true)
   private void titanium$stayHere(String name, CallbackInfoReturnable<Executor> cir) {
      if (FarThread.isCurrent()) {
         cir.setReturnValue(Runnable::run);
      }
   }
}
