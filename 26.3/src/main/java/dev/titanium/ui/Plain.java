package dev.titanium.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class Plain extends Screen {
   protected Plain(Component title) {
      super(title);
   }

   protected abstract void paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY);

   protected void paintOver(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
   }

   protected int shade() {
      return 0x90000000;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      if (this.minecraft.level == null) {
         super.extractBackground(graphics, mouseX, mouseY, partialTick);
      }
      if (this.shade() != 0) {
         graphics.fill(0, 0, this.width, this.height, this.shade());
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      this.paint(graphics, mouseX, mouseY);
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      this.paintOver(graphics, mouseX, mouseY);
   }
}
