package dev.titanium.mixin.far;

import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Options.class)
abstract class OptionsMixin {
   @ModifyArg(
      method = "<init>",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance$IntRange;<init>(IIZ)V", ordinal = 0),
      slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=options.simulationDistance")),
      index = 0
   )
   private int titanium$lowerSimulation(int lowest) {
      return 2;
   }
}
