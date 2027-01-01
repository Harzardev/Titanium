package dev.titanium.recipes;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.apps.Apps;
import dev.titanium.apps.Hooks;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.ui.Plain;
import dev.titanium.ui.Theme;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.KeyMapping;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;

public final class RecipeScreen extends Plain {
   private static final int SLOT = Shown.SLOT;
   private static final int SIDE = 118;
   private static final int COLUMNS = 6;
   private static final int LONGEST_HISTORY = 40;
   private static KeyMapping makeKey;
   private static KeyMapping useKey;
   private static String lastSearch = "";
   private final Screen parent;
   private final Deque<View> history = new ArrayDeque<>();
   private View view;
   private EditBox search;
   private List<ItemStack> everything = List.of();
   private List<ItemStack> found = List.of();
   private ItemStack pointed = ItemStack.EMPTY;
   private Recipes listed;
   private Sources listedSources;
   private View listedView;
   private List<Shown> list = List.of();
   private int[] ends = {0};
   private double itemScroll;
   private double scroll;

   private enum Tab {
      MAKE,
      USE,
      GET
   }

   private record View(ItemStack stack, Tab tab, boolean chosen) {
   }

   private RecipeScreen(Screen parent, ItemStack stack, boolean making) {
      super(Component.translatable("titanium.recipes.title"));
      this.parent = parent;
      this.view = new View(stack.copyWithCount(1), making ? Tab.MAKE : Tab.USE, false);
   }

