package dev.titanium.qol;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

public final class Zoom {
   private static final List<String> OTHERS = List.of("zoomify", "ok_zoomer", "logical_zoom", "wi_zoom");
   private static final double STEP = 1.25;
   private static final double STRONGEST = 50.0;
   private static final double SCROLL_SECONDS = 0.15;
   private static final double CINEMA_OUT_SECONDS = 1.0;
   private static KeyMapping key;
   private static KeyMapping cinemaKey;
   private static boolean pressed;
   private static int steps;
   private static double from = 1.0;
   private static double to = 1.0;
   private static double current = 1.0;
   private static double seconds;
   private static long started;
   private static State state = State.NONE;

   private enum State {
      NONE,
      ZOOM,
      CINEMA
   }

   private Zoom() {
   }

   public static boolean isBlocked() {
      return OTHERS.stream().anyMatch(FabricLoader.getInstance()::isModLoaded);
   }

   public static void register(KeyMapping.Category category) {
      if (!isBlocked()) {
         key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.zoom", InputConstants.KEY_C, category));
         cinemaKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.titanium.cinema", InputConstants.UNKNOWN.getValue(), category));
      }
   }

   private static State wanted() {
      if (key == null || !QualityOfLife.ZOOM.on() || Minecraft.getInstance().player == null) {
         pressed = false;
         return State.NONE;
      }
      boolean held = QualityOfLife.ZOOM_KEY.is(QualityOfLife.KeyStyle.HOLD);
      while (key.consumeClick()) {
         pressed = !held && !pressed;
      }
      if (cinemaKey.isDown()) {
         return State.CINEMA;
      }
      return (held ? key.isDown() : pressed) ? State.ZOOM : State.NONE;
   }

   private static double target(State wanted) {
      return switch (wanted) {
         case NONE -> 1.0;
         case ZOOM -> Math.clamp(QualityOfLife.ZOOM_AMOUNT.tenths() * Math.pow(STEP, steps), 1.0, STRONGEST);
         case CINEMA -> QualityOfLife.CINEMA_AMOUNT.tenths();
      };
   }

   public static void update() {
      State wanted = wanted();
      if (wanted == State.NONE && !QualityOfLife.ZOOM_REMEMBER.on()) {
         steps = 0;
      }
      long now = System.nanoTime();
      double target = target(wanted);
      if (target != to) {
         boolean scrolled = wanted == State.ZOOM && state == State.ZOOM;
         seconds = scrolled ? SCROLL_SECONDS : switch (wanted) {
            case NONE -> state == State.CINEMA ? CINEMA_OUT_SECONDS : QualityOfLife.ZOOM_OUT.tenths();
            case ZOOM -> QualityOfLife.ZOOM_IN.tenths();
            case CINEMA -> QualityOfLife.CINEMA_IN.tenths();
         };
         from = current;
         to = target;
         started = now;
      }
      state = wanted;
      double progress = seconds <= 0.0 ? 1.0 : Math.min(1.0, (now - started) / 1.0E9 / seconds);
      current = progress >= 1.0 ? to : from * Math.pow(to / from, eased(progress));
   }

   private static double eased(double progress) {
      return switch (QualityOfLife.ZOOM_MOTION.get()) {
         case QUICK_START -> (1.0 - Math.pow(2.0, -10.0 * progress)) / (1.0 - Math.pow(2.0, -10.0));
         case GENTLE -> progress * progress * (3.0 - 2.0 * progress);
         case EVEN -> progress;
      };
   }

   public static boolean scroll(double amount) {
      if (state != State.ZOOM || !QualityOfLife.ZOOM_SCROLL.on() || amount == 0.0) {
         return false;
      }
      int wanted = steps + (amount > 0.0 ? 1 : -1);
      double result = QualityOfLife.ZOOM_AMOUNT.tenths() * Math.pow(STEP, wanted);
      if (result < STRONGEST * STEP && result > 1.0 / STEP) {
         steps = wanted;
      }
      return true;
   }

   public static float fov(float fov) {
      return current == 1.0 ? fov : (float) (fov / current);
   }

   public static float handFov(float fov) {
      return QualityOfLife.ZOOM_HAND.on() ? fov(fov) : fov;
   }

   public static double turning(double speed) {
      return current == 1.0 ? speed : speed * Math.pow(current, -QualityOfLife.ZOOM_SENSITIVITY.fraction());
   }

   public static float bobbing(float amount) {
      return current == 1.0 || !QualityOfLife.ZOOM_BOBBING.on() ? amount : (float) (amount / current);
   }

   public static boolean isSmooth() {
      return state == State.CINEMA || state == State.ZOOM && QualityOfLife.ZOOM_SMOOTH.on();
   }

   public static boolean hidesHud() {
      return state == State.CINEMA && QualityOfLife.CINEMA_HIDE.on();
   }

   public static boolean showsSpyglass() {
      return state == State.ZOOM && QualityOfLife.ZOOM_SPYGLASS.on() && Minecraft.getInstance().options.getCameraType().isFirstPerson()
         && !Minecraft.getInstance().player.isScoping();
   }
}
