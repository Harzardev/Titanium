package dev.titanium.mixin.render.mesh;

import dev.titanium.mesh.BlockBox;
import dev.titanium.mesh.BoxedRegion;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockModelLighter.Cache.class)
abstract class LightCacheMixin {
   @Shadow
   private boolean enabled;

   @Inject(method = "getLightCoords", at = @At("HEAD"), cancellable = true)
   private void titanium$light(BlockState state, BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      BlockBox box = this.enabled && level instanceof BoxedRegion region ? region.titanium$box() : null;
      if (box != null) {
         cir.setReturnValue(box.light(level, state, pos));
      }
   }

   @Inject(method = "getShadeBrightness", at = @At("HEAD"), cancellable = true)
   private void titanium$shade(BlockState state, BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
      BlockBox box = this.enabled && level instanceof BoxedRegion region ? region.titanium$box() : null;
      if (box != null) {
         cir.setReturnValue(box.shade(level, state, pos));
      }
   }
}