   public static void register(KeyMapping.Category category) {
      makeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.recipes", InputConstants.KEY_R, category));
      useKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.uses", InputConstants.KEY_U, category));
      ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
         if (minecraft.level == null) {
            Recipes.forget();
            Variants.forget();
         }
         while (makeKey.consumeClick()) {
            open(minecraft, true);
         }
         while (useKey.consumeClick()) {
            open(minecraft, false);
         }
      });
      ScreenEvents.AFTER_INIT.register((minecraft, screen, width, height) -> {
         if (screen instanceof AbstractContainerScreen<?> container) {
            ScreenKeyboardEvents.allowKeyPress(screen).register((opened, event) -> {
               boolean making = makeKey.matches(event);
               if (!QualityOfLife.RECIPES.on() || !making && !useKey.matches(event) || minecraft.textInputManager().textInputEnabled) {
                  return true;
               }
               ItemStack stack = Hooks.pointed(container);
               if (stack.isEmpty()) {
                  return true;
               }
               minecraft.gui.setScreen(new RecipeScreen(screen, stack, making));
               return false;
            });
         }
      });
   }

   private static void open(Minecraft minecraft, boolean making) {
      if (QualityOfLife.RECIPES.on() && minecraft.player != null && minecraft.gui.screen() == null) {
         minecraft.gui.setScreen(new RecipeScreen(null, ItemStack.EMPTY, making));
      }
   }

   private int left() {
      return Math.max(4, this.width / 2 - 190);
   }

   private int right() {
      return this.width - this.left();
   }

   private int top() {
      return Math.max(4, this.height / 2 - 130);
   }

   private int bottom() {
      return this.height - this.top();
   }

   private int gridTop() {
      return this.top() + 28;
   }

   private int cardLeft() {
      return this.left() + SIDE + 6;
   }

   private int cardTop() {
      return this.top() + 50;
   }

   @Override
   protected void init() {
      String text = this.search == null ? lastSearch : this.search.getValue();
      this.search = new EditBox(this.font, this.left() + 6, this.top() + 8, SIDE - 8, 14, Component.translatable("titanium.recipes.search"));
      this.search.setHint(Component.translatable("titanium.recipes.search"));
      this.search.setMaxLength(60);
      this.search.setValue(text);
      this.search.setResponder(value -> this.find());
      this.addRenderableWidget(this.search);
      int x = this.cardLeft(), wide = Math.min(84, (this.right() - 8 - x - 8) / 3);
      for (Tab tab : Tab.values()) {
         String key = tab == Tab.MAKE ? "titanium.recipes.make" : tab == Tab.USE ? "titanium.recipes.use" : "titanium.recipes.get";
         this.addRenderableWidget(Theme.button(Component.translatable(key), () -> this.view.tab == tab, x, this.top() + 28, wide, 16, () -> this.turn(tab)));
         x += wide + 4;
      }
      if (this.view.stack.isEmpty()) {
         this.setInitialFocus(this.search);
      }
      Recipes.refresh(this.minecraft);
      this.find();
   }

   private void turn(Tab tab) {
      this.view = new View(this.view.stack, tab, true);
      this.scroll = 0.0;
   }

   private void show(ItemStack stack, boolean making) {
      if (!stack.isEmpty()) {
         this.history.push(this.view);
         if (this.history.size() > LONGEST_HISTORY) {
            this.history.removeLast();
         }
         this.view = new View(stack.copyWithCount(1), making ? Tab.MAKE : Tab.USE, false);
         this.scroll = 0.0;
         Apps.click();
      }
   }

   private void find() {
      lastSearch = this.search.getValue();
      this.everything = Variants.all(this.minecraft);
      String[] words = Recipes.words(lastSearch);
      this.found = lastSearch.isBlank() ? this.everything : this.everything.stream().filter(stack -> Recipes.fits(stack, words)).toList();
      this.listedView = null;
      this.itemScroll = 0.0;
   }

   @Override
   protected void paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.left(), right = this.right(), top = this.top(), bottom = this.bottom();
      this.pointed = ItemStack.EMPTY;
      Theme.panel(graphics, left, top, right, bottom);
      graphics.fill(left + SIDE + 1, top + 4, left + SIDE + 2, bottom - 4, Theme.LINE);
      this.items(graphics, mouseX, mouseY);
      ItemStack stack = this.view.stack;
      int x = this.cardLeft();
      if (stack.isEmpty()) {
         graphics.text(
            this.font, Theme.fit(this.font, Component.translatable("titanium.recipes.all", this.list.size()).getString(), right - x - 6), x, top + 11, Theme.TEXT, false
         );
      } else {
         this.slot(graphics, List.of(stack), x, top + 6, mouseX, mouseY);
         graphics.text(this.font, Theme.fit(this.font, stack.getHoverName().getString(), right - x - 28), x + 22, top + 6, Theme.TEXT, false);
         graphics.text(this.font, Theme.fit(this.font, Names.mod(Names.namespace(stack)), right - x - 28), x + 22, top + 16, Theme.MUTED, false);
      }
      this.cards(graphics, mouseX, mouseY);
   }

   @Override
   protected void paintOver(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      if (!this.pointed.isEmpty()) {
         List<Component> lines = new ArrayList<>(getTooltipFromItem(this.minecraft, this.pointed));
         String mod = Names.mod(Names.namespace(this.pointed));
         if (lines.stream().noneMatch(line -> line.getString().equals(mod))) {
            lines.add(Component.literal(mod).withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
         }
         graphics.setTooltipForNextFrame(this.font, lines, this.pointed.getTooltipImage(), mouseX, mouseY, this.pointed.get(DataComponents.TOOLTIP_STYLE));
      }
   }

   private void items(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.left() + 6, top = this.gridTop(), bottom = this.bottom() - 6, rows = (this.found.size() + COLUMNS - 1) / COLUMNS;
      int most = Math.max(0, rows * SLOT - (bottom - top));
      this.itemScroll = Math.clamp(this.itemScroll, 0.0, most);
      graphics.enableScissor(left, top, left + COLUMNS * SLOT, bottom);
      int first = (int) (this.itemScroll / SLOT), last = Math.min(rows, first + (bottom - top) / SLOT + 2);
      for (int i = first * COLUMNS; i < Math.min(this.found.size(), last * COLUMNS); i++) {
         int x = left + i % COLUMNS * SLOT, y = top + i / COLUMNS * SLOT - (int) this.itemScroll;
         boolean over = mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT && mouseY >= top && mouseY < bottom;
         graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, over ? 0x50FFFFFF : Theme.ROW);
         graphics.item(this.found.get(i), x + 1, y + 1);
         if (over) {
            this.pointed = this.found.get(i);
         }
      }
      graphics.disableScissor();
      if (most > 0) {
         int space = bottom - top, size = Math.max(12, space * space / (rows * SLOT)), y = top + (int) ((space - size) * this.itemScroll / most);
         graphics.fill(left + COLUMNS * SLOT + 1, y, left + COLUMNS * SLOT + 3, y + size, Theme.TRACK);
      }
   }

   private void cards(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.cardLeft(), right = this.right() - 8, top = this.cardTop(), bottom = this.bottom() - 6;
      boolean ready = this.gather();
      List<Shown> shown = this.list;
      if (shown.isEmpty()) {
         String key = !ready ? "titanium.recipes.loading" : switch (this.view.tab) {
            case MAKE -> "titanium.recipes.no_way";
            case USE -> "titanium.recipes.no_use";
            case GET -> "titanium.recipes.no_get";
         };
         graphics.text(this.font, Theme.fit(this.font, Component.translatable(key).getString(), right - left), left, top + 6, Theme.MUTED, false);
         return;
      }
      int total = this.ends[shown.size()];
      int most = Math.max(0, total - (bottom - top));
      this.scroll = Math.clamp(this.scroll, 0.0, most);
      graphics.enableScissor(left, top, right + 6, bottom);
      int first = Math.max(0, Math.abs(Arrays.binarySearch(this.ends, (int) this.scroll) + 1) - 1);
      boolean inside = mouseY >= top && mouseY < bottom;
      for (int i = Math.min(first, shown.size() - 1); i < shown.size(); i++) {
         Shown recipe = shown.get(i);
         int y = top - (int) this.scroll + this.ends[i], height = this.ends[i + 1] - this.ends[i] - 4;
         if (y >= bottom) {
            break;
         }
         if (y + height > top) {
            Theme.rounded(graphics, left, y, right, y + height, Theme.ROW);
            if (recipe.kind() == Shown.Kind.DROP) {
               this.drop(graphics, recipe, left, y, right, inside ? mouseX : -1, mouseY);
            } else {
               this.card(graphics, recipe, left, y, right, inside ? mouseX : -1, mouseY);
            }
         }
      }
      graphics.disableScissor();
      if (most > 0) {
         int space = bottom - top, size = Math.max(12, space * space / total), at = top + (int) ((space - size) * this.scroll / most);
         graphics.fill(right + 2, at, right + 4, at + size, Theme.TRACK);
      }
   }

   private boolean gather() {
      Recipes recipes = Recipes.now();
      Sources sources = Recipes.sources();
      if (this.view.equals(this.listedView) && recipes == this.listed && sources == this.listedSources) {
         return recipes != null && sources != null;
      }
      ItemStack stack = this.view.stack;
      boolean all = stack.isEmpty();
      this.list = switch (this.view.tab) {
         case MAKE -> recipes == null ? List.of() : all ? recipes.named(lastSearch, true) : recipes.of(stack, true);
         case USE -> {
            List<Shown> uses = new ArrayList<>(recipes == null ? List.of() : all ? recipes.named(lastSearch, false) : recipes.of(stack, false));
            if (sources != null && !all) {
               uses.addAll(sources.tradesWith(stack));
            }
            yield uses;
         }
         case GET -> sources == null ? List.of() : all ? sources.named(lastSearch) : sources.of(stack);
      };
      if (this.list.isEmpty() && !all && this.view.tab == Tab.MAKE && !this.view.chosen && recipes != null && sources != null) {
         List<Shown> ways = sources.of(stack);
         if (!ways.isEmpty()) {
            this.view = new View(stack, Tab.GET, false);
            this.list = ways;
         }
      }
      if (this.listedView == null || !this.listedView.equals(this.view)) {
         this.scroll = 0.0;
      }
      this.ends = new int[this.list.size() + 1];
      for (int i = 0; i < this.list.size(); i++) {
         this.ends[i + 1] = this.ends[i] + this.list.get(i).height() + 4;
      }
      this.listed = recipes;
      this.listedSources = sources;
      this.listedView = this.view;
      return recipes != null && sources != null;
   }

   private void drop(GuiGraphicsExtractor graphics, Shown source, int left, int y, int right, int mouseX, int mouseY) {
      int x = left + 4, end = right - SLOT - 4;
      if (!source.station().isEmpty()) {
         this.slot(graphics, source.station(), x, y + 4, mouseX, mouseY);
         x += SLOT + 4;
      } else {
         x += 4;
      }
      graphics.text(this.font, Theme.fit(this.font, source.title().getString(), end - x - 4), x, y + 4, Theme.TEXT, false);
      graphics.text(this.font, Theme.fit(this.font, source.note().getString(), end - x - 4), x, y + 14, Theme.MUTED, false);
      this.slot(graphics, source.outputs().getFirst(), end, y + 4, mouseX, mouseY);
   }

   private void card(GuiGraphicsExtractor graphics, Shown recipe, int left, int y, int right, int mouseX, int mouseY) {
      int head = recipe.titleHeight(), middle = y + head + (recipe.height() - head) / 2, x = left + 4;
      if (recipe.isTitled()) {
         graphics.text(this.font, Theme.fit(this.font, recipe.title().getString(), right - left - 8), left + 5, y + 3, Theme.MUTED, false);
      }
      x = this.grid(graphics, recipe.inputs(), recipe.cells(), recipe.columns(), x, middle, mouseX, mouseY);
      graphics.fill(x + 5, middle - 1, x + 15, middle + 1, Theme.MUTED);
      for (int i = 0; i < 4; i++) {
         graphics.fill(x + 15 + i, middle - 4 + i, x + 16 + i, middle + 4 - i, Theme.MUTED);
      }
      x = this.grid(graphics, recipe.outputs(), recipe.outputs().size(), recipe.outputColumns(), x + 24, middle, mouseX, mouseY) + 6;
      if (!recipe.station().isEmpty() && right - x > 20) {
         this.slot(graphics, recipe.station(), right - SLOT - 4, middle - SLOT / 2, mouseX, mouseY);
      }
      String note = recipe.note().getString();
      int space = right - SLOT - 8 - x;
      if (!note.isEmpty() && space > 12) {
         graphics.text(this.font, Theme.fit(this.font, note, space), x, middle - 4, Theme.MUTED, false);
      }
   }

   private int grid(GuiGraphicsExtractor graphics, List<List<ItemStack>> slots, int cells, int columns, int x, int middle, int mouseX, int mouseY) {
      int top = middle - Shown.rows(cells, columns) * SLOT / 2;
      for (int i = 0; i < cells; i++) {
         this.slot(graphics, i < slots.size() ? slots.get(i) : List.of(), x + i % columns * SLOT, top + i / columns * SLOT, mouseX, mouseY);
      }
      return x + Math.min(cells, columns) * SLOT;
   }

   private void slot(GuiGraphicsExtractor graphics, List<ItemStack> options, int x, int y, int mouseX, int mouseY) {
      boolean over = mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT;
      graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, over && !options.isEmpty() ? 0x50FFFFFF : 0x40000000);
      if (!options.isEmpty()) {
         ItemStack stack = this.choose(options);
         graphics.item(stack, x + 1, y + 1);
         graphics.itemDecorations(this.font, stack, x + 1, y + 1);
         if (over) {
            this.pointed = stack;
         }
      }
   }

   private ItemStack choose(List<ItemStack> options) {
      if (options.size() > 1) {
         for (ItemStack option : options) {
            if (option.is(this.view.stack.getItem())) {
               return option;
            }
         }
      }
      return options.get((int) (Util.getMillis() / 1200L % options.size()));
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (super.mouseClicked(event, doubleClick)) {
         return true;
      }
      this.setFocused(null);
      if (!this.pointed.isEmpty()) {
         this.show(this.pointed, event.button() != InputConstants.MOUSE_BUTTON_RIGHT);
         return true;
      }
      if (event.x() < this.left() || event.x() > this.right() || event.y() < this.top() || event.y() > this.bottom()) {
         this.onClose();
      }
      return true;
   }

   @Override
   public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
      double way = Theme.notches(scrollY) * SLOT * 2;
      if (x < this.left() + SIDE) {
         this.itemScroll -= way;
      } else {
         this.scroll -= way;
      }
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (!this.search.isFocused()) {
         boolean making = makeKey.matches(event);
         if ((making || useKey.matches(event)) && !this.pointed.isEmpty()) {
            this.show(this.pointed, making);
            return true;
         }
         if (event.key() == InputConstants.KEY_BACKSPACE && !this.history.isEmpty()) {
            this.view = this.history.pop();
            this.scroll = 0.0;
            return true;
         }
         if (this.minecraft.options.keyInventory.matches(event)) {
            this.onClose();
            return true;
         }
      }
      return super.keyPressed(event);
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
