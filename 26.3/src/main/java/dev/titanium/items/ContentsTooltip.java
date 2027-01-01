package dev.titanium.items;

import dev.titanium.ui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;

final class ContentsTooltip implements ClientTooltipComponent {
   private static final int SLOT = 18;
   private static final int COLUMNS = 9;
   private static final int MOST = 54;
   private static final int[] COLORS = {
      0xFFF9FFFE, 0xFFF9801D, 0xFFC74EBD, 0xFF3AB3DA, 0xFFFED83D, 0xFF80C71F, 0xFFF38BAA, 0xFF474F52,
      0xFF9D9D97, 0xFF169C9C, 0xFF8932B8, 0xFF3C44AA, 0xFF835432, 0xFF5E7C16, 0xFFB02E26, 0xFF1D1D21
   };
   private final NonNullList<ItemStack> items;
   private final int rows;
   private final int border;

   ContentsTooltip(Preview.Contents contents) {
      int size = Math.min(contents.items().size(), MOST);
      boolean shulker = contents.owner().getItem() instanceof BlockItem item && item.getBlock() instanceof ShulkerBoxBlock;
      this.rows = Math.max(shulker ? 3 : 1, (size + COLUMNS - 1) / COLUMNS);
      this.items = NonNullList.withSize(this.rows * COLUMNS, ItemStack.EMPTY);
      contents.items().copyInto(this.items);
      DyeColor color = shulker ? ((ShulkerBoxBlock) ((BlockItem) contents.owner().getItem()).getBlock()).getColor() : null;
      this.border = color == null ? Theme.TRACK : COLORS[color.getId() & 15];
   }

   @Override
   public int getHeight(Font font) {
      return this.rows * SLOT + 8;
   }

   @Override
   public int getWidth(Font font) {
      return COLUMNS * SLOT + 4;
   }

   @Override
   public boolean showTooltipWithItemInHand() {
      return true;
   }

   @Override
   public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
      int right = x + COLUMNS * SLOT + 4, bottom = y + this.rows * SLOT + 4;
      Theme.rounded(graphics, x, y, right, bottom, this.border);
      Theme.rounded(graphics, x + 1, y + 1, right - 1, bottom - 1, Theme.SIDEBAR);
      for (int i = 0; i < this.items.size(); i++) {
         int left = x + 2 + i % COLUMNS * SLOT, top = y + 2 + i / COLUMNS * SLOT;
         graphics.fill(left + 1, top + 1, left + SLOT - 1, top + SLOT - 1, Theme.ROW);
         ItemStack stack = this.items.get(i);
         if (!stack.isEmpty()) {
            graphics.item(stack, left + 1, top + 1);
            graphics.itemDecorations(font, stack, left + 1, top + 1);
         }
      }
   }
}
