package dev.titanium.mixin.textures;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.titanium.textures.Vivid;
import net.minecraft.client.color.item.GrassColorSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GrassColorSource.class)
abstract class GrassColorSourceMixin {
   @ModifyReturnValue(method = "calculate", at = @At("RETURN"))
   private int titanium$vivid(int color) {
      return Vivid.apply(color);
   }
}
