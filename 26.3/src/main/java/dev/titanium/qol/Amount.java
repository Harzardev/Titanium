package dev.titanium.qol;

import java.util.Locale;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class Amount extends Setting<Integer> {
   public final int lowest;
   public final int highest;
   private final Unit unit;

   public enum Unit {
      PERCENT,
      PIXELS,
      BLOCKS,
      CHUNKS,
      MINUTES,
      PIECES,
      TENTHS_OF_SECONDS,
      TENTHS_OF_TIMES
   }

   Amount(String key, int fallback, int lowest, int highest, Unit unit) {
      super(key, fallback);
      this.lowest = lowest;
      this.highest = highest;
      this.unit = unit;
   }

   public float fraction() {
      return this.get() / 100.0F;
   }

   public double tenths() {
      return this.get() / 10.0;
   }

   public String describe(int value) {
      return switch (this.unit) {
         case PERCENT -> value + "%";
         case PIXELS -> value + "px";
         case CHUNKS -> (value == 0 ? CommonComponents.OPTION_OFF : Component.translatable("options.chunks", value)).getString();
         case PIECES -> Integer.toString(value);
         case MINUTES -> value == 0 ? CommonComponents.OPTION_OFF.getString() : value + " min";
         case BLOCKS -> Component.translatable("titanium.blocks", value).getString();
         case TENTHS_OF_SECONDS -> String.format(Locale.ROOT, "%.1f s", value / 10.0);
         case TENTHS_OF_TIMES -> String.format(Locale.ROOT, "%.1fx", value / 10.0);
      };
   }

   @Override
   protected Integer read(String text) {
      try {
         return Math.clamp(Integer.parseInt(text.trim()), this.lowest, this.highest);
      } catch (NumberFormatException e) {
         return null;
      }
   }
}
