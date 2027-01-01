package dev.titanium.mixin.far;

import dev.titanium.far.FarTerrain;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.ChunkPos;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ClientChunkCache.class)
abstract class ClientChunkCacheMixin {
   @Shadow
   public abstract LevelChunk getChunk(int x, int z, ChunkStatus status, boolean load);

   @Inject(method = "replaceWithPacketData", at = @At("RETURN"))
   private void titanium$loaded(CallbackInfoReturnable<LevelChunk> cir) {
      if (cir.getReturnValue() != null) {
         FarTerrain.loaded(cir.getReturnValue());
      }
   }

   @Inject(method = "drop", at = @At("HEAD"))
   private void titanium$dropped(ChunkPos pos, CallbackInfo ci) {
      LevelChunk chunk = this.getChunk(pos.x(), pos.z(), ChunkStatus.FULL, false);
      if (chunk != null) {
         FarTerrain.dropped(chunk);
      }
   }
}
