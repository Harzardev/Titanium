package dev.titanium.mixin.far;

import dev.titanium.core.TitaniumCore;
import dev.titanium.far.FarTerrain;
import dev.titanium.mesh.BlockTraits;
import dev.titanium.textures.TexturePack;
import net.minecraft.client.resources.model.ModelManager;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ModelManager.class)
abstract class ModelManagerMixin {
   @Inject(method = "apply", at = @At("RETURN"))
   private void titanium$reloaded(CallbackInfo ci) {
      TexturePack.reloaded();
      if (!TitaniumCore.SODIUM) {
         BlockTraits.forget();
      }
      FarTerrain.reloaded();
   }
}
