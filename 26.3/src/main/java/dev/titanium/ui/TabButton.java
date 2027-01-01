package dev.titanium.ui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class TabButton extends AbstractWidget {
   private final Runnable action;
   private final BooleanSupplier selected;
   private final boolean filled;

   TabButton(Component text, boolean filled, BooleanSupplier selected, Runnable action) {
      super(0, 0, 0, 18, text);
      this.filled = filled;
      this.selected = selected;
      this.action = action;
   }

   @Override
   protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      boolean chosen = this.selected.getAsBoolean();
      boolean highlighted = this.isActive() && Theme.isHighlighted(this);
      if (this.filled) {
         Theme.rounded(graphics, this.getX(), this.getY(), this.getRight(), this.getBottom(), this.isActive() ? Theme.TRACK : Theme.ROW);
         if (highlighted) {
            Theme.accentBar(graphics, this.getX() + 1, this.getY() + 1, this.getRight() - 1, this.getBottom() - 1, 0.0F, 0.7F);
         }
      } else if (chosen || highlighted) {
         Theme.rounded(graphics, this.getX(), this.getY(), this.getRight(), this.getBottom(), chosen ? Theme.ROW_ACTIVE : Theme.ROW);
      }
      if (chosen) {
         for (int y = this.getY() + 3; y < this.getBottom() - 3; y++) {
            graphics.fill(this.getX(), y, this.getX() + 2, y + 1, Theme.accent((y - this.getY()) / (float) this.getHeight()));
         }
      }
      var font = Minecraft.getInstance().font;
      String text = SettingRow.fit(font, this.getMessage(), this.getWidth() - 10);
      int x = this.filled ? this.getX() + (this.getWidth() - font.width(text)) / 2 : this.getX() + 8;
      graphics.text(font, text, x, this.getY() + (this.getHeight() - 8) / 2, !this.isActive() ? Theme.FAINT : chosen || highlighted || this.filled ? Theme.TEXT : Theme.MUTED, false);
      this.handleCursor(graphics);
   }

   @Override
   public void onClick(MouseButtonEvent event, boolean doubleClick) {
      this.action.run();
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (!this.isActive() || !event.isSelection()) {
         return false;
      }
      this.playDownSound(Minecraft.getInstance().getSoundManager());
      this.action.run();
      return true;
   }

   @Override
   protected void updateWidgetNarration(NarrationElementOutput output) {
      this.defaultButtonNarrationText(output);
   }
}
