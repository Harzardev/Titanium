package dev.titanium.far;

import dev.titanium.core.TitaniumCore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.concurrent.ConcurrentHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class Palette {
   private static final char SEPARATOR = '|';
   private static final char SNOWY = '*';
   private static final char PLANT = '&';
   private final Path file;
   private final Map<String, Integer> ids = new ConcurrentHashMap<>();
   private final List<String> names = new ArrayList<>();
   private int saved;
   private volatile Material[] materials = new Material[256];

   Palette(Path file) {
      this.file = file;
      try {
         if (Files.isRegularFile(file)) {
            for (String line : Files.readAllLines(file)) {
               this.ids.putIfAbsent(line, this.names.size());
               this.names.add(line);
            }
         }
      } catch (IOException | RuntimeException e) {
         TitaniumCore.LOGGER.warn("Could not read {}", file, e);
      }
      this.saved = this.names.size();
   }

   int id(BlockState state, int color, BlockState plant) {
      boolean snowy = state.hasProperty(BlockStateProperties.SNOWY) && state.getValue(BlockStateProperties.SNOWY);
      String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString() + (snowy ? SNOWY : SEPARATOR) + Integer.toHexString(color);
      if (plant != null) {
         name += PLANT + BuiltInRegistries.BLOCK.getKey(plant.getBlock()).toString();
      }
      Integer known = this.ids.get(name);
      if (known != null) {
         return known;
      }
      synchronized (this.names) {
         known = this.ids.get(name);
         if (known == null) {
            known = this.names.size();
            this.names.add(name);
            this.ids.put(name, known);
         }
         return known;
      }
   }

   Material get(int id) {
      Material[] list = this.materials;
      Material result = id < list.length ? list[id] : null;
      return result != null ? result : this.resolve(id);
   }

   private Material resolve(int id) {
      synchronized (this.names) {
         Material[] list = this.materials;
         if (id >= list.length) {
            Material[] larger = new Material[Math.max(id + 1, list.length * 2)];
            System.arraycopy(list, 0, larger, 0, list.length);
            this.materials = larger;
            list = larger;
         }
         if (list[id] == null) {
            list[id] = id < this.names.size() ? parse(this.names.get(id)) : Material.of(Blocks.STONE.defaultBlockState(), 0xFFFFFF, null);
         }
         return list[id];
      }
   }

   void forget() {
      synchronized (this.names) {
         this.materials = new Material[this.materials.length];
      }
   }

   private static Material parse(String entry) {
      int plantAt = entry.indexOf(PLANT);
      String name = plantAt < 0 ? entry : entry.substring(0, plantAt);
      Identifier plant = plantAt < 0 ? null : Identifier.tryParse(entry.substring(plantAt + 1));
      int split = Math.max(name.lastIndexOf(SEPARATOR), name.lastIndexOf(SNOWY));
      BlockState state = Blocks.STONE.defaultBlockState();
      int color = 0xFFFFFF;
      if (split > 0) {
         Identifier id = Identifier.tryParse(name.substring(0, split));
         if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
            state = BuiltInRegistries.BLOCK.getValue(id).defaultBlockState();
         }
         if (name.charAt(split) == SNOWY && state.hasProperty(BlockStateProperties.SNOWY)) {
            state = state.setValue(BlockStateProperties.SNOWY, true);
         }
         try {
            color = Integer.parseInt(name.substring(split + 1), 16);
         } catch (NumberFormatException e) {
            color = 0xFFFFFF;
         }
      }
      return Material.of(state, color, plant == null || !BuiltInRegistries.BLOCK.containsKey(plant) ? null : BuiltInRegistries.BLOCK.getValue(plant).defaultBlockState());
   }

   synchronized void save() throws IOException {
      List<String> all;
      synchronized (this.names) {
         if (this.saved == this.names.size()) {
            return;
         }
         all = List.copyOf(this.names);
      }
      Files.createDirectories(this.file.getParent());
      Path temporary = this.file.resolveSibling(this.file.getFileName() + ".new");
      Files.write(temporary, all);
      Files.move(temporary, this.file, StandardCopyOption.REPLACE_EXISTING);
      this.saved = all.size();
   }
}
