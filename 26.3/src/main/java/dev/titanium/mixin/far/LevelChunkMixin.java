package dev.titanium.mixin.far;

import dev.titanium.far.FarTerrain;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
   @Inject(method = "setBlockState", at = @At("RETURN"))
   private void titanium$edited(CallbackInfoReturnable<BlockState> cir) {
      if (cir.getReturnValue() != null) {
         FarTerrain.edited((LevelChunk) (Object) this);
      }
   }
}
