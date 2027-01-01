package dev.titanium.far;

import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunkSection;

record Source(LevelChunkSection[] sections, int minY, int blockX, int blockZ, Light light, boolean whole) {
   interface Light {
      Light NONE = (x, y, z) -> 0;

      int at(int x, int y, int z);
   }

   Biome biome(int x, int y, int z) {
      LevelChunkSection section = this.sections[Math.min(y >> 4, this.sections.length - 1)];
      return BiomeLookup.at(section, x, y & 15, z);
   }
}
