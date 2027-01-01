package dev.titanium.items;

import dev.titanium.ui.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.state.MapRenderState;

final class MapTooltip implements ClientTooltipComponent {
   private static final int SIZE = 96;
   private final Preview.Drawing drawing;
   private final MapRenderState state = new MapRenderState();

   MapTooltip(Preview.Drawing drawing) {
      this.drawing = drawing;
   }

   @Override
   public int getHeight(Font font) {
      return SIZE + 8;
   }

   @Override
   public int getWidth(Font font) {
      return SIZE + 4;
   }

   @Override
   public boolean showTooltipWithItemInHand() {
      return true;
   }

   @Override
   public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics) {
      Theme.rounded(graphics, x, y, x + SIZE + 4, y + SIZE + 4, Theme.TRACK);
      graphics.fill(x + 2, y + 2, x + 2 + SIZE, y + 2 + SIZE, 0xFFD6BE96);
      Minecraft.getInstance().getMapRenderer().extractRenderState(this.drawing.id(), this.drawing.data(), this.state);
      graphics.pose().pushMatrix();
      graphics.pose().translate(x + 2.0F, y + 2.0F);
      graphics.pose().scale(SIZE / 128.0F, SIZE / 128.0F);
      graphics.map(this.state);
      graphics.pose().popMatrix();
   }
}
