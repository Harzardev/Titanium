package dev.titanium.far;

import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunkSection;

final class BiomeLookup {
   private BiomeLookup() {
   }

   static Biome at(LevelChunkSection section, int x, int y, int z) {
      return section.getBiome(x, y, z).value();
   }
}
