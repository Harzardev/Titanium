package dev.titanium.mixin.render;

import dev.titanium.far.FarTerrain;
import dev.titanium.render.EntityCuller;
import dev.titanium.render.TerrainDrawList;
import dev.titanium.render.Tuner;
import dev.titanium.shaders.Shaders;
import net.minecraft.client.renderer.DynamicGpuData;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(DynamicGpuData.class)
abstract class DynamicGpuDataMixin {
   @Inject(method = "reset", at = @At("RETURN"))
   private void titanium$reset(CallbackInfo ci) {
      TerrainDrawList.get().endFrame();
      TerrainDrawList.shadow().endFrame();
      EntityCuller.get().endFrame();
      FarTerrain.endFrame();
   }

   @Inject(method = "close", at = @At("RETURN"))
   private void titanium$close(CallbackInfo ci) {
      TerrainDrawList.get().close();
      TerrainDrawList.shadow().close();
      EntityCuller.get().close();
      Shaders.close();
      Tuner.close();
   }
}
