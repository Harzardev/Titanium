package dev.titanium.recipes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class Names {
   private static final String MINECRAFT = "minecraft";
   private static final List<String> ENDINGS = List.of("ing", "ery", "er", "or", "ed", "e");
   private static final List<String> KEYS = List.of(
      "recipe_type.%s.%s", "recipe.%s.%s", "category.%s.%s", "emi.category.%s.%s", "container.%s.%s", "block.%s.%s", "gui.%s.%s", "%s.recipe.%s", "%s.category.%s",
      "%s.recipe_type.%s", "%s.jei.%s", "%s.container.%s", "%s.gui.%s"
   );
   private static final Map<String, Item> KNOWN = Map.ofEntries(
      Map.entry("smelting", Items.FURNACE), Map.entry("blasting", Items.BLAST_FURNACE), Map.entry("smoking", Items.SMOKER), Map.entry("campfire_cooking", Items.CAMPFIRE),
      Map.entry("stonecutting", Items.STONECUTTER), Map.entry("smithing", Items.SMITHING_TABLE), Map.entry("brewing", Items.BREWING_STAND)
   );
   private static final Map<String, String> MODS = new ConcurrentHashMap<>();
   private static final Map<String, String> SHORT = new ConcurrentHashMap<>();
   private static final Map<Identifier, List<ItemStack>> STATIONS = new ConcurrentHashMap<>();

   private Names() {
   }

   static String mod(String namespace) {
      return MODS.computeIfAbsent(
         namespace,
         key -> key.equals(MINECRAFT) ? "Minecraft"
            : FabricLoader.getInstance().getModContainer(key).or(() -> FabricLoader.getInstance().getModContainer(key.replace('_', '-')))
               .map(mod -> mod.getMetadata().getName()).orElseGet(() -> pretty(key))
      );
   }

   static String namespace(ItemStack stack) {
      return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
   }

   static boolean isFrom(ItemStack stack, String wanted) {
      String namespace = namespace(stack);
      return namespace.contains(wanted) || SHORT.computeIfAbsent(namespace, key -> mod(key).toLowerCase(Locale.ROOT).replace(" ", "")).contains(wanted);
   }

   static String pretty(String path) {
      StringBuilder words = new StringBuilder();
      String before = "";
      for (String word : path.split("[_/ -]+")) {
         if (!word.isEmpty() && !word.equals(before)) {
            words.append(words.isEmpty() ? "" : " ").append(word);
            before = word;
         }
      }
      String text = words.toString();
      return text.isEmpty() ? text : text.substring(0, 1).toUpperCase(Locale.ROOT) + text.substring(1);
   }

   private static String last(String path) {
      String word = path.substring(path.lastIndexOf('/') + 1);
      for (String ending : List.of("_recipes", "_recipe")) {
         if (word.endsWith(ending) && word.length() > ending.length()) {
            return word.substring(0, word.length() - ending.length());
         }
      }
      return word;
   }

   private static String stem(String word) {
      for (String ending : ENDINGS) {
         if (word.endsWith(ending) && word.length() - ending.length() >= 3) {
            return word.substring(0, word.length() - ending.length());
         }
      }
      return word;
   }

   static List<ItemStack> station(Identifier type) {
      return STATIONS.computeIfAbsent(type, Names::findStation);
   }

   private static List<ItemStack> findStation(Identifier type) {
      String word = last(type.getPath());
      if (type.getNamespace().equals(MINECRAFT)) {
         if (word.startsWith("crafting")) {
            return List.of(new ItemStack(Items.CRAFTING_TABLE));
         }
         Item known = KNOWN.get(word);
         return known == null ? List.of() : List.of(new ItemStack(known));
      }
      String stem = stem(word);
      List<Item> same = new ArrayList<>(), alike = new ArrayList<>();
      for (Item item : BuiltInRegistries.ITEM) {
         Identifier id = BuiltInRegistries.ITEM.getKey(item);
         if (!id.getNamespace().equals(type.getNamespace())) {
            continue;
         }
         String path = last(id.getPath());
         if (path.equals(word) || stem(path).equals(stem)) {
            same.add(item);
         } else if (item instanceof BlockItem && stem.length() > 3 && path.contains(stem)) {
            alike.add(item);
         }
      }
      List<Item> found = same.isEmpty() ? alike : same;
      return found.stream().min(Comparator.comparing((Item item) -> item instanceof BlockItem ? 0 : 1).thenComparing(item -> BuiltInRegistries.ITEM.getKey(item).getPath().length()))
         .map(item -> List.of(new ItemStack(item))).orElse(List.of());
   }

   static Component machine(Identifier type) {
      if (type.getNamespace().equals(MINECRAFT)) {
         return Component.empty();
      }
      String path = type.getPath().replace('/', '.');
      Language language = Language.getInstance();
      String name = null;
      for (String key : KEYS) {
         String full = String.format(Locale.ROOT, key, type.getNamespace(), path);
         if (language.has(full)) {
            name = Component.translatable(full).getString();
            break;
         }
      }
      List<ItemStack> station = station(type);
      if (name == null) {
         name = station.isEmpty() ? pretty(last(type.getPath())) : station.getFirst().getHoverName().getString();
      }
      return Component.literal(name + " \u00b7 " + mod(type.getNamespace()));
   }
}
