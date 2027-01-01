package dev.titanium.building;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.apps.Apps;
import dev.titanium.ui.Plain;
import dev.titanium.ui.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

final class BuildingScreen extends Plain {
   private static final int SLOT = 18;
   private static final int COLUMNS = 7;
   private static final int SIDE = COLUMNS * SLOT + 14;
   private static final int WIDTH = 360;
   private static final int HEIGHT = 214;
   private static String lastSearch = "";
   private static boolean choosingWanted;
   private final List<AbstractWidget> needRegion = new ArrayList<>();
   private final List<AbstractWidget> needBlock = new ArrayList<>();
   private AbstractWidget pasteButton;
   private AbstractWidget turnButton;
   private AbstractWidget flipButton;
   private AbstractWidget undoButton;
   private AbstractWidget redoButton;
   private EditBox search;
   private List<ItemStack> found = List.of();
   private ItemStack pointed = ItemStack.EMPTY;
   private double scroll;

   BuildingScreen() {
      super(Component.translatable("titanium.building.title"));
   }

   private int left() {
      return Math.max(2, (this.width - WIDTH) / 2);
   }

   private int top() {
      return Math.max(2, (this.height - HEIGHT) / 2);
   }

   private int right() {
      return this.width - this.left();
   }

   private int bottom() {
      return this.height - this.top();
   }

   private int panel() {
      return this.left() + SIDE + 8;
   }

   @Override
   protected void init() {
      if (Building.filling.isEmpty() && this.minecraft.player != null && block(this.minecraft.player.getMainHandItem()) != Blocks.AIR) {
         Building.filling = this.minecraft.player.getMainHandItem().copyWithCount(1);
      }
      this.needRegion.clear();
      this.needBlock.clear();
      this.search = new EditBox(this.font, this.left() + 6, this.top() + 8, SIDE - 12, 14, Component.translatable("titanium.recipes.search"));
      this.search.setHint(Component.translatable("titanium.recipes.search"));
      this.search.setMaxLength(60);
      this.search.setValue(lastSearch);
      this.search.setResponder(value -> this.find());
      this.addRenderableWidget(this.search);
      int x = this.panel(), y = this.top() + 66, wide = (this.right() - x - 6 - 8) / 3;
      this.tool("fill", 0, 0, x, y, wide, () -> Edits.fill(Building.region(), block(Building.filling).defaultBlockState(), Edits.Shape.ALL));
      this.tool("walls", 1, 0, x, y, wide, () -> Edits.fill(Building.region(), block(Building.filling).defaultBlockState(), Edits.Shape.WALLS));
      this.tool("shell", 2, 0, x, y, wide, () -> Edits.fill(Building.region(), block(Building.filling).defaultBlockState(), Edits.Shape.SHELL));
      this.tool(
         "replace", 0, 1, x, y, wide,
         () -> Edits.replace(Building.region(), Building.wanted.isEmpty() ? null : block(Building.wanted), block(Building.filling).defaultBlockState())
      );
      this.tool("delete", 1, 1, x, y, wide, () -> Edits.fill(Building.region(), Blocks.AIR.defaultBlockState(), Edits.Shape.ALL));
      this.tool("copy", 0, 2, x, y, wide, () -> Edits.copy(Building.region(), false, clip -> Building.clip = clip));
      this.tool("cut", 1, 2, x, y, wide, () -> Edits.copy(Building.region(), true, clip -> Building.clip = clip));
      this.pasteButton = this.button(Component.translatable("titanium.building.paste"), 2, 2, x, y, wide, () -> {
         Building.paste();
         this.onClose();
      });
      this.turnButton = this.button(Component.translatable("titanium.building.turn"), 0, 3, x, y, wide, () -> Building.clip = Building.clip.turned());
      this.flipButton = this.button(Component.translatable("titanium.building.flip"), 1, 3, x, y, wide, () -> Building.clip = Building.clip.flipped());
      AbstractWidget air = Theme.button(
         Component.translatable("titanium.building.air"), () -> Building.air, x + 2 * (wide + 4), y + 3 * 20, wide, 16, () -> Building.air = !Building.air
      );
      this.addRenderableWidget(air);
      this.undoButton = this.button(Component.translatable("titanium.building.undo"), 0, 4, x, y, wide, () -> Edits.undo(false));
      this.redoButton = this.button(Component.translatable("titanium.building.redo"), 1, 4, x, y, wide, () -> Edits.undo(true));
      this.button(Component.translatable("titanium.building.leave"), 2, 5, x, y, wide, () -> {
         Building.leave();
         this.onClose();
      });
      this.button(Component.translatable("titanium.building.clear"), 2, 4, x, y, wide, () -> {
         Building.first = null;
         Building.second = null;
         this.refresh();
      });
      this.find();
      this.refresh();
   }

