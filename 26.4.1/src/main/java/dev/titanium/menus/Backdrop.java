package dev.titanium.menus;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Backdrop {
   public Kind kind = Kind.COLOR;
   public int color = 0xFF1B2433;
   public int second = 0xFF0B0F16;
   public String picture = "";
   public int strength = 100;
   public int over = 60;
   public int shade;
   public boolean blur;

   public enum Kind {
      ORIGINAL,
      COLOR,
      FADE,
      PICTURE
   }

   static Backdrop fade(int top, int bottom) {
      Backdrop back = new Backdrop();
      back.kind = Kind.FADE;
      back.color = top;
      back.second = bottom;
      return back;
   }

   boolean isShown() {
      return this.kind != null && this.kind != Kind.ORIGINAL && (this.kind != Kind.PICTURE || Pictures.isReady(this.picture));
   }

   boolean covers(boolean inWorld) {
      return (inWorld ? this.over : this.strength) >= 100;
   }

   void draw(GuiGraphicsExtractor graphics, int width, int height, boolean inWorld) {
      float alpha = Math.clamp(inWorld ? this.over : this.strength, 0, 100) / 100.0F;
      switch (this.kind) {
         case COLOR -> graphics.fill(0, 0, width, height, Colors.fade(Colors.solid(this.color), alpha));
         case FADE -> graphics.fillGradient(0, 0, width, height, Colors.fade(Colors.solid(this.color), alpha), Colors.fade(Colors.solid(this.second), alpha));
         case PICTURE -> {
            Pictures.draw(graphics, this.picture, width, height, alpha);
            if (this.shade > 0) {
               graphics.fill(0, 0, width, height, Colors.fade(0xFF000000, alpha * Math.clamp(this.shade, 0, 100) / 100.0F));
            }
         }
         default -> {
         }
      }
   }
}
