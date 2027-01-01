package dev.titanium.ui;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

class ChoiceRow<T> extends SettingRow {
   private static final int ARROW = 14;
   private final Supplier<List<T>> choices;
   private final Supplier<T> getter;
   private final Consumer<T> setter;
   private final Function<T, Component> label;

   ChoiceRow(
      Component name, Component description, Impact impact, Supplier<List<T>> choices, Supplier<T> getter, Consumer<T> setter, Function<T, Component> label
   ) {
      super(name, description, impact, false);
      this.choices = choices;
      this.getter = getter;
      this.setter = setter;
      this.label = label;
   }

   @Override
   protected void extractControl(GuiGraphicsExtractor graphics, float elapsed) {
      int left = this.controlLeft();
      int right = this.controlRight();
      int top = this.getY() + 3;
      int bottom = this.getBottom() - 3;
      Theme.rounded(graphics, left, top, right, bottom, Theme.TRACK);
      boolean pointed = this.isActive() && this.isHovered();
      this.arrow(graphics, left, top, bottom, "<", pointed && graphics.mouseX() >= left && graphics.mouseX() < left + ARROW);
      this.arrow(graphics, right - ARROW, top, bottom, ">", pointed && graphics.mouseX() >= left + ARROW && graphics.mouseX() < right);
      String text = fit(this.font, this.value(), right - left - ARROW * 2);
      graphics.text(
         this.font, text, left + (right - left - this.font.width(text)) / 2, this.getY() + (HEIGHT - 8) / 2, this.active ? Theme.TEXT : Theme.FAINT, false
      );
   }

   private void arrow(GuiGraphicsExtractor graphics, int left, int top, int bottom, String text, boolean pointed) {
      if (pointed) {
         Theme.rounded(graphics, left, top, left + ARROW, bottom, Theme.ROW_ACTIVE);
      }
      graphics.text(this.font, text, left + (ARROW - this.font.width(text)) / 2, this.getY() + (HEIGHT - 8) / 2, pointed ? Theme.TEXT : Theme.MUTED, false);
   }

   @Override
   protected boolean press(double mouseX) {
      return this.adjust(mouseX < this.controlLeft() + ARROW && mouseX >= this.controlLeft() ? -1 : 1);
   }

   @Override
   protected boolean adjust(int direction) {
      List<T> list = this.choices.get();
      if (list.isEmpty()) {
         return false;
      }
      int index = list.indexOf(this.getter.get());
      this.setter.accept(list.get(index < 0 ? direction > 0 ? 0 : list.size() - 1 : Math.floorMod(index + direction, list.size())));
      return true;
   }

   @Override
   protected Component value() {
      return this.label.apply(this.getter.get());
   }
}