   private void tool(String name, int column, int row, int x, int y, int wide, Runnable action) {
      (row == 0 || name.equals("replace") ? this.needBlock : this.needRegion).add(this.button(Component.translatable("titanium.building." + name), column, row, x, y, wide, () -> {
         action.run();
         this.onClose();
      }));
   }

   private AbstractWidget button(Component text, int column, int row, int x, int y, int wide, Runnable action) {
      return this.addRenderableWidget(Theme.button(text, () -> false, x + column * (wide + 4), y + row * 20, wide, 16, action));
   }

   private void refresh() {
      boolean free = Edits.percent() < 0;
      for (AbstractWidget widget : this.needRegion) {
         widget.active = free && Building.region() != null;
      }
      for (AbstractWidget widget : this.needBlock) {
         widget.active = free && Building.region() != null && !Building.filling.isEmpty();
      }
      this.pasteButton.active = this.turnButton.active = this.flipButton.active = free && Building.clip != null;
      this.undoButton.active = free && Edits.undoable() > 0;
      this.redoButton.active = free && Edits.redoable() > 0;
   }

   @Override
   public void tick() {
      this.refresh();
   }

   static Block block(ItemStack stack) {
      Item item = stack.getItem();
      return item == Items.WATER_BUCKET ? Blocks.WATER : item == Items.LAVA_BUCKET ? Blocks.LAVA : item instanceof BlockItem place ? place.getBlock() : Blocks.AIR;
   }

   private void find() {
      lastSearch = this.search.getValue();
      String[] words = lastSearch.toLowerCase(Locale.ROOT).strip().split("\\s+");
      List<ItemStack> matches = new ArrayList<>();
      for (Item item : BuiltInRegistries.ITEM) {
         if (this.minecraft.level == null || !item.isEnabled(this.minecraft.level.enabledFeatures())) {
            continue;
         }
         ItemStack stack = new ItemStack(item);
         if (block(stack) == Blocks.AIR) {
            continue;
         }
         String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
         boolean fits = true;
         for (String word : words) {
            fits &= name.contains(word);
         }
         if (fits) {
            matches.add(stack);
         }
      }
      this.found = matches;
      this.scroll = 0.0;
   }

   private int slotTop() {
      return this.top() + 42;
   }

   private int slotLeft(boolean wanted) {
      return this.panel() + (wanted ? (this.right() - this.panel()) / 2 : 0);
   }

