package dev.titanium.recipes;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

record Shown(Kind kind, int columns, List<List<ItemStack>> inputs, List<List<ItemStack>> outputs, List<ItemStack> station, Component title, Component note) {
   static final int SLOT = 18;
   static final int MOST_COLUMNS = 9;
   private static final int ONE_ROW = 26;
   private static final int TITLE = 11;

   enum Kind {
      CRAFTING,
      COOKING,
      CUTTING,
      SMITHING,
      BREWING,
      MACHINE,
      REPAIR,
      TRADE,
      DROP
   }

   static int rows(int count, int columns) {
      return (count + columns - 1) / columns;
   }

   boolean isTitled() {
      return this.kind != Kind.DROP && !this.title.getString().isEmpty();
   }

   int titleHeight() {
      return this.isTitled() ? TITLE : 0;
   }

   int cells() {
      return this.kind == Kind.CRAFTING ? Math.max(9, this.inputs.size()) : this.inputs.size();
   }

   int outputColumns() {
      int count = this.outputs.size();
      return count <= 1 ? 1 : count <= 4 ? 2 : 3;
   }

   int height() {
      return this.kind == Kind.DROP ? ONE_ROW
         : this.titleHeight() + Math.max(ONE_ROW, Math.max(rows(this.cells(), this.columns), rows(this.outputs.size(), this.outputColumns())) * SLOT + 6);
   }
}
