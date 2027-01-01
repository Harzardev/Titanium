package dev.titanium.qol;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Crosshair {
   private static final int SHADOW = 0x66000000;

   private Crosshair() {
   }

   public static boolean isReplaced() {
      return !QualityOfLife.CROSSHAIR.is(QualityOfLife.CrosshairStyle.ORIGINAL);
   }

   public static void extract(GuiGraphicsExtractor graphics, int x, int y) {
      int color = QualityOfLife.CROSSHAIR_COLOR.get().argb();
      int reach = QualityOfLife.CROSSHAIR_SIZE.get() / 2;
      switch (QualityOfLife.CROSSHAIR.get()) {
         case DOT -> dot(graphics, x, y, Math.max(0, reach / 4), color);
         case CROSS -> cross(graphics, x, y, 0, reach, color);
         case OPEN_CROSS -> cross(graphics, x, y, Math.max(2, reach / 3 + 1), reach + 1, color);
         case CIRCLE -> {
            circle(graphics, x, y, reach, color);
            graphics.fill(x, y, x + 1, y + 1, color);
         }
         case CORNERS -> corners(graphics, x, y, reach, color);
         case ORIGINAL -> {
         }
      }
   }

   private static void dot(GuiGraphicsExtractor graphics, int x, int y, int reach, int color) {
      graphics.fill(x - reach - 1, y - reach - 1, x + reach + 2, y + reach + 2, SHADOW);
      graphics.fill(x - reach, y - reach, x + reach + 1, y + reach + 1, color);
   }

   private static void cross(GuiGraphicsExtractor graphics, int x, int y, int gap, int reach, int color) {
      if (gap == 0) {
         graphics.fill(x - reach, y, x + reach + 1, y + 1, color);
         graphics.fill(x, y - reach, x + 1, y, color);
         graphics.fill(x, y + 1, x + 1, y + reach + 1, color);
         return;
      }
      graphics.fill(x - reach, y, x - gap + 1, y + 1, color);
      graphics.fill(x + gap, y, x + reach + 1, y + 1, color);
      graphics.fill(x, y - reach, x + 1, y - gap + 1, color);
      graphics.fill(x, y + gap, x + 1, y + reach + 1, color);
   }

   private static void circle(GuiGraphicsExtractor graphics, int x, int y, int radius, int color) {
      int outer = radius * radius + radius, inner = radius * radius - radius;
      for (int dy = -radius; dy <= radius; dy++) {
         for (int dx = -radius; dx <= radius; dx++) {
            int distance = dx * dx + dy * dy;
            if (distance <= outer && distance > inner) {
               graphics.fill(x + dx, y + dy, x + dx + 1, y + dy + 1, color);
            }
         }
      }
   }

   private static void corners(GuiGraphicsExtractor graphics, int x, int y, int reach, int color) {
      int length = Math.max(1, reach / 2);
      for (int side = -1; side <= 1; side += 2) {
         for (int end = -1; end <= 1; end += 2) {
            int cx = x + side * reach, cy = y + end * reach;
            graphics.fill(Math.min(cx, cx - side * length), cy, Math.max(cx, cx - side * length) + 1, cy + 1, color);
            graphics.fill(cx, Math.min(cy, cy - end * length), cx + 1, Math.max(cy, cy - end * length) + 1, color);
         }
      }
      graphics.fill(x, y, x + 1, y + 1, color);
   }
}
