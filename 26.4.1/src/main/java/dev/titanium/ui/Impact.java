package dev.titanium.ui;

import java.util.Locale;

enum Impact {
   NONE(0, Theme.FAINT),
   LOW(1, Theme.GOOD),
   MEDIUM(2, Theme.FAIR),
   HIGH(3, Theme.HEAVY);

   final int bars;
   final int color;

   Impact(int bars, int color) {
      this.bars = bars;
      this.color = color;
   }

   String gainKey() {
      return "titanium.gain." + this.name().toLowerCase(Locale.ROOT);
   }

   String key() {
      return "titanium.impact." + this.name().toLowerCase(Locale.ROOT);
   }
}