   @Override
   protected void paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.left(), right = this.right(), top = this.top(), bottom = this.bottom(), x = this.panel();
      this.pointed = ItemStack.EMPTY;
      Theme.panel(graphics, left, top, right, bottom);
      graphics.fill(left + SIDE + 1, top + 4, left + SIDE + 2, bottom - 4, Theme.LINE);
      this.items(graphics, mouseX, mouseY);
      Region region = Building.region();
      Component size = region == null ? Component.translatable("titanium.building.pick")
         : Component.translatable("titanium.building.size", region.width(), region.height(), region.depth(), String.format("%,d", region.blocks()));
      graphics.text(this.font, Theme.fit(this.font, this.title.getString(), right - x - 6), x, top + 9, Theme.TEXT, false);
      graphics.text(this.font, Theme.fit(this.font, size.getString(), right - x - 6), x, top + 21, region == null ? Theme.FAIR : Theme.MUTED, false);
      this.choice(graphics, false, Building.filling, "titanium.building.with", mouseX, mouseY);
      this.choice(graphics, true, Building.wanted, "titanium.building.only", mouseX, mouseY);
      if (Building.clip != null) {
         Component copied = Component.translatable("titanium.building.clip", Building.clip.width(), Building.clip.height(), Building.clip.depth());
         graphics.text(this.font, Theme.fit(this.font, copied.getString(), (right - x) * 2 / 3 - 8), x, top + 66 + 5 * 20 + 4, Theme.MUTED, false);
      }
   }

   @Override
   protected void paintOver(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      if (!this.pointed.isEmpty()) {
         graphics.setTooltipForNextFrame(this.font, this.pointed, mouseX, mouseY);
      }
   }

   private void choice(GuiGraphicsExtractor graphics, boolean wanted, ItemStack stack, String key, int mouseX, int mouseY) {
      int x = this.slotLeft(wanted), y = this.slotTop();
      boolean chosen = choosingWanted == wanted;
      Theme.rounded(graphics, x - 1, y - 1, x + SLOT + 1, y + SLOT + 1, chosen ? Theme.accent(0.3F) : Theme.TRACK);
      Theme.rounded(graphics, x, y, x + SLOT, y + SLOT, Theme.SIDEBAR);
      if (!stack.isEmpty()) {
         graphics.item(stack, x + 1, y + 1);
         if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT) {
            this.pointed = stack;
         }
      }
      int space = (this.right() - this.panel()) / 2 - SLOT - 10;
      graphics.text(this.font, Theme.fit(this.font, Component.translatable(key).getString(), space), x + SLOT + 5, y + 1, chosen ? Theme.TEXT : Theme.MUTED, false);
      String name = stack.isEmpty() ? Component.translatable(wanted ? "titanium.building.any" : "titanium.building.nothing_chosen").getString() : stack.getHoverName().getString();
      graphics.text(this.font, Theme.fit(this.font, name, space), x + SLOT + 5, y + 11, Theme.FAINT, false);
   }

   private void items(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int left = this.left() + 6, top = this.top() + 28, bottom = this.bottom() - 6, rows = (this.found.size() + COLUMNS - 1) / COLUMNS;
      int most = Math.max(0, rows * SLOT - (bottom - top));
      this.scroll = Math.clamp(this.scroll, 0.0, most);
      graphics.enableScissor(left, top, left + COLUMNS * SLOT, bottom);
      int start = (int) (this.scroll / SLOT), end = Math.min(rows, start + (bottom - top) / SLOT + 2);
      for (int i = start * COLUMNS; i < Math.min(this.found.size(), end * COLUMNS); i++) {
         int x = left + i % COLUMNS * SLOT, y = top + i / COLUMNS * SLOT - (int) this.scroll;
         boolean over = mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT && mouseY >= top && mouseY < bottom;
         graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, over ? 0x50FFFFFF : Theme.ROW);
         graphics.item(this.found.get(i), x + 1, y + 1);
         if (over) {
            this.pointed = this.found.get(i);
         }
      }
      graphics.disableScissor();
      if (most > 0) {
         int space = bottom - top, size = Math.max(12, space * space / (rows * SLOT)), y = top + (int) ((space - size) * this.scroll / most);
         graphics.fill(left + COLUMNS * SLOT + 1, y, left + COLUMNS * SLOT + 3, y + size, Theme.TRACK);
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (super.mouseClicked(event, doubleClick)) {
         return true;
      }
      this.setFocused(null);
      for (boolean wanted : new boolean[] {false, true}) {
         int x = this.slotLeft(wanted), y = this.slotTop();
         if (event.x() >= x && event.x() < x + (this.right() - this.panel()) / 2.0 - 6 && event.y() >= y && event.y() < y + SLOT) {
            choosingWanted = wanted;
            if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
               this.choose(ItemStack.EMPTY);
            }
            Apps.click();
            return true;
         }
      }
      if (!this.pointed.isEmpty() && event.x() < this.left() + SIDE) {
         this.choose(this.pointed);
         Apps.click();
      } else if (event.x() < this.left() || event.x() > this.right() || event.y() < this.top() || event.y() > this.bottom()) {
         this.onClose();
      }
      return true;
   }

   private void choose(ItemStack stack) {
      if (choosingWanted) {
         Building.wanted = stack;
      } else {
         Building.filling = stack;
      }
   }

   @Override
   public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
      this.scroll -= Theme.notches(scrollY) * SLOT * 2;
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (!this.search.isFocused() && event.hasControlDown() && event.key() == InputConstants.KEY_Z) {
         Edits.undo(event.hasShiftDown());
         return true;
      }
      return super.keyPressed(event);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
