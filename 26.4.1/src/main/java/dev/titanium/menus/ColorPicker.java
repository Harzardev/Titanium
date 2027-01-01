package dev.titanium.menus;

import dev.titanium.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class ColorPicker {
   static final int HEIGHT = 56;
   static final int WIDTH = 140;
   private static final int STRIP = 11;
   private static final int GAP = 4;
   private static final int SQUARE = WIDTH - (STRIP + GAP) * 2;
   private static final int STEP = 2;
   private int color;
   private float hue;
   private float strength;
   private float light;
   private float alpha = 1.0F;

   void show(int color) {
      if (color != this.color) {
         float[] parts = Colors.parts(color);
         if (parts[1] > 0.0F && parts[2] > 0.0F) {
            this.hue = parts[0];
         }
         if (parts[2] > 0.0F) {
            this.strength = parts[1];
         }
         this.light = parts[2];
         this.alpha = (color >>> 24) / 255.0F;
         this.color = color;
      }
   }

   private int pack() {
      int rgb = Colors.of(this.hue, this.strength, this.light) & 0xFFFFFF;
      this.color = Math.max(8, Math.round(this.alpha * 255.0F)) << 24 | rgb;
      return this.color;
   }

   int pickSquare(double x, double y) {
      this.strength = (float) Math.clamp(x / (SQUARE - 1), 0.0, 1.0);
      this.light = 1.0F - (float) Math.clamp(y / (HEIGHT - 1), 0.0, 1.0);
      return this.pack();
   }

   int pickHue(double y) {
      this.hue = (float) Math.clamp(y / (HEIGHT - 1), 0.0, 0.999);
      if (this.strength < 0.05F) {
         this.strength = 0.7F;
      }
      if (this.light < 0.05F) {
         this.light = 0.7F;
      }
      return this.pack();
   }

   int pickAlpha(double y) {
      this.alpha = 1.0F - (float) Math.clamp(y / (HEIGHT - 1), 0.0, 1.0);
      return this.pack();
   }

   static int squareRight(int left) {
      return left + SQUARE;
   }

   static int hueLeft(int left) {
      return left + SQUARE + GAP;
   }

   static int alphaLeft(int left) {
      return left + SQUARE + GAP * 2 + STRIP;
   }

   static int strip() {
      return STRIP;
   }

   void extract(GuiGraphicsExtractor graphics, int left, int top, boolean clear) {
      int bottom = top + HEIGHT;
      for (int x = 0; x < SQUARE; x += STEP) {
         graphics.fillGradient(left + x, top, left + x + STEP, bottom, Colors.of(this.hue, x / (float) (SQUARE - 1), 1.0F), 0xFF000000);
      }
      int hues = hueLeft(left);
      for (int i = 0; i < 6; i++) {
         graphics.fillGradient(hues, top + HEIGHT * i / 6, hues + STRIP, top + HEIGHT * (i + 1) / 6, Colors.of(i / 6.0F, 1.0F, 1.0F), Colors.of((i + 1) / 6.0F, 1.0F, 1.0F));
      }
      int markX = left + Math.round(this.strength * (SQUARE - 1)), markY = top + Math.round((1.0F - this.light) * (HEIGHT - 1));
      graphics.outline(markX - 2, markY - 2, 5, 5, 0xFF000000);
      graphics.outline(markX - 1, markY - 1, 3, 3, 0xFFFFFFFF);
      mark(graphics, hues, top + Math.round(this.hue * (HEIGHT - 1)));
      if (clear) {
         int alphas = alphaLeft(left);
         checks(graphics, alphas, top, alphas + STRIP, bottom);
         int rgb = Colors.of(this.hue, this.strength, this.light);
         graphics.fillGradient(alphas, top, alphas + STRIP, bottom, rgb, rgb & 0xFFFFFF);
         mark(graphics, alphas, top + Math.round((1.0F - this.alpha) * (HEIGHT - 1)));
      }
   }

   private static void mark(GuiGraphicsExtractor graphics, int left, int y) {
      graphics.fill(left - 1, y - 1, left + STRIP + 1, y + 2, 0xFF000000);
      graphics.fill(left, y, left + STRIP, y + 1, Theme.KNOB);
   }

   static void checks(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
      graphics.fill(left, top, right, bottom, 0xFF9A9FA8);
      for (int y = top; y < bottom; y += 4) {
         for (int x = left + (y - top) % 8; x < right; x += 8) {
            graphics.fill(x, y, Math.min(right, x + 4), Math.min(bottom, y + 4), 0xFF666B74);
         }
      }
   }
}
