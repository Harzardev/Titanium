package dev.titanium.qol;

import java.util.Locale;

public record Place(float x, float y, float scale) {
   public static final class Holder extends Setting<Place> {
      public Holder(String key, Place fallback) {
         super(key, fallback);
      }

      @Override
      protected Place read(String text) {
         String[] parts = text.trim().split("\\s+");
         try {
            float x = Float.parseFloat(parts[0]), y = Float.parseFloat(parts[1]), scale = Float.parseFloat(parts[2]);
            return Float.isFinite(x) && Float.isFinite(y) && scale >= 0.25F && scale <= 4.0F ? new Place(x, y, scale) : null;
         } catch (RuntimeException e) {
            return null;
         }
      }

      @Override
      protected String write(Place place) {
         return String.format(Locale.ROOT, "%.5f %.5f %.2f", place.x, place.y, place.scale);
      }
   }
}
