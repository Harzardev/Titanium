package dev.titanium.apps.web;

import dev.titanium.qol.display.OwnDisplay;
import dev.titanium.qol.Toggles;
import dev.titanium.ui.Quads;
import dev.titanium.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class SmallPlayer extends OwnDisplay {
   private static final Quads QUADS = new Quads();
   private static SmallPlayer only;

   public SmallPlayer() {
      super(Toggles.YOUTUBE, "youtube", 1.0F, 0.88F);
      only = this;
   }

   static float scale() {
      return only == null ? 1.0F : only.place.get().scale();
   }

   @Override
   protected boolean measure(boolean sample) {
      this.width = Videos.WIDTH;
      this.height = Videos.HEIGHT;
      return sample ? Page.YOUTUBE.isOn() : Videos.isSmall();
   }

   @Override
   protected boolean hasBackdrop() {
      return false;
   }

   @Override
   protected void draw(GuiGraphicsExtractor graphics, boolean sample) {
      Theme.rounded(graphics, -1, -1, this.width + 1, this.height + 1, Theme.LINE);
      graphics.fill(0, 0, this.width, this.height, 0xFF0B0D11);
      if (!sample) {
         Page.YOUTUBE.update();
         QUADS.box(0.0F, 0.0F, this.width, this.height, 0.0F, 0.0F, 1.0F, 1.0F, 0xFFFFFFFF);
         QUADS.draw(graphics, Page.YOUTUBE.picture.setup());
      }
      int middle = this.width / 2, y = this.height / 2;
      if (sample) {
         icon(graphics, middle - 10, y - 11, 20);
         String name = "YouTube";
         graphics.text(this.font(), name, middle - this.font().width(name) / 2, y + 10, Theme.MUTED, false);
      } else if (Videos.isPaused()) {
         Theme.rounded(graphics, middle - 11, y - 11, middle + 11, y + 11, 0xB0101318);
         graphics.fill(middle - 5, y - 6, middle - 1, y + 6, Theme.TEXT);
         graphics.fill(middle + 1, y - 6, middle + 5, y + 6, Theme.TEXT);
      }
   }

   static void icon(GuiGraphicsExtractor graphics, int left, int top, int width) {
      int height = width * 7 / 10, start = top + (width - height) / 2;
      Theme.rounded(graphics, left, start, left + width, start + height, 0xFFE0332C);
      int size = height / 2, x = left + width / 2 - size / 3, y = start + (height - size) / 2;
      for (int row = 0; row < size; row++) {
         int wide = Math.max(1, Math.min(row + 1, size - row) * 2 - (size % 2 == 0 ? 0 : 1));
         graphics.fill(x, y + row, x + Math.min(wide, size), y + row + 1, 0xFFFFFFFF);
      }
   }
}
