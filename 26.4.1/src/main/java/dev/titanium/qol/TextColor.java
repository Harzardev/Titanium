package dev.titanium.qol;

import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

public enum TextColor {
   WHITE(0xFFFFFFFF),
   BLUE(0xFF5CB8FF),
   PURPLE(0xFFB58CFF),
   PINK(0xFFFF8AD1),
   RED(0xFFFF6B5E),
   ORANGE(0xFFFFB05C),
   YELLOW(0xFFFFE66B),
   GREEN(0xFF7BE88E),
   BLACK(0xFF101010),
   RAINBOW(0);

   private static final float CYCLE_MILLIS = 4000.0F;
   private final int color;

   TextColor(int color) {
      this.color = color;
   }

   public int argb() {
      return this != RAINBOW ? this.color : ARGB.opaque(Mth.hsvToRgb(Util.getMillis() % (long) CYCLE_MILLIS / CYCLE_MILLIS, 0.55F, 1.0F));
   }
}
