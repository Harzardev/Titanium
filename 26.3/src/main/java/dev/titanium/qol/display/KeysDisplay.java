package dev.titanium.qol.display;

import dev.titanium.qol.Clicks;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Toggle;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class KeysDisplay extends OwnDisplay {
   private static final int CELL = 18;
   private static final int GAP = 2;
   private static final int UP = 0x80000000;
   private static final int DOWN = 0xB0FFFFFF;
   private static final int DARK = 0xFF15181E;

   KeysDisplay(Toggle shown) {
      super(shown, "keys", 0.0F, 1.0F);
   }

   @Override
   protected boolean measure(boolean sample) {
      this.width = CELL * 3 + GAP * 2;
      this.height = CELL * 2 + GAP * 2 + CELL / 2 + (QualityOfLife.KEYS_MOUSE.on() ? CELL + GAP : 0);
      return this.minecraft.player != null || sample;
   }

   @Override
   protected boolean hasBackdrop() {
      return false;
   }

   @Override
   protected void draw(GuiGraphicsExtractor graphics, boolean sample) {
      Options options = this.minecraft.options;
      int step = CELL + GAP;
      this.key(graphics, options.keyUp, step, 0, CELL, CELL, null);
      this.key(graphics, options.keyLeft, 0, step, CELL, CELL, null);
      this.key(graphics, options.keyDown, step, step, CELL, CELL, null);
      this.key(graphics, options.keyRight, step * 2, step, CELL, CELL, null);
      int y = step * 2;
      if (QualityOfLife.KEYS_MOUSE.on()) {
         int half = (this.width - GAP) / 2;
         this.key(graphics, options.keyAttack, 0, y, half, CELL, "L " + Clicks.attacks());
         this.key(graphics, options.keyUse, this.width - half, y, half, CELL, "R " + Clicks.uses());
         y += step;
      }
      this.key(graphics, options.keyJump, 0, y, this.width, CELL / 2, "");
   }

   private void key(GuiGraphicsExtractor graphics, KeyMapping key, int x, int y, int width, int height, String label) {
      boolean down = key.isDown();
      graphics.fill(x, y, x + width, y + height, down ? DOWN : UP);
      int color = down ? DARK : QualityOfLife.COLOR.get().argb();
      if (label != null && label.isEmpty()) {
         graphics.fill(x + width / 4, y + height / 2, x + width - width / 4, y + height / 2 + 1, color);
         return;
      }
      String text = this.font().plainSubstrByWidth(label != null ? label : key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT), width - 2);
      graphics.text(this.font(), text, x + (width - this.font().width(text) + 1) / 2, y + (height - 7) / 2, color, !down);
   }
}
