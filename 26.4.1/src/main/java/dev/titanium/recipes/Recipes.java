package dev.titanium.recipes;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import dev.titanium.api.RecipeCard;
import dev.titanium.api.RecipeSource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.concurrent.CompletableFuture;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PotionIngredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.enchantment.Repairable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class Recipes {
   private static final Logger LOGGER = LoggerFactory.getLogger("Titanium");
   private static final Recipes NONE = new Recipes(List.of());
   private static final String MINECRAFT = "minecraft";
   private static CompletableFuture<Recipes> current = CompletableFuture.completedFuture(NONE);
   private static CompletableFuture<Sources> sources = CompletableFuture.completedFuture(Sources.NONE);
   private static Object origin;
   private static int unlocked;
   private final List<Shown> all;
   private final Map<Item, List<Shown>> ways = new IdentityHashMap<>();
   private final Map<Item, List<Shown>> uses = new IdentityHashMap<>();

   private Recipes(List<Shown> recipes) {
      this.all = recipes;
      for (Shown shown : recipes) {
         if (shown.kind() != Shown.Kind.REPAIR) {
            index(this.ways, shown.outputs(), shown);
         }
         index(this.uses, shown.inputs(), shown);
      }
   }

   static void index(Map<Item, List<Shown>> map, List<List<ItemStack>> stacks, Shown shown) {
      Set<Item> items = new LinkedHashSet<>();
      stacks.forEach(options -> options.forEach(stack -> items.add(stack.getItem())));
      for (Item item : items) {
         if (item != Items.AIR) {
            map.computeIfAbsent(item, key -> new ArrayList<>()).add(shown);
         }
      }
   }

   static void forget() {
      origin = null;
      current = CompletableFuture.completedFuture(NONE);
      sources = CompletableFuture.completedFuture(Sources.NONE);
   }

   private static List<RecipeDisplay> unlocked(Minecraft minecraft) {
      return minecraft.player == null ? List.of()
         : minecraft.player.getRecipeBook().getCollections().stream().flatMap(collection -> collection.getRecipes().stream()).map(entry -> entry.display()).distinct().toList();
   }

   static void refresh(Minecraft minecraft) {
      ClientLevel level = minecraft.level;
      if (level == null) {
         return;
      }
      IntegratedServer server = minecraft.getSingleplayerServer();
      RecipeManager manager = server == null ? null : server.getRecipeManager();
      List<RecipeDisplay> known = manager == null ? unlocked(minecraft) : List.of();
      Object source = manager == null ? level.registryAccess() : manager;
      if (origin == source && unlocked == known.size()) {
         return;
      }
      boolean isNew = origin != source;
      origin = source;
      unlocked = known.size();
      HolderLookup.Provider registries = manager == null ? level.registryAccess() : server.registryAccess();
      ContextMap context = SlotDisplayContext.fromLevel(level);
      Collection<RecipeHolder<?>> loaded = manager == null ? null : List.copyOf(manager.getRecipes());
      current = CompletableFuture.supplyAsync(() -> new Recipes(new Collector(registries, context).collect(loaded, known))).exceptionally(problem -> {
         LOGGER.warn("Titanium could not read the recipes", problem);
         return NONE;
      });
      if (isNew) {
         HolderLookup.Provider tables = server == null ? null : server.reloadableRegistries().lookup();
         sources = CompletableFuture.supplyAsync(() -> Sources.read(tables, registries, context)).exceptionally(problem -> {
            LOGGER.warn("Titanium could not read where items come from", problem);
            return Sources.NONE;
         });
      }
   }

   static Recipes now() {
      return current.getNow(null);
   }

   static Sources sources() {
      return sources.getNow(null);
   }

   private static final class Collector {
      private final HolderLookup.Provider registries;
      private final ContextMap context;
      private final RegistryOps<JsonElement> ops;
      private final Reader reader;
      private final List<Shown> shown = new ArrayList<>();
      private final Set<String> seen = new HashSet<>();

      Collector(HolderLookup.Provider registries, ContextMap context) {
         this.registries = registries;
         this.context = context;
         this.ops = registries.createSerializationContext(JsonOps.INSTANCE);
         this.reader = new Reader(registries, context);
      }

      List<Shown> collect(Collection<RecipeHolder<?>> loaded, List<RecipeDisplay> known) {
         if (loaded == null) {
            ModFiles.read("recipe").forEach((id, json) -> this.tryTo(id, () -> this.file(json)));
            for (RecipeDisplay display : known) {
               this.tryTo(display.type(), () -> this.add(this.card(display, Component.empty())));
            }
         } else {
            for (RecipeHolder<?> holder : loaded) {
               this.tryTo(holder.id(), () -> this.recipe(holder.value(), null));
            }
            ModFiles.read("recipe").forEach((id, json) -> {
               Identifier type = type(json, null);
               if (type != null && !BuiltInRegistries.RECIPE_SERIALIZER.containsKey(type)) {
                  this.tryTo(id, () -> this.machine(type, json));
               }
            });
         }
         for (ModFiles.File file : ModFiles.unusualRecipes()) {
            this.tryTo(file.folder(), () -> this.machine(type(file.json(), file.folder()), file.json()));
         }
         this.fromMods();
         this.repairs();
         this.shown.sort(Comparator.comparing(Shown::kind));
         return List.copyOf(this.shown);
      }

      private void tryTo(Object what, Runnable task) {
         try {
            task.run();
         } catch (RuntimeException | LinkageError | StackOverflowError e) {
            LOGGER.debug("Titanium can't show the recipe {}", what, e);
         }
      }

      private void fromMods() {
         for (EntrypointContainer<RecipeSource> mod : FabricLoader.getInstance().getEntrypointContainers(RecipeSource.ENTRYPOINT, RecipeSource.class)) {
            this.tryTo(mod.getProvider().getMetadata().getId(), () -> mod.getEntrypoint().addRecipes(this.registries, card -> this.add(this.card(card))));
         }
      }

      private Shown card(RecipeCard card) {
         return new Shown(Shown.Kind.MACHINE, card.columns(), card.inputs(), card.outputs(), card.machine(), card.title(), card.note());
      }

      private void add(Shown card) {
         if (card != null && !card.outputs().isEmpty() && this.seen.add(mark(card))) {
            this.shown.add(card);
         }
      }

      private static String mark(Shown card) {
         StringBuilder text = new StringBuilder(card.kind().name());
         Stream.concat(Stream.concat(card.inputs().stream(), Stream.of(card.station())), card.outputs().stream()).forEach(options -> {
            text.append('|');
            options.stream().limit(12L).forEach(stack -> text.append(BuiltInRegistries.ITEM.getId(stack.getItem())).append('x').append(stack.getCount()).append('c')
               .append(stack.getComponentsPatch().hashCode()).append(','));
            text.append(options.size());
         });
         return text.toString();
      }

      private static Identifier type(JsonObject json, Identifier usual) {
         Identifier type = json.get("type") instanceof JsonPrimitive text && text.isString() ? Identifier.tryParse(text.getAsString()) : null;
         return type == null ? usual : type;
      }

      private void file(JsonObject json) {
         Recipe<?> recipe = null;
         try {
            recipe = Recipe.DIRECT_CODEC.parse(this.ops, json).result().orElse(null);
         } catch (RuntimeException | LinkageError e) {
            LOGGER.debug("Titanium reads a recipe by itself", e);
         }
         if (recipe == null) {
            this.machine(type(json, Identifier.withDefaultNamespace("unknown")), json);
         } else {
            this.recipe(recipe, json);
         }
      }

      private void recipe(Recipe<?> recipe, JsonObject json) {
         if (recipe instanceof BrewingRecipe brewing) {
            List<List<ItemStack>> inputs = List.of(this.potions(brewing.getInput()), this.potions(brewing.getReagent()));
            this.add(
               new Shown(
                  Shown.Kind.BREWING, 2, inputs, List.of(List.of(brewing.getOutput().create())), List.of(new ItemStack(Items.BREWING_STAND)), Component.empty(), Component.empty()
               )
            );
            return;
         }
         Identifier type = Objects.requireNonNullElse(BuiltInRegistries.RECIPE_TYPE.getKey(recipe.getType()), Identifier.withDefaultNamespace("unknown"));
         int before = this.shown.size();
         boolean any = false;
         for (RecipeDisplay display : recipe.display()) {
            Shown card = this.card(display, Names.machine(type));
            any |= card != null;
            this.add(card);
         }
         if (any || this.shown.size() > before) {
            return;
         }
         JsonObject text = json != null ? json : Recipe.DIRECT_CODEC.encodeStart(this.ops, recipe).result().orElse(null) instanceof JsonObject encoded ? encoded : new JsonObject();
         Identifier maker = type(text, type);
         if (maker.getNamespace().equals(MINECRAFT) && this.special(maker.getPath(), text)) {
            return;
         }
         Reader.Parts parts = this.reader.read(text);
         if (parts.outputs.isEmpty()) {
            recipe.display().forEach(display -> {
               List<ItemStack> result = this.stacks(display.result());
               if (!result.isEmpty()) {
                  parts.outputs.add(result);
               }
            });
         }
         if (parts.inputs.isEmpty()) {
            recipe.placementInfo().ingredients().forEach(ingredient -> parts.inputs.add(this.stacks(ingredient.display())));
         }
         this.machine(type.getNamespace().equals(MINECRAFT) ? type : maker.getNamespace().equals(MINECRAFT) ? type : maker, parts);
      }

      private void machine(Identifier type, JsonObject json) {
         this.machine(type, this.reader.read(json));
      }

      private void machine(Identifier type, Reader.Parts parts) {
         if (parts.outputs.isEmpty() || parts.inputs.isEmpty()) {
            return;
         }
         boolean crafting = type.getNamespace().equals(MINECRAFT) && type.getPath().startsWith("crafting");
         Component note = parts.ticks > 0 ? seconds(parts.ticks) : crafting && parts.columns == 0 ? Component.translatable("titanium.recipes.loose") : Component.empty();
         if (parts.extra.length() > 0) {
            note = Component.literal(note.getString().isEmpty() ? parts.extra.toString() : note.getString() + ", " + parts.extra);
         }
         this.add(
            new Shown(
               crafting ? Shown.Kind.CRAFTING : Shown.Kind.MACHINE, crafting && parts.columns == 0 ? 3 : parts.columns(), List.copyOf(parts.inputs), List.copyOf(parts.outputs), Names.station(type),
               Names.machine(type), note
            )
         );
      }

      private boolean special(String path, JsonObject json) {
         switch (path) {
            case "crafting_special_mapextending" -> {
               List<ItemStack> paper = List.of(new ItemStack(Items.PAPER)), map = List.of(new ItemStack(Items.FILLED_MAP));
               this.crafting(List.of(paper, paper, paper, paper, map, paper, paper, paper, paper), map, false);
            }
            case "crafting_special_bannerduplicate" -> {
               List<ItemStack> banner = this.reader.options(json.get("banner"), true, 0);
               if (!banner.isEmpty()) {
                  this.crafting(List.of(banner, banner), banner.stream().map(stack -> stack.copyWithCount(2)).toList(), true);
               }
            }
            case "crafting_special_repairitem" -> {
            }
            default -> {
               return false;
            }
         }
         return true;
      }

      private void crafting(List<List<ItemStack>> inputs, List<ItemStack> result, boolean loose) {
         this.add(
            new Shown(
               Shown.Kind.CRAFTING, 3, inputs, List.of(result), List.of(new ItemStack(Items.CRAFTING_TABLE)), Component.empty(),
               loose ? Component.translatable("titanium.recipes.loose") : Component.empty()
            )
         );
      }

      private void repairs() {
         Component title = Component.translatable("titanium.recipes.repair");
         for (Item item : BuiltInRegistries.ITEM) {
            ItemStack whole = new ItemStack(item);
            if (!whole.isDamageableItem()) {
               continue;
            }
            ItemStack damaged = whole.copy();
            damaged.setDamageValue(whole.getMaxDamage() * 2 / 3);
            Repairable repairable = whole.get(DataComponents.REPAIRABLE);
            if (repairable != null && repairable.items().size() > 0) {
               List<ItemStack> material = repairable.items().stream().map(ItemStack::new).toList();
               this.add(
                  new Shown(Shown.Kind.REPAIR, 2, List.of(List.of(damaged), material), List.of(List.of(whole)), List.of(new ItemStack(Items.ANVIL)), title, Component.empty())
               );
            }
            this.add(
               new Shown(
                  Shown.Kind.REPAIR, 2, List.of(List.of(damaged), List.of(damaged)), List.of(List.of(whole)), List.of(new ItemStack(Items.CRAFTING_TABLE)), title,
                  Component.empty()
               )
            );
         }
      }

      private Shown card(RecipeDisplay display, Component title) {
         List<ItemStack> results = this.stacks(display.result());
         if (results.isEmpty()) {
            return null;
         }
         List<List<ItemStack>> outputs = List.of(results);
         List<ItemStack> station = this.stacks(display.craftingStation());
         return switch (display) {
            case ShapedCraftingRecipeDisplay shaped -> {
               List<List<ItemStack>> grid = new ArrayList<>();
               int columns = Math.clamp(shaped.width(), 3, Shown.MOST_COLUMNS), rows = Math.max(3, shaped.height());
               for (int i = 0; i < columns * rows; i++) {
                  int x = i % columns, y = i / columns;
                  grid.add(x < shaped.width() && y < shaped.height() ? this.stacks(shaped.ingredients().get(x + y * shaped.width())) : List.of());
               }
               yield new Shown(Shown.Kind.CRAFTING, columns, grid, outputs, station, title, Component.empty());
            }
            case ShapelessCraftingRecipeDisplay loose -> new Shown(
               Shown.Kind.CRAFTING, loose.ingredients().size() > 9 ? 5 : 3, loose.ingredients().stream().map(this::stacks).toList(), outputs, station, title,
               Component.translatable("titanium.recipes.loose")
            );
            case FurnaceRecipeDisplay furnace -> new Shown(
               Shown.Kind.COOKING, 1, List.of(this.stacks(furnace.ingredient())), outputs, station, title, furnace.duration() > 0 ? seconds(furnace.duration()) : Component.empty()
            );
            case StonecutterRecipeDisplay cutter ->
               new Shown(Shown.Kind.CUTTING, 1, List.of(this.stacks(cutter.input())), outputs, station, title, Component.empty());
            case SmithingRecipeDisplay smithing -> new Shown(
               Shown.Kind.SMITHING, 3, List.of(this.stacks(smithing.template()), this.stacks(smithing.base()), this.stacks(smithing.addition())), outputs, station, title,
               Component.empty()
            );
            default -> null;
         };
      }

      private static Component seconds(int ticks) {
         return Component.translatable("titanium.recipes.time", ticks % 20 == 0 ? Integer.toString(ticks / 20) : String.format(Locale.ROOT, "%.1f", ticks / 20.0F));
      }

      private List<ItemStack> stacks(SlotDisplay display) {
         return display.resolveForStacks(this.context).stream().filter(stack -> !stack.isEmpty()).toList();
      }

      private List<ItemStack> potions(PotionIngredient wanted) {
         Ingredient ingredient = wanted.ingredient();
         List<ItemStack> plain = this.stacks(ingredient.display());
         if (wanted.potions().isEmpty()) {
            return plain;
         }
         List<ItemStack> found = new ArrayList<>();
         for (ItemStack stack : plain) {
            BuiltInRegistries.POTION.listElements().forEach(potion -> {
               ItemStack filled = PotionContents.createItemStack(stack.getItem(), potion);
               if (wanted.test(filled)) {
                  found.add(filled);
               }
            });
         }
         return found.isEmpty() ? plain : found;
      }
   }

   List<Shown> named(String search, boolean making) {
      if (search.isBlank()) {
         return this.all.stream().filter(shown -> !making || shown.kind() != Shown.Kind.REPAIR).toList();
      }
      String[] words = words(search);
      Map<Item, Boolean> plain = new IdentityHashMap<>();
      return this.all.stream()
         .filter(shown -> making ? shown.kind() != Shown.Kind.REPAIR && isNamed(shown.outputs(), words, plain) : isNamed(shown.inputs(), words, plain))
         .toList();
   }

   static boolean isNamed(List<List<ItemStack>> slots, String[] words, Map<Item, Boolean> plain) {
      for (List<ItemStack> options : slots) {
         for (ItemStack option : options) {
            boolean fits = option.getComponentsPatch().isEmpty() ? plain.computeIfAbsent(option.getItem(), item -> fits(option, words)) : fits(option, words);
            if (fits) {
               return true;
            }
         }
      }
      return false;
   }

   static String[] words(String search) {
      return search.toLowerCase(Locale.ROOT).strip().split("\\s+");
   }

   static boolean fits(ItemStack stack, String[] words) {
      String name = null;
      for (String word : words) {
         if (word.startsWith("@")) {
            if (!Names.isFrom(stack, word.substring(1))) {
               return false;
            }
            continue;
         }
         if (name == null) {
            name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
         }
         if (!name.contains(word)) {
            return false;
         }
      }
      return true;
   }

   List<Shown> of(ItemStack stack, boolean making) {
      return exact((making ? this.ways : this.uses).getOrDefault(stack.getItem(), List.of()), stack, making);
   }

   static List<Shown> exact(List<Shown> found, ItemStack stack, boolean making) {
      DataComponentPatch wanted = kind(stack);
      if (found.isEmpty() || wanted.isEmpty() && found.stream().allMatch(shown -> isPlain(making ? shown.outputs() : shown.inputs(), stack.getItem()))) {
         return found;
      }
      List<Shown> exact = found.stream().filter(shown -> fits(making ? shown.outputs() : shown.inputs(), stack.getItem(), wanted, !making)).toList();
      return exact.isEmpty() ? found : exact;
   }

   private static DataComponentPatch kind(ItemStack stack) {
      return stack.getComponentsPatch().forget(
         type -> type == DataComponents.DAMAGE || type == DataComponents.CUSTOM_NAME || type == DataComponents.REPAIR_COST || type == DataComponents.ENCHANTMENTS
            || type == DataComponents.LORE
      );
   }

   private static boolean isPlain(List<List<ItemStack>> slots, Item item) {
      for (List<ItemStack> options : slots) {
         for (ItemStack option : options) {
            if (option.is(item) && !option.getComponentsPatch().isEmpty()) {
               return false;
            }
         }
      }
      return true;
   }

   private static boolean fits(List<List<ItemStack>> slots, Item item, DataComponentPatch wanted, boolean orPlain) {
      for (List<ItemStack> options : slots) {
         for (ItemStack option : options) {
            if (option.is(item)) {
               DataComponentPatch own = kind(option);
               if (own.equals(wanted) || orPlain && own.isEmpty()) {
                  return true;
               }
            }
         }
      }
      return false;
   }
}
