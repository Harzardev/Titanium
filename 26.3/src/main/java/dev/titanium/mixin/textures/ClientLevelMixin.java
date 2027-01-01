package dev.titanium.mixin.textures;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.titanium.textures.Vivid;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.ColorResolver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
   @ModifyReturnValue(method = "calculateBlockTint", at = @At("RETURN"))
   private int titanium$vivid(int color, @Local(argsOnly = true) ColorResolver resolver) {
      return Vivid.isPlant(resolver) ? Vivid.apply(color) : color;
   }
}
