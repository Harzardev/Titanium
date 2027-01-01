package dev.titanium.ui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class ToggleRow extends SettingRow {
   private static final int SWITCH_WIDTH = 24;
   private static final int SWITCH_HEIGHT = 12;
   private static final float SLIDE_MILLIS = 110.0F;
   private final BooleanSupplier getter;
   private final Consumer<Boolean> setter;
   private float slide;

   ToggleRow(Component name, Component description, Impact impact, boolean gain, BooleanSupplier getter, Consumer<Boolean> setter) {
      super(name, description, impact, gain);
      this.getter = getter;
      this.setter = setter;
      this.slide = getter.getAsBoolean() ? 1.0F : 0.0F;
   }

   @Override
   protected void extractControl(GuiGraphicsExtractor graphics, float elapsed) {
      boolean on = this.getter.getAsBoolean();
      this.slide = approach(this.slide, on ? 1.0F : 0.0F, elapsed / SLIDE_MILLIS);
      int right = this.controlRight();
      int left = right - SWITCH_WIDTH;
      int top = this.getY() + (HEIGHT - SWITCH_HEIGHT) / 2;
      int bottom = top + SWITCH_HEIGHT;
      Theme.rounded(graphics, left, top, right, bottom, Theme.TRACK);
      int knob = left + 2 + Math.round(this.slide * (SWITCH_WIDTH - 12));
      if (this.slide > 0.0F) {
         for (int x = left + 1; x < Math.min(right - 1, knob + 4); x++) {
            graphics.fill(x, top + 1, x + 1, bottom - 1, Theme.accent((x - left) * 0.6F / SWITCH_WIDTH));
         }
      }
      Theme.rounded(graphics, knob, top + 2, knob + 8, bottom - 2, this.active ? Theme.KNOB : Theme.MUTED);
      Component text = on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
      graphics.text(this.font, text, left - 6 - this.font.width(text), this.getY() + (HEIGHT - 8) / 2, on ? Theme.TEXT : Theme.MUTED, false);
   }

   @Override
   protected boolean press(double mouseX) {
      this.setter.accept(!this.getter.getAsBoolean());
      return true;
   }

   @Override
   protected boolean adjust(int direction) {
      boolean target = direction > 0;
      if (this.getter.getAsBoolean() != target) {
         this.setter.accept(target);
      }
      return true;
   }

   @Override
   protected Component value() {
      return this.getter.getAsBoolean() ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
   }
}
