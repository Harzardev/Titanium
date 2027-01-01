package dev.titanium.mixin.shaders;

import dev.titanium.shaders.Shaders;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderManager.class)
abstract class ShaderManagerMixin {
   @Inject(method = "apply", at = @At("RETURN"))
   private void titanium$reloaded(CallbackInfo ci) {
      Shaders.refresh();
   }
}
