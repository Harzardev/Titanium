package dev.titanium.ui;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class SliderRow<T> extends SettingRow {
   private static final int KNOB_WIDTH = 4;
   private static final double KEY_STEP = 0.02;
   private final OptionInstance.SliderableValueSet<T> values;
   private final Supplier<T> getter;
   private final Consumer<T> setter;
   private final Function<T, Component> label;
   private T pending;
   private boolean held;

   SliderRow(
      Component name, Component description, Impact impact, OptionInstance.SliderableValueSet<T> values, Supplier<T> getter, Consumer<T> setter,
      Function<T, Component> label
   ) {
      super(name, description, impact, false);
      this.values = values;
      this.getter = getter;
      this.setter = setter;
      this.label = label;
   }

   private T shown() {
      return this.pending != null ? this.pending : this.getter.get();
   }

   private int textWidth() {
      return this.controlWidth() * 2 / 5;
   }

   private int trackLeft() {
      return this.controlLeft() + this.textWidth();
   }

   @Override
   protected void extractControl(GuiGraphicsExtractor graphics, float elapsed) {
      int left = this.trackLeft();
      int right = this.controlRight();
      int middle = this.getY() + HEIGHT / 2;
      int knob = left + (int) Math.round(Math.clamp(this.values.toSliderValue(this.shown()), 0.0, 1.0) * (right - left - KNOB_WIDTH));
      graphics.fill(left, middle - 1, right, middle + 1, Theme.TRACK);
      if (this.active) {
         Theme.accentBar(graphics, left, middle - 1, knob, middle + 1, 0.0F, (knob - left) / (float) Math.max(1, right - left));
      }
      Theme.rounded(graphics, knob, middle - 5, knob + KNOB_WIDTH, middle + 5, this.active ? Theme.KNOB : Theme.FAINT);
      String text = fit(this.font, this.value(), this.controlLeft() - this.getX() > 60 ? this.textWidth() + 24 : this.textWidth() - 5);
      graphics.text(this.font, text, left - 6 - this.font.width(text), this.getY() + (HEIGHT - 8) / 2, this.active ? Theme.TEXT : Theme.FAINT, false);
   }

   private void drag(double mouseX) {
      int left = this.trackLeft();
      double position = (mouseX - left - KNOB_WIDTH / 2.0) / (this.controlRight() - left - KNOB_WIDTH);
      T value = this.values.fromSliderValue(Math.clamp(position, 0.0, 1.0));
      if (this.values.applyValueImmediately()) {
         this.setter.accept(value);
      } else {
         this.pending = value;
      }
   }

   void commit() {
      if (this.pending != null) {
         this.setter.accept(this.pending);
         this.pending = null;
      }
   }

   @Override
   protected boolean press(double mouseX) {
      this.held = !Double.isNaN(mouseX) && mouseX >= this.trackLeft() - KNOB_WIDTH;
      if (!this.held) {
         return false;
      }
      this.drag(mouseX);
      return true;
   }

   @Override
   protected void onDrag(MouseButtonEvent event, double dx, double dy) {
      if (this.held) {
         this.drag(event.x());
      }
   }

   @Override
   public void onRelease(MouseButtonEvent event) {
      this.held = false;
      this.commit();
   }

   @Override
   protected boolean adjust(int direction) {
      T current = this.getter.get();
      T target = (direction > 0 ? this.values.next(current) : this.values.previous(current)).flatMap(this.values::validateValue).orElse(null);
      if (target == null) {
         double position = this.values.toSliderValue(current) + direction * KEY_STEP;
         target = position < 0.0 || position > 1.0 ? current : this.values.fromSliderValue(position);
      }
      if (!target.equals(current)) {
         this.setter.accept(target);
      }
      return true;
   }

   @Override
   protected Component value() {
      return this.label.apply(this.shown());
   }
}
