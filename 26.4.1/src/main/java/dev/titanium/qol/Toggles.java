package dev.titanium.qol;

import java.util.List;

public final class Toggles {
   public static final Toggle FPS = new Toggle("display.fps", true);
   public static final Toggle ARMOR = new Toggle("display.armor", true);
   public static final Toggle KEYS = new Toggle("display.keys", false);
   public static final Toggle CLICKS = new Toggle("display.clicks", false);
   public static final Toggle EFFECTS = new Toggle("display.effects", false);
   public static final Toggle PING = new Toggle("display.ping", false);
   public static final Toggle POSITION = new Toggle("display.position", false);
   public static final Toggle CLOCK = new Toggle("display.clock", false);
   public static final Toggle HELD = new Toggle("display.held", false);
   public static final Toggle OBS = new Toggle("display.obs", true);
   public static final Toggle YOUTUBE = new Toggle("display.youtube", true);

   static {
      for (Toggle toggle : List.of(FPS, ARMOR, KEYS, CLICKS, EFFECTS, PING, POSITION, CLOCK, HELD, OBS, YOUTUBE)) {
         toggle.plain(false);
      }
   }

   private Toggles() {
   }
}
