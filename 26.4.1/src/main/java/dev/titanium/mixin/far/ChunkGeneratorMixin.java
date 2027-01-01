package dev.titanium.mixin.far;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.far.FarThread;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.placement.FeaturePlacer;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkGenerator.class)
abstract class ChunkGeneratorMixin {
   @WrapOperation(
      method = "applyBiomeDecoration",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/levelgen/WorldgenRandom;setFeatureSeed(JII)V")
   )
   private void titanium$remember(WorldgenRandom random, long seed, int index, int step, Operation<Void> original) {
      if (Thread.currentThread() instanceof FarThread thread) {
         thread.step = step;
      }
      original.call(random, seed, index, step);
   }

   @WrapOperation(
      method = "applyBiomeDecoration",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/level/levelgen/placement/FeaturePlacer;placeWithBiomeCheck(Lnet/minecraft/world/level/levelgen/placement/PlacedFeature;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;)Z"
      )
   )
   private boolean titanium$surfaceOnly(
      FeaturePlacer placer, PlacedFeature feature, RandomSource random, BlockPos origin, Operation<Boolean> original
   ) {
      return !(Thread.currentThread() instanceof FarThread thread && thread.isBelowGround()) && original.call(placer, feature, random, origin);
   }
}
