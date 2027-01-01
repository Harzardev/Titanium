package dev.titanium.apps.web;

import dev.titanium.bench.Benchmark;
import dev.titanium.qol.Toggles;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Videos {
   static final int WIDTH = 160;
   static final int HEIGHT = 90;
   private static final int PLAYING = 2;
   private static final int SMALL_RATE = 30;
   private static final double SMALL_ZOOM = 0.75;
   private static final int ASK_EVERY = 40;
   private static final int TRY_EVERY = 30;
   private static final long PATIENCE = 6000L;
   private static final long PAUSE_SHOWN = 8000L;
   private static Mode mode = Mode.WINDOW;
   private static int state;
   private static boolean filled;
   private static boolean watching;
   private static boolean refused;
   private static long since;
   private static long quietSince;
   private static int ticks;

   private enum Mode {
      WINDOW,
      ASKING,
      SMALL,
      HIDDEN
   }

   private Videos() {
   }

   static boolean isPlaying() {
      return state == PLAYING;
   }

   static boolean isPaused() {
      return mode == Mode.SMALL && state != PLAYING;
   }

   static boolean isSmall() {
      return mode == Mode.SMALL && filled && Page.YOUTUBE.isRunning();
   }

   static void forget() {
      mode = Mode.WINDOW;
      state = 0;
      filled = false;
      watching = false;
      refused = false;
      quietSince = 0L;
   }

   static void visited(String address) {
      int path = address.indexOf('/', address.indexOf("://") + 3);
      watching = path >= 0 && address.startsWith("/watch", path);
      refused = false;
   }

   static void opened() {
      if (mode != Mode.WINDOW && Web.isOpen(Page.YOUTUBE)) {
         Web.engine().fill(Page.YOUTUBE, false);
      }
      mode = Mode.WINDOW;
      refused = false;
      quietSince = 0L;
   }

   static void left() {
      if (!Web.isOpen(Page.YOUTUBE)) {
         return;
      }
      change(Mode.ASKING);
      quietSince = System.currentTimeMillis();
      Page.YOUTUBE.hiddenSince = quietSince;
      Web.engine().ask(Page.YOUTUBE);
   }

   private static void change(Mode next) {
      mode = next;
      since = System.currentTimeMillis();
   }

   static void answered(int now) {
      state = now;
      if (now == PLAYING) {
         quietSince = 0L;
         if ((mode == Mode.ASKING || mode == Mode.HIDDEN) && canShrink()) {
            shrink();
            return;
         }
      } else {
         quietSince = quietSince == 0L ? System.currentTimeMillis() : quietSince;
      }
      if (mode == Mode.ASKING) {
         hide();
      }
   }

   static void filled(boolean whole) {
      filled = whole;
      if (!whole && mode == Mode.SMALL) {
         refused = true;
         hide();
      }
   }

   private static boolean canShrink() {
      return Toggles.YOUTUBE.on() && watching && !refused && Minecraft.getInstance().level != null;
   }

   private static void shrink() {
      change(Mode.SMALL);
      ticks = 0;
      size();
      Web.engine().show(Page.YOUTUBE, Engine.WATCHED);
      Web.engine().rate(Page.YOUTUBE, SMALL_RATE);
      Web.engine().fill(Page.YOUTUBE, true);
   }

   private static void size() {
      double pixels = Minecraft.getInstance().getWindow().getGuiScale() * SmallPlayer.scale() / SMALL_ZOOM;
      Web.engine().resize(Page.YOUTUBE, (int) Math.round(WIDTH * pixels), (int) Math.round(HEIGHT * pixels), SMALL_ZOOM);
   }

   private static void hide() {
      change(Mode.HIDDEN);
      Web.hide(Page.YOUTUBE);
   }

   static void tick() {
      if (mode == Mode.WINDOW || !Web.isOpen(Page.YOUTUBE)) {
         return;
      }
      long now = System.currentTimeMillis();
      if (++ticks % ASK_EVERY == 0) {
         Web.engine().ask(Page.YOUTUBE);
      }
      if (mode == Mode.ASKING && now - since > PATIENCE) {
         hide();
      } else if (mode == Mode.SMALL) {
         boolean late = !filled && now - since > PATIENCE, quiet = quietSince != 0L && now - quietSince > PAUSE_SHOWN;
         refused |= late;
         if (quiet || !canShrink()) {
            hide();
         } else {
            size();
            if (!filled && ticks % TRY_EVERY == 0) {
               Web.engine().fill(Page.YOUTUBE, true);
            }
         }
      }
      if (quietSince != 0L && now - quietSince > Web.SLEEP_AFTER) {
         Web.sleep(Page.YOUTUBE);
      }
   }

   public static void playOrPause(Minecraft minecraft) {
      if (Benchmark.isActive()) {
         return;
      }
      if (Web.isOpen(Page.YOUTUBE)) {
         Web.engine().playOrPause(Page.YOUTUBE);
         Web.engine().ask(Page.YOUTUBE);
      } else if (minecraft.player != null && Page.YOUTUBE.isOn()) {
         minecraft.player.sendOverlayMessage(Component.translatable("titanium.youtube.closed"));
      }
   }
}
