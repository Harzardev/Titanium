package dev.titanium.ui;

import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

abstract class SettingRow extends AbstractWidget {
   static final int HEIGHT = 20;
   private static final int PADDING = 7;
   private static final float FADE_MILLIS = 120.0F;
   protected final Font font = Minecraft.getInstance().font;
   private final Component description;
   private final Impact impact;
   private final boolean gain;
   private boolean tool;
   private float glow;
   private long lastFrame;
   protected int mouseX;

   SettingRow(Component name, Component description, Impact impact, boolean gain) {
      super(0, 0, 0, HEIGHT, name);
      this.gain = gain;
      this.description = description;
      this.impact = impact;
   }

   SettingRow asTool() {
      this.tool = true;
      this.active = !this.isResting();
      return this;
   }

   boolean isResting() {
      return this.tool && !QualityOfLife.EXTRAS.on();
   }

   Component description() {
      return this.description;
   }

   Impact impact() {
      return this.impact;
   }

   Component impactText() {
      return Component.translatable(this.gain ? this.impact.gainKey() : this.impact.key());
   }

   int impactColor() {
      return this.gain ? Theme.GOOD : this.impact.color;
   }

   int controlWidth() {
      return Math.clamp(this.getWidth() * 2 / 5, 84, 150);
   }

   int controlRight() {
      return this.getRight() - PADDING;
   }

   int controlLeft() {
      return this.controlRight() - this.controlWidth();
   }

   protected abstract void extractControl(GuiGraphicsExtractor graphics, float elapsed);

   protected abstract boolean press(double mouseX);

   protected abstract boolean adjust(int direction);

   protected abstract Component value();

   @Override
   protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      this.mouseX = mouseX;
      long now = Util.getMillis();
      float elapsed = this.lastFrame == 0L ? FADE_MILLIS : now - this.lastFrame;
      this.lastFrame = now;
      if (this.tool) {
         this.active = !this.isResting();
      }
      boolean highlighted = this.isActive() && Theme.isHighlighted(this);
      this.glow = approach(this.glow, highlighted ? 1.0F : 0.0F, elapsed / FADE_MILLIS);
      int alpha = 0x14 + Math.round(this.glow * 0x14);
      Theme.rounded(graphics, this.getX(), this.getY(), this.getRight(), this.getBottom(), alpha << 24 | 0xFFFFFF);
      if (this.glow > 0.02F) {
         int inset = Math.round((1.0F - this.glow) * (HEIGHT / 2 - 3));
         graphics.fill(this.getX(), this.getY() + 3 + inset, this.getX() + 2, this.getBottom() - 3 - inset, Theme.accent(0.15F));
      }
      int space = this.controlLeft() - this.getX() - PADDING * 2;
      graphics.text(
         this.font, fit(this.font, this.getMessage(), space), this.getX() + PADDING, this.getY() + (HEIGHT - 8) / 2, this.active ? Theme.TEXT : Theme.FAINT, false
      );
      this.extractControl(graphics, elapsed);
      this.handleCursor(graphics);
   }

   static float approach(float value, float target, float amount) {
      return value < target ? Math.min(target, value + amount) : Math.max(target, value - amount);
   }

   static String fit(Font font, Component text, int width) {
      String full = text.getString();
      if (font.width(full) <= width) {
         return full;
      }
      return font.plainSubstrByWidth(full, Math.max(0, width - font.width("..."))) + "...";
   }

   @Override
   public void onClick(MouseButtonEvent event, boolean doubleClick) {
      this.press(event.x());
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (!this.isActive()) {
         return false;
      }
      if (event.isLeft()) {
         return this.adjust(-1);
      }
      if (event.isRight()) {
         return this.adjust(1);
      }
      if (event.isSelection() && this.press(Double.NaN)) {
         this.playDownSound(Minecraft.getInstance().getSoundManager());
         return true;
      }
      return false;
   }

   @Override
   protected void updateWidgetNarration(NarrationElementOutput output) {
      output.add(NarratedElementType.TITLE, Component.empty().append(this.getMessage()).append(", ").append(this.value()));
      output.add(NarratedElementType.HINT, this.description);
   }
}
