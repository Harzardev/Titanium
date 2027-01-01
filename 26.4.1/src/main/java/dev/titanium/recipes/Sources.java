package dev.titanium.recipes;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.storage.loot.LootTable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class Sources {
   static final Sources NONE = new Sources();
   private static final Logger LOGGER = LoggerFactory.getLogger("Titanium");
   private static final int DEEPEST = 12;
   private static final int LARGEST_TAG = 60;
   private static final String BUCKET = "_bucket";
   private static final String CHARGED = "charged_creeper/";
   private static final List<String> INSIDE = List.of("pools", "entries", "children");
   private final List<Shown> all = new ArrayList<>();
   private final Map<Item, List<Shown>> ways = new IdentityHashMap<>();
   private final Map<Item, List<Shown>> trades = new IdentityHashMap<>();

   private enum Need {
      NOTHING(""),
      SILK("titanium.recipes.get.silk"),
      SHEARS("titanium.recipes.get.shears"),
      EITHER("titanium.recipes.get.either"),
      MOB("titanium.recipes.get.by_mob");

      final String key;

      Need(String key) {
         this.key = key;
      }

      static Need of(JsonObject json) {
         String text = String.valueOf(json.get("condition")) + json.get("conditions");
         if (text.contains("inverted")) {
            return NOTHING;
         }
         boolean silk = text.contains("silk_touch"), shears = text.contains("can_shear") || text.contains("minecraft:shears");
         return silk && shears ? EITHER : silk ? SILK : shears ? SHEARS : text.contains("\"attacker\"") && text.contains("entity_type") ? MOB : NOTHING;
      }
   }

   private record Place(Item icon, String name, String note) {
   }

   private Sources() {
   }

   static Sources read(HolderLookup.Provider tables, HolderLookup.Provider registries, ContextMap context) {
      Map<Identifier, JsonObject> loot = tables == null ? ModFiles.read("loot_table") : encode(tables, Registries.LOOT_TABLE, LootTable.DIRECT_CODEC);
      Map<Identifier, JsonObject> trades = tables == null ? ModFiles.read("villager_trade") : encode(registries, Registries.VILLAGER_TRADE, VillagerTrade.CODEC);
      Sources sources = new Sources();
      new Finder(sources, loot, new Reader(registries, context)).find(trades);
      return sources;
   }

   private static <T> Map<Identifier, JsonObject> encode(HolderLookup.Provider lookup, ResourceKey<Registry<T>> registry, Codec<T> codec) {
      Map<Identifier, JsonObject> found = new LinkedHashMap<>();
      RegistryOps<JsonElement> ops = lookup.createSerializationContext(JsonOps.INSTANCE);
      lookup.lookup(registry).ifPresent(values -> values.listElements().forEach(holder -> {
         try {
            if (codec.encodeStart(ops, holder.value()).result().orElse(null) instanceof JsonObject json) {
               found.put(holder.key().identifier(), json);
            }
         } catch (RuntimeException | LinkageError e) {
            LOGGER.debug("Titanium can't read {}", holder.key(), e);
         }
      }));
      return found;
   }

   private void add(Shown card) {
      this.all.add(card);
      Recipes.index(this.ways, card.outputs(), card);
      if (card.kind() == Shown.Kind.TRADE) {
         Recipes.index(this.trades, card.inputs(), card);
      }
   }

   List<Shown> of(ItemStack stack) {
      return Recipes.exact(this.ways.getOrDefault(stack.getItem(), List.of()), stack, true);
   }

   List<Shown> tradesWith(ItemStack stack) {
      return this.trades.getOrDefault(stack.getItem(), List.of());
   }

   List<Shown> named(String search) {
      String[] words = Recipes.words(search);
      Map<Item, Boolean> plain = new IdentityHashMap<>();
      return search.isBlank() ? this.all : this.all.stream().filter(shown -> Recipes.isNamed(shown.outputs(), words, plain)).toList();
   }

   private static final class Finder {
      private final Sources sources;
      private final Map<Identifier, JsonObject> loot;
      private final Reader reader;
      private final Set<Identifier> used = new HashSet<>();
      private final Set<Identifier> inner = new HashSet<>();

      private record Drop(ItemStack stack, Need need) {
      }

      Finder(Sources sources, Map<Identifier, JsonObject> loot, Reader reader) {
         this.sources = sources;
         this.loot = loot;
         this.reader = reader;
      }

      void find(Map<Identifier, JsonObject> trades) {
         List<Shown> own = new ArrayList<>();
         for (Block block : BuiltInRegistries.BLOCK) {
            boolean made = block instanceof FlowerPotBlock || block instanceof CandleCakeBlock;
            block.getLootTable().ifPresent(key -> {
               if (this.used.add(key.identifier())) {
                  if (!made || block.asItem() != Items.AIR) {
                     this.block(block, this.drops(key.identifier()), own);
                  }
               }
            });
         }
         Component kill = Component.translatable("titanium.recipes.get.mob");
         for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            type.getDefaultLootTable().ifPresent(key -> {
               if (this.used.add(key.identifier())) {
                  List<ItemStack> egg = egg(type);
                  this.drops(key.identifier()).forEach(drop -> this.drop(drop.stack, egg, type.getDescription(), drop.need == Need.MOB ? Component.translatable(drop.need.key) : kill));
               }
            });
         }
         trades.forEach(this::trade);
         Map<Identifier, List<Drop>> others = new LinkedHashMap<>();
         for (Identifier id : this.loot.keySet()) {
            if (!this.used.contains(id)) {
               others.put(id, this.drops(id));
            }
         }
         others.forEach((id, drops) -> {
            Place place = this.inner.contains(id) && !id.getPath().startsWith(CHARGED) ? null : place(id);
            if (place != null) {
               List<ItemStack> icon = place.icon == Items.AIR ? List.of() : List.of(new ItemStack(place.icon));
               Component name = Component.literal(place.name + (id.getNamespace().equals("minecraft") ? "" : " \u00b7 " + Names.mod(id.getNamespace())));
               Component note = Component.translatable(place.note);
               drops.forEach(drop -> this.drop(drop.stack, icon, name, note));
            }
         });
         this.extras();
         own.forEach(this.sources::add);
      }

      private void extras() {
         for (Item item : BuiltInRegistries.ITEM) {
            Identifier id = BuiltInRegistries.ITEM.getKey(item);
            if (!id.getPath().endsWith(BUCKET)) {
               continue;
            }
            Identifier inside = id.withPath(path -> path.substring(0, path.length() - BUCKET.length()));
            if (BuiltInRegistries.ENTITY_TYPE.containsKey(inside)) {
               this.mob(item, inside, "titanium.recipes.get.water_bucket");
            } else if (BuiltInRegistries.BLOCK.containsKey(inside)) {
               this.drop(new ItemStack(item), List.of(), BuiltInRegistries.BLOCK.getValue(inside).getName(), Component.translatable("titanium.recipes.get.bucket"));
            }
         }
         this.mob(Items.MILK_BUCKET, Identifier.withDefaultNamespace("cow"), "titanium.recipes.get.bucket");
         this.mob(Items.NETHER_STAR, Identifier.withDefaultNamespace("wither"), "titanium.recipes.get.mob");
         this.mob(Items.DRAGON_BREATH, Identifier.withDefaultNamespace("ender_dragon"), "titanium.recipes.get.bottle");
         this.drop(new ItemStack(Items.ELYTRA), List.of(new ItemStack(Items.ITEM_FRAME)), Component.translatable("titanium.recipes.get.ship"), Component.translatable("titanium.recipes.get.frame"));
      }

      private static List<ItemStack> egg(EntityType<?> type) {
         return SpawnEggItem.byId(type).map(item -> List.of(new ItemStack(item))).orElse(List.of());
      }

      private void mob(Item item, Identifier mob, String note) {
         EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(mob);
         this.drop(new ItemStack(item), egg(type), type.getDescription(), Component.translatable(note));
      }

      private void block(Block block, List<Drop> drops, List<Shown> own) {
         Item item = block.asItem();
         List<ItemStack> icon = item == Items.AIR ? List.of() : List.of(new ItemStack(item));
         for (Drop drop : drops) {
            Component note = Component.translatable(drop.need == Need.NOTHING ? "titanium.recipes.get.block" : drop.need.key);
            Shown card = new Shown(Shown.Kind.DROP, 1, List.of(), List.of(List.of(drop.stack)), icon, block.getName(), note);
            if (drop.stack.is(item)) {
               own.add(card);
            } else {
               this.sources.add(card);
            }
         }
      }

      private void drop(ItemStack stack, List<ItemStack> icon, Component name, Component note) {
         this.sources.add(new Shown(Shown.Kind.DROP, 1, List.of(), List.of(List.of(stack)), icon, name, note));
      }

      private void trade(Identifier id, JsonObject json) {
         try {
            List<ItemStack> gives = this.reader.options(json.get("gives"), true, 0);
            List<List<ItemStack>> wants = new ArrayList<>();
            for (String name : List.of("wants", "additional_wants")) {
               List<ItemStack> options = json.has(name) ? this.reader.options(json.get(name), true, 0) : List.of();
               if (!options.isEmpty()) {
                  wants.add(options);
               }
            }
            if (gives.isEmpty() || wants.isEmpty()) {
               return;
            }
            String[] parts = id.getPath().split("/");
            String who = Names.pretty(parts[0]);
            boolean leveled = parts.length > 2 && parts[1].matches("\\d+");
            Component title = leveled ? Component.translatable("titanium.recipes.get.trade_level", who, parts[1]) : Component.translatable("titanium.recipes.get.trade", who);
            this.sources.add(new Shown(Shown.Kind.TRADE, wants.size(), wants, List.of(gives), List.of(), title, Component.empty()));
         } catch (RuntimeException e) {
            LOGGER.debug("Titanium can't show the trade {}", id, e);
         }
      }

      private static Place place(Identifier id) {
         String path = id.getPath();
         int cut = path.indexOf('/');
         String first = cut < 0 ? "" : path.substring(0, cut), rest = Names.pretty(path.substring(cut + 1));
         return switch (first) {
            case "chests" -> new Place(Items.CHEST, rest, "titanium.recipes.get.chest");
            case "barrels" -> new Place(Items.BARREL, rest, "titanium.recipes.get.chest");
            case "dispensers" -> new Place(Items.DISPENSER, rest, "titanium.recipes.get.chest");
            case "pots" -> new Place(Items.DECORATED_POT, rest, "titanium.recipes.get.pot");
            case "archaeology", "brush" -> new Place(Items.BRUSH, rest, "titanium.recipes.get.brush");
            case "shearing", "carve" -> new Place(Items.SHEARS, rest, "titanium.recipes.get.shear");
            case "spawners" -> new Place(Items.TRIAL_SPAWNER, rest, "titanium.recipes.get.other");
            case "till" -> new Place(Items.IRON_HOE, rest, "titanium.recipes.get.hoe");
            case "harvest" -> new Place(Items.AIR, rest, "titanium.recipes.get.harvest");
            case "charged_creeper" -> path.endsWith("/root") ? null : new Place(Items.TNT, rest, "titanium.recipes.get.charged");
            case "equipment", "blocks" -> null;
            case "gameplay" -> path.contains("fishing") ? new Place(Items.FISHING_ROD, rest, "titanium.recipes.get.fishing")
               : path.contains("barter") ? new Place(Items.GOLD_INGOT, rest, "titanium.recipes.get.barter")
               : path.contains("hero") || path.contains("gift") ? new Place(Items.AIR, rest, "titanium.recipes.get.gift")
               : new Place(Items.AIR, rest, "titanium.recipes.get.other");
            default -> new Place(Items.AIR, rest, "titanium.recipes.get.other");
         };
      }

      private List<Drop> drops(Identifier id) {
         JsonObject table = this.loot.get(id);
         if (table == null) {
            return List.of();
         }
         Map<String, Drop> found = new LinkedHashMap<>();
         Set<Identifier> open = new HashSet<>();
         open.add(id);
         try {
            this.walk(table, Need.NOTHING, found, open, 0);
         } catch (RuntimeException e) {
            LOGGER.debug("Titanium can't read the drops of {}", id, e);
         }
         return List.copyOf(found.values());
      }

      private void walk(JsonElement element, Need need, Map<String, Drop> found, Set<Identifier> open, int depth) {
         if (depth > DEEPEST) {
            return;
         }
         if (element instanceof JsonArray array) {
            array.forEach(entry -> this.walk(entry, need, found, open, depth));
            return;
         }
         if (!(element instanceof JsonObject json)) {
            return;
         }
         Need own = Need.of(json), now = own == Need.NOTHING ? need : own;
         for (String name : INSIDE) {
            if (json.has(name)) {
               this.walk(json.get(name), now, found, open, depth + 1);
            }
         }
         String type = json.get("type") instanceof JsonPrimitive text ? text.getAsString() : "";
         if (type.endsWith("loot_table")) {
            JsonElement value = json.has("value") ? json.get("value") : json.get("name");
            Identifier id = value instanceof JsonPrimitive text ? Identifier.tryParse(text.getAsString()) : null;
            if (id == null) {
               this.walk(value, now, found, open, depth + 1);
            } else {
               this.inner.add(id);
               if (this.loot.containsKey(id) && open.add(id)) {
                  this.walk(this.loot.get(id), now, found, open, depth + 1);
                  open.remove(id);
               }
            }
            return;
         }
         JsonElement name = json.get("name");
         if (type.endsWith("tag") && name instanceof JsonPrimitive text) {
            name = new JsonPrimitive("#" + text.getAsString());
         }
         if (name == null && !type.isEmpty()) {
            name = json.get("items");
         }
         if (name != null) {
            List<ItemStack> stacks = this.reader.options(name, true, 0);
            if (stacks.size() <= LARGEST_TAG) {
               stacks.forEach(stack -> put(found, potion(stack, json), now));
            }
         }
      }

      private static void put(Map<String, Drop> found, ItemStack stack, Need need) {
         String key = BuiltInRegistries.ITEM.getId(stack.getItem()) + "/" + stack.getComponentsPatch().hashCode();
         Drop known = found.get(key);
         if (known == null || known.need != Need.NOTHING && need == Need.NOTHING) {
            found.put(key, new Drop(stack, need));
         }
      }

      private static ItemStack potion(ItemStack stack, JsonObject json) {
         JsonElement changes = json.has("modifier") ? json.get("modifier") : json.get("functions");
         if (changes == null) {
            return stack;
         }
         for (JsonElement change : changes instanceof JsonArray array ? array.asList() : List.of(changes)) {
            if (change instanceof JsonObject what && String.valueOf(what.get("type")).concat(String.valueOf(what.get("function"))).contains("set_potion")
               && what.get("id") instanceof JsonPrimitive text) {
               Identifier id = Identifier.tryParse(text.getAsString());
               return id == null ? stack : BuiltInRegistries.POTION.get(id).map(potion -> PotionContents.createItemStack(stack.getItem(), potion)).orElse(stack);
            }
         }
         return stack;
      }
   }
}
