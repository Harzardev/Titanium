package dev.titanium.shaders;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

final class Biomes {
   private static final List<String> CATEGORIES = List.of(
      "NONE", "TAIGA", "EXTREME_HILLS", "JUNGLE", "MESA", "PLAINS", "SAVANNA", "ICY", "THE_END", "BEACH", "FOREST", "OCEAN", "DESERT", "RIVER", "SWAMP",
      "MUSHROOM", "NETHER", "UNDERGROUND", "MOUNTAIN"
   );
   private static final List<Map.Entry<String, String>> HINTS = List.of(
      Map.entry("ocean", "OCEAN"), Map.entry("river", "RIVER"), Map.entry("beach", "BEACH"), Map.entry("stony_shore", "BEACH"), Map.entry("mushroom", "MUSHROOM"),
      Map.entry("swamp", "SWAMP"), Map.entry("badlands", "MESA"), Map.entry("savanna", "SAVANNA"), Map.entry("jungle", "JUNGLE"), Map.entry("desert", "DESERT"),
      Map.entry("caves", "UNDERGROUND"), Map.entry("deep_dark", "UNDERGROUND"), Map.entry("peaks", "MOUNTAIN"), Map.entry("slopes", "MOUNTAIN"),
      Map.entry("windswept", "EXTREME_HILLS"), Map.entry("snowy_taiga", "TAIGA"), Map.entry("taiga", "TAIGA"), Map.entry("snowy", "ICY"), Map.entry("ice", "ICY"),
      Map.entry("forest", "FOREST"), Map.entry("grove", "FOREST"), Map.entry("garden", "FOREST"), Map.entry("plains", "PLAINS"), Map.entry("meadow", "PLAINS"),
      Map.entry("nether", "NETHER"), Map.entry("basalt", "NETHER"), Map.entry("soul_sand", "NETHER"), Map.entry("crimson", "NETHER"), Map.entry("warped", "NETHER"),
      Map.entry("end", "THE_END")
   );

   private Biomes() {
   }

   static Map<String, double[]> constants(Level level) {
      Map<String, double[]> result = new HashMap<>();
      Registry<Biome> registry = level.registryAccess().lookupOrThrow(Registries.BIOME);
      for (Biome biome : registry) {
         result.put("BIOME_" + registry.getKey(biome).getPath().toUpperCase(Locale.ROOT), new double[]{registry.getId(biome)});
      }
      for (int i = 0; i < CATEGORIES.size(); i++) {
         result.put("CAT_" + CATEGORIES.get(i), new double[]{i});
      }
      result.put("PPT_NONE", new double[]{0.0});
      result.put("PPT_RAIN", new double[]{1.0});
      result.put("PPT_SNOW", new double[]{2.0});
      return result;
   }

   static int id(Level level, Holder<Biome> biome) {
      return level.registryAccess().lookupOrThrow(Registries.BIOME).getId(biome.value());
   }

   static int category(Holder<Biome> biome) {
      String name = biome.unwrapKey().map(key -> key.identifier().getPath()).orElse("");
      for (Map.Entry<String, String> hint : HINTS) {
         if (name.contains(hint.getKey())) {
            return CATEGORIES.indexOf(hint.getValue());
         }
      }
      return 0;
   }
}
