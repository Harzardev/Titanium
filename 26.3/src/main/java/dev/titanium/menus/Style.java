package dev.titanium.menus;

import java.util.LinkedHashMap;
import java.util.Map;

public final class Style {
   public int buttons;
   public int text;
   public int window;
   public Backdrop back;
   public Map<String, Spot> spots = new LinkedHashMap<>();

   boolean isPlain() {
      return this.buttons == 0 && this.text == 0 && this.window == 0 && this.back == null && this.spots.isEmpty();
   }

   void tidy() {
      if (this.spots == null) {
         this.spots = new LinkedHashMap<>();
      }
      this.spots.values().removeIf(spot -> spot == null || spot.isPlain());
   }

   public static final class Spot {
      public int x;
      public int y;
      public int width;
      public int height;
      public int color;
      public int text;
      public boolean hidden;

      boolean isPlain() {
         return this.x == 0 && this.y == 0 && this.width == 0 && this.height == 0 && this.color == 0 && this.text == 0 && !this.hidden;
      }
   }

   static final class Look {
      Style all = new Style();
      Map<String, Style> menus = new LinkedHashMap<>();

      void tidy() {
         if (this.all == null) {
            this.all = new Style();
         }
         if (this.menus == null) {
            this.menus = new LinkedHashMap<>();
         }
         this.all.tidy();
         this.menus.values().removeIf(style -> style == null);
         this.menus.values().forEach(Style::tidy);
         this.menus.values().removeIf(Style::isPlain);
      }
   }
}
