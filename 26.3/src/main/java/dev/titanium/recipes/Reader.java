package dev.titanium.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.StringJoiner;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.tags.TagKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

final class Reader {
   private static final int DEEPEST = 8;
   private static final int MOST_SLOTS = 81;
   private static final Set<String> UNIMPORTANT = Set.of(
      "type", "category", "group", "show_notification", "conditions", "fabric:load_conditions", "neoforge:conditions", "id", "advancement", "sound", "particle", "pattern", "biome",
      "dimension", "loot_table", "function", "entity", "effect", "enchantment", "components", "assembly", "remainder"
   );
   private static final List<String> OUTPUT = List.of("result", "output", "product", "yield", "drop");
   private static final List<String> INPUT = List.of(
      "ingredient", "input", "reagent", "material", "base", "addition", "template", "item", "fuel", "catalyst", "source", "target", "container", "stack", "fluid", "block"
   );
   private static final List<String> TIME = List.of("time", "duration", "ticks");
   private static final List<String> POWER = List.of("energy", "power", "heat", "temperature", "mana", "pressure");
   private static final List<String> DIRECT = List.of("item", "id", "block", "fluid", "stack", "item_stack", "itemstack", "ingredient", "value", "values", "items", "entry", "entries");
   private static final List<String> AMOUNT = List.of("count", "amount", "quantity");
   private final RegistryOps<JsonElement> ops;
   private final ContextMap context;

   static final class Parts {
      final List<List<ItemStack>> inputs = new ArrayList<>();
      final List<List<ItemStack>> outputs = new ArrayList<>();
      final StringJoiner extra = new StringJoiner(", ");
      int columns;
      int ticks;

      int columns() {
         int count = this.inputs.size();
         return this.columns > 0 ? this.columns : count <= 3 ? Math.max(1, count) : count == 4 ? 2 : count <= 9 ? 3 : Math.min(Shown.MOST_COLUMNS, (int) Math.ceil(Math.sqrt(count)));
      }
   }

   Reader(HolderLookup.Provider registries, ContextMap context) {
      this.ops = registries.createSerializationContext(JsonOps.INSTANCE);
      this.context = context;
   }

   Parts read(JsonObject json) {
      Parts parts = new Parts();
      if (json.get("pattern") instanceof JsonArray pattern && json.get("key") instanceof JsonObject key) {
         this.grid(parts, pattern, key);
      }
      this.walk(parts, json, false, 0);
      if (parts.outputs.size() == 1 && json.has("count")) {
         ItemStack only = parts.outputs.getFirst().getFirst();
         if (only.getCount() == 1) {
            parts.outputs.set(0, counted(parts.outputs.getFirst(), number(json.get("count"), 1)));
         }
      }
      return parts;
   }

   private void grid(Parts parts, JsonArray pattern, JsonObject key) {
      Map<Character, List<ItemStack>> known = new HashMap<>();
      key.asMap().forEach((name, value) -> {
         if (!name.isEmpty()) {
            known.put(name.charAt(0), this.options(value, true, 0));
         }
      });
      int width = 3;
      for (JsonElement row : pattern) {
         width = Math.max(width, row.isJsonPrimitive() ? row.getAsString().length() : 0);
      }
      width = Math.min(width, Shown.MOST_COLUMNS);
      for (JsonElement row : pattern) {
         String text = row.isJsonPrimitive() ? row.getAsString() : "";
         for (int x = 0; x < width && parts.inputs.size() < MOST_SLOTS; x++) {
            parts.inputs.add(x < text.length() ? known.getOrDefault(text.charAt(x), List.of()) : List.of());
         }
      }
      parts.columns = width;
   }

   private static boolean contains(String key, List<String> words) {
      for (String word : words) {
         if (key.contains(word)) {
            return true;
         }
      }
      return false;
   }

   private void walk(Parts parts, JsonObject json, boolean output, int depth) {
      for (Map.Entry<String, JsonElement> entry : json.asMap().entrySet()) {
         String key = entry.getKey().toLowerCase(Locale.ROOT);
         JsonElement value = entry.getValue();
         if (UNIMPORTANT.contains(key) || key.equals("key") && parts.columns > 0 || value.isJsonNull()) {
            continue;
         }
         if (value instanceof JsonPrimitive primitive && !primitive.isString()) {
            if (primitive.isNumber()) {
               this.note(parts, key, primitive);
            }
            continue;
         }
         if (key.equals("shapes") && value instanceof JsonObject shapes) {
            JsonArray all = new JsonArray();
            shapes.asMap().values().forEach(all::add);
            this.add(parts.inputs, this.options(all, true, depth));
            continue;
         }
         boolean result = output || contains(key, OUTPUT);
         List<List<ItemStack>> target = result ? parts.outputs : parts.inputs;
         if (parts.columns > 0 && !result) {
            continue;
         }
         this.slots(parts, target, value, result, result || contains(key, INPUT), result || key.endsWith("s"), depth);
      }
   }

