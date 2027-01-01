package dev.titanium.mixin.qol;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.qol.Clicks;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
   @Inject(method = "click", at = @At("HEAD"))
   private static void titanium$count(InputConstants.Key key, CallbackInfo ci) {
      Clicks.record(key);
   }
}
