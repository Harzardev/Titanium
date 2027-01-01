package dev.titanium.qol.display;

import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Toggle;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class ArmorDisplay extends OwnDisplay {
   private static final List<EquipmentSlot> ARMOR = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
   private static final int ICON = 16;
   private static final int GAP = 3;
   private static final float LOW = 0.1F;
   private static final long BLINK_MILLIS = 400L;
   private static final int WARNING = 0xFFFF3B30;
   private List<ItemStack> items = List.of();
   private int cell;

   ArmorDisplay(Toggle shown) {
      super(shown, "armor", 1.0F, 1.0F);
   }

   @Override
   protected boolean measure(boolean sample) {
      this.items = sample ? example() : this.worn();
      int text = this.items.stream().mapToInt(item -> this.font().width(text(item))).max().orElse(0);
      this.cell = ICON + (text == 0 ? 0 : GAP + text);
      boolean sideways = QualityOfLife.ARMOR_SIDEWAYS.on();
      int count = this.items.size();
      this.width = sideways ? count * (this.cell + GAP * 2) - GAP * 2 : this.cell;
      this.height = sideways ? ICON : count * (ICON + 1) - 1;
      return count > 0;
   }

   private List<ItemStack> worn() {
      List<ItemStack> result = new ArrayList<>();
      if (this.minecraft.player == null) {
         return result;
      }
      for (EquipmentSlot slot : ARMOR) {
         ItemStack item = this.minecraft.player.getItemBySlot(slot);
         if (!item.isEmpty()) {
            result.add(item);
         }
      }
      if (QualityOfLife.ARMOR_HAND.on()) {
         for (ItemStack held : List.of(this.minecraft.player.getMainHandItem(), this.minecraft.player.getOffhandItem())) {
            if (held.isDamageableItem()) {
               result.add(held);
            }
         }
      }
      return result;
   }

   private static List<ItemStack> example() {
      return List.of(damaged(new ItemStack(Items.DIAMOND_HELMET), 0.1F), damaged(new ItemStack(Items.DIAMOND_CHESTPLATE), 0.35F),
         damaged(new ItemStack(Items.DIAMOND_LEGGINGS), 0.6F), damaged(new ItemStack(Items.DIAMOND_BOOTS), 0.93F));
   }

   private static ItemStack damaged(ItemStack item, float amount) {
      item.setDamageValue((int) (item.getMaxDamage() * amount));
      return item;
   }

   private static float left(ItemStack item) {
      return 1.0F - item.getDamageValue() / (float) item.getMaxDamage();
   }

   private static String text(ItemStack item) {
      if (!item.isDamageableItem()) {
         return "";
      }
      int all = item.getMaxDamage(), left = all - item.getDamageValue();
      return switch (QualityOfLife.ARMOR_NUMBERS.get()) {
         case LEFT -> Integer.toString(left);
         case PERCENT -> (int) Math.ceil(left(item) * 100.0F) + "%";
         case LEFT_OF_ALL -> left + "/" + all;
         case NONE -> "";
      };
   }

   @Override
   protected void draw(GuiGraphicsExtractor graphics, boolean sample) {
      int x = 0, y = 0;
      boolean blink = QualityOfLife.ARMOR_WARNING.on() && Util.getMillis() / BLINK_MILLIS % 2L == 0L;
      for (ItemStack item : this.items) {
         boolean low = item.isDamageableItem() && left(item) <= LOW;
         if (low && blink) {
            graphics.fill(x - 1, y, x + ICON + 1, y + ICON, 0x90FF3B30);
         }
         graphics.fakeItem(item, x, y);
         graphics.itemDecorations(this.font(), item, x, y);
         String text = text(item);
         if (!text.isEmpty()) {
            float left = left(item);
            int color = low && blink ? WARNING : left > 0.5F ? QualityOfLife.COLOR.get().argb() : ARGB.opaque(Mth.hsvToRgb(left * 0.6F, 0.65F, 1.0F));
            line(graphics, this.font(), text, x + ICON + GAP, y + 5, color);
         }
         if (QualityOfLife.ARMOR_SIDEWAYS.on()) {
            x += this.cell + GAP * 2;
         } else {
            y += ICON + 1;
         }
      }
   }
}
