package dev.titanium.far;

import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunkSection;

final class BiomeLookup {
   private BiomeLookup() {
   }

   static Biome at(LevelChunkSection section, int x, int y, int z) {
      return section.getNoiseBiome(x >> 2, y >> 2, z >> 2).value();
   }
}
