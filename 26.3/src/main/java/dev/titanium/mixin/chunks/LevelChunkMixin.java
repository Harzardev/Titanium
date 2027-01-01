package dev.titanium.mixin.chunks;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.Share;
import dev.titanium.chunks.Unpacked;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelChunk.class)
abstract class LevelChunkMixin extends ChunkAccess {
   @Unique
   private static final LevelChunkSection[] TITANIUM$DONE = new LevelChunkSection[0];
   @Shadow
   @Final
   private Level level;

   private LevelChunkMixin() {
      super(null, null, null, null, 0L, null, null);
   }

   @ModifyExpressionValue(
      method = "replaceWithPacketData",
      at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/chunk/LevelChunk;sections:[Lnet/minecraft/world/level/chunk/LevelChunkSection;")
   )
   private LevelChunkSection[] titanium$adopt(
      LevelChunkSection[] sections, @Local(argsOnly = true) ClientboundLevelChunkPacketData data, @Share("done") LocalBooleanRef done
   ) {
      ChunkSkyLightSources light = Unpacked.finish(this.level, sections, data);
      if (light == null) {
         return sections;
      }
      this.skyLightSources = light;
      done.set(true);
      return TITANIUM$DONE;
   }

   @WrapWithCondition(
      method = "replaceWithPacketData", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/LevelChunk;initializeLightSources()V")
   )
   private boolean titanium$needsLight(LevelChunk chunk, @Share("done") LocalBooleanRef done) {
      return !done.get();
   }
}
