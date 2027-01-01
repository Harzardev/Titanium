package dev.titanium.menus;

final class Colors {
   static final int DARK_TEXT = 0xFF1A1D23;
   static final int LIGHT_TEXT = 0xFFF3F6FA;

   private Colors() {
   }

   static int mix(int from, int to, float part) {
      int result = 0;
      for (int shift = 0; shift < 32; shift += 8) {
         int a = from >>> shift & 255, b = to >>> shift & 255;
         result |= Math.clamp(Math.round(a + (b - a) * part), 0, 255) << shift;
      }
      return result;
   }

   static int fade(int color, float alpha) {
      return Math.clamp(Math.round((color >>> 24) * alpha), 0, 255) << 24 | color & 0xFFFFFF;
   }

   static int solid(int color) {
      return 0xFF000000 | color;
   }

   static int lighter(int color, float part) {
      return color & 0xFF000000 | mix(color, 0xFFFFFFFF, part) & 0xFFFFFF;
   }

   static int darker(int color, float part) {
      return color & 0xFF000000 | mix(color, 0xFF000000, part) & 0xFFFFFF;
   }

   static float brightness(int color) {
      return ((color >> 16 & 255) * 0.299F + (color >> 8 & 255) * 0.587F + (color & 255) * 0.114F) / 255.0F;
   }

   static int of(float hue, float strength, float light) {
      float place = (hue - (float) Math.floor(hue)) * 6.0F;
      int side = (int) place % 6;
      float rest = place - (int) place;
      float low = light * (1.0F - strength), down = light * (1.0F - rest * strength), up = light * (1.0F - (1.0F - rest) * strength);
      float red = side == 0 || side == 5 ? light : side == 1 ? down : side == 4 ? up : low;
      float green = side == 1 || side == 2 ? light : side == 3 ? down : side == 0 ? up : low;
      float blue = side == 3 || side == 4 ? light : side == 5 ? down : side == 2 ? up : low;
      return 0xFF000000 | Math.round(red * 255.0F) << 16 | Math.round(green * 255.0F) << 8 | Math.round(blue * 255.0F);
   }

   static float[] parts(int color) {
      float red = (color >> 16 & 255) / 255.0F, green = (color >> 8 & 255) / 255.0F, blue = (color & 255) / 255.0F;
      float most = Math.max(red, Math.max(green, blue)), spread = most - Math.min(red, Math.min(green, blue));
      float hue = 0.0F;
      if (spread > 0.0F) {
         if (most == red) {
            hue = (green - blue) / spread;
         } else if (most == green) {
            hue = 2.0F + (blue - red) / spread;
         } else {
            hue = 4.0F + (red - green) / spread;
         }
         hue = (hue / 6.0F + 1.0F) % 1.0F;
      }
      return new float[] {hue, most == 0.0F ? 0.0F : spread / most, most};
   }
}