   private void note(Parts parts, String key, JsonPrimitive value) {
      if (contains(key, TIME) && parts.ticks == 0) {
         parts.ticks = Math.round(value.getAsFloat() * (key.contains("second") ? 20.0F : 1.0F));
      } else if (contains(key, POWER)) {
         parts.extra.add(Names.pretty(key) + " " + value.getAsString());
      }
   }

   private void slots(Parts parts, List<List<ItemStack>> target, JsonElement value, boolean output, boolean known, boolean separate, int depth) {
      if (depth > DEEPEST || target.size() >= MOST_SLOTS) {
         return;
      }
      if (value instanceof JsonArray array) {
         if (!separate && array.asList().stream().allMatch(JsonElement::isJsonPrimitive)) {
            this.add(target, this.options(value, known, depth));
            return;
         }
         for (JsonElement element : array) {
            this.slots(parts, target, element, output, known, false, depth + 1);
         }
         return;
      }
      List<ItemStack> options = this.options(value, known, depth);
      if (!options.isEmpty()) {
         this.add(target, options);
      } else if (value instanceof JsonObject json) {
         this.walk(parts, json, output, depth + 1);
      }
   }

   private void add(List<List<ItemStack>> target, List<ItemStack> options) {
      if (!options.isEmpty()) {
         target.add(options);
      }
   }

   List<ItemStack> options(JsonElement value, boolean known, int depth) {
      if (depth > DEEPEST) {
         return List.of();
      }
      if (value instanceof JsonPrimitive primitive) {
         return primitive.isString() ? this.named(primitive.getAsString(), known) : List.of();
      }
      if (value instanceof JsonArray array) {
         List<ItemStack> all = new ArrayList<>();
         array.forEach(element -> all.addAll(this.options(element, known, depth + 1)));
         return all;
      }
      if (!(value instanceof JsonObject json)) {
         return List.of();
      }
      if (json.has("id")) {
         ItemStackTemplate template = ItemStackTemplate.CODEC.parse(this.ops, json).result().orElse(null);
         if (template != null) {
            return List.of(template.create());
         }
      }
      int count = 1;
      for (String name : AMOUNT) {
         if (json.has(name)) {
            count = number(json.get(name), 1);
            break;
         }
      }
      if (json.has("fabric:type")) {
         List<ItemStack> special = this.ingredient(json);
         if (!special.isEmpty()) {
            return counted(special, count);
         }
      }
      if (json.get("tag") instanceof JsonPrimitive tag && tag.isString()) {
         return counted(this.tagged(tag.getAsString()), count);
      }
      for (String name : DIRECT) {
         if (json.has(name)) {
            List<ItemStack> options = this.options(json.get(name), true, depth + 1);
            if (!options.isEmpty()) {
               return name.equals("fluid") ? options : counted(options, count);
            }
         }
      }
      return List.of();
   }

   private List<ItemStack> ingredient(JsonElement json) {
      try {
         return Ingredient.CODEC.parse(this.ops, json).result()
            .map(ingredient -> ingredient.display().resolveForStacks(this.context).stream().filter(stack -> !stack.isEmpty()).toList()).orElse(List.of());
      } catch (RuntimeException e) {
         return List.of();
      }
   }

   private static int number(JsonElement value, int usual) {
      return value instanceof JsonPrimitive primitive && primitive.isNumber() ? Math.clamp(primitive.getAsLong(), 1, 99) : usual;
   }

   private static List<ItemStack> counted(List<ItemStack> options, int count) {
      return count == 1 ? options : options.stream().map(stack -> stack.copyWithCount(count)).toList();
   }

   private List<ItemStack> named(String text, boolean known) {
      if (text.startsWith("#")) {
         return this.tagged(text.substring(1));
      }
      Identifier id = known || text.indexOf(':') > 0 ? Identifier.tryParse(text) : null;
      if (id == null) {
         return List.of();
      }
      Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(Items.AIR);
      if (item == Items.AIR) {
         item = BuiltInRegistries.BLOCK.getOptional(id).map(block -> block.asItem()).orElse(Items.AIR);
      }
      if (item == Items.AIR) {
         item = BuiltInRegistries.ITEM.getOptional(id.withPath(path -> path.replace("flowing_", "") + "_bucket")).orElse(Items.AIR);
      }
      return item == Items.AIR ? List.of() : List.of(new ItemStack(item));
   }

   private List<ItemStack> tagged(String text) {
      Identifier id = Identifier.tryParse(text.startsWith("#") ? text.substring(1) : text);
      if (id == null) {
         return List.of();
      }
      return BuiltInRegistries.ITEM.get(TagKey.create(Registries.ITEM, id)).map(items -> items.stream().map(ItemStack::new).toList()).orElse(List.of());
   }
}
