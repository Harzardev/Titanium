package dev.titanium.ui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

final class ActionRow extends SettingRow {
   private final Component button;
   private final Runnable action;
   private final BooleanSupplier available;

   ActionRow(Component name, Component description, Impact impact, Component button, BooleanSupplier available, Runnable action) {
      super(name, description, impact, false);
      this.button = button;
      this.action = action;
      this.available = available;
   }

   @Override
   protected void extractControl(GuiGraphicsExtractor graphics, float elapsed) {
      this.active = this.available.getAsBoolean() && !this.isResting();
      int left = this.controlLeft();
      int right = this.controlRight();
      int top = this.getY() + 3;
      int bottom = this.getBottom() - 3;
      boolean pointed = this.isActive() && Theme.isHighlighted(this);
      Theme.rounded(graphics, left, top, right, bottom, Theme.TRACK);
      if (pointed) {
         Theme.accentBar(graphics, left + 1, top + 1, right - 1, bottom - 1, 0.0F, 0.7F);
      }
      String text = fit(this.font, this.button, right - left - 8);
      graphics.text(
         this.font, text, left + (right - left - this.font.width(text)) / 2, this.getY() + (HEIGHT - 8) / 2, this.active ? Theme.TEXT : Theme.FAINT, false
      );
   }

   @Override
   protected boolean press(double mouseX) {
      this.action.run();
      return true;
   }

   @Override
   protected boolean adjust(int direction) {
      return false;
   }

   @Override
   protected Component value() {
      return this.button;
   }
}
