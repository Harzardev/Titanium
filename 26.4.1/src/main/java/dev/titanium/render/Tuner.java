package dev.titanium.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import dev.titanium.core.TitaniumCore;
import dev.titanium.core.config.Switches;
import dev.titanium.core.math.PairedTrial;
import dev.titanium.vulkan.DirectDraws;
import java.util.Arrays;
import java.util.Locale;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;

public final class Tuner {
   private static final int RING = 8;
   private static final int ROUNDS = 6;
   private static final long FIRST_DELAY = 8_000_000_000L;
   private static final long SHORT_DELAY = 1_500_000_000L;
   private static final long LONG_DELAY = 30_000_000_000L;
   private static final int CANDIDATE_FACES = 3_000;
   private static final int LOWEST_BREAK_EVEN = 2_000;
   private static final int HIGHEST_BREAK_EVEN = 500_000;
   private static final double NOISE = 0.005;
   private static final double LOSS = -0.01;
   private static final Trick[] TRICKS = Trick.values();
   private static GpuQueryPool pool;
   private static double period;
   private static final int[] RECORDED = new int[RING];
   private static final PairedTrial TRIAL = new PairedTrial(ROUNDS);
   private static int slot;
   private static boolean open;
   private static Trick running;
   private static int frame;
   private static long due;
   private static int next;
   private static long candidateSum;
   private static int candidateFrames;
   private static int breakEven = 10_000;

   private Tuner() {
   }

   private enum Trick {
      HIDDEN_TERRAIN("skipping hidden terrain"),
      SMALL_PIECES("skipping small hidden pieces"),
      DIRECT_DRAWS("direct draws"),
      FACE_SKIPPING("face skipping");

      private final String label;
      private boolean allowed = true;
      private boolean on = true;
      private int losses;
      private int trials;
      private int measuredAt;
      private String result;

      Trick(String label) {
         this.label = label;
      }

      private boolean ready() {
         return switch (this) {
            case HIDDEN_TERRAIN -> Switches.hidden && isWorthMeasuring(TerrainDrawList.get().hiddenCandidates());
            case SMALL_PIECES -> Switches.hidden && Switches.pieces && this.unsettled() && TerrainDrawList.get().hiddenPieceFaces() >= CANDIDATE_FACES;
            case DIRECT_DRAWS -> Switches.direct && DirectDraws.preferred() && this.unsettled();
            case FACE_SKIPPING -> Switches.facing && this.unsettled();
         };
      }

      private boolean unsettled() {
         return this.trials == 0 || this.allowed && this.losses == 1;
      }

      private boolean isWorthMeasuring(int faces) {
         return faces >= CANDIDATE_FACES && (this.trials < 2 || faces > this.measuredAt * 2 || faces * 2 < this.measuredAt);
      }
   }

   public static boolean hiddenTerrain() {
      return Trick.HIDDEN_TERRAIN.on;
   }

   public static boolean forcesHiddenTerrain() {
      return running == Trick.HIDDEN_TERRAIN && Trick.HIDDEN_TERRAIN.on;
   }

   public static boolean smallPieces() {
      return Trick.SMALL_PIECES.on;
   }

   public static boolean directDraws() {
      return Trick.DIRECT_DRAWS.on;
   }

   public static boolean faceSkipping() {
      return Trick.FACE_SKIPPING.on;
   }

   public static int breakEven() {
      return breakEven;
   }

   public static void beginFrame(boolean busy) {
      open = false;
      if (TitaniumCore.SODIUM || !Switches.tuning || !Switches.fastList || busy || !isPlaying()) {
         stop();
         return;
      }
      long now = System.nanoTime();
      if (running == null) {
         if (due == 0L) {
            due = now + FIRST_DELAY;
         }
         if (now < due || !choose()) {
            return;
         }
         start();
      }
      if (frame >= TRIAL.frames() + RING) {
         finish(now);
         return;
      }
      slot = (slot + 1) % RING;
      collect(slot);
      boolean trial = frame < TRIAL.frames();
      boolean on = !trial || PairedTrial.enabledAt(frame);
      running.on = on;
      if (trial && PairedTrial.measuredAt(frame)) {
         RECORDED[slot] = on ? 2 : 1;
         RenderSystem.getDevice().createCommandEncoder().writeTimestamp(pool, slot * 2);
         open = true;
      }
      frame++;
   }

   public static void endFrame() {
      if (open) {
         RenderSystem.getDevice().createCommandEncoder().writeTimestamp(pool, slot * 2 + 1);
         open = false;
      }
      if (running == Trick.HIDDEN_TERRAIN && running.on) {
         candidateSum += TerrainDrawList.get().hiddenCandidates();
         candidateFrames++;
      }
   }

   private static boolean isPlaying() {
      Minecraft minecraft = Minecraft.getInstance();
      return minecraft.level != null && minecraft.player != null && minecraft.gui.screen() == null && !minecraft.isPaused();
   }

   private static boolean choose() {
      for (int i = 0; i < TRICKS.length; i++) {
         Trick trick = TRICKS[(next + i) % TRICKS.length];
         if (trick.ready()) {
            running = trick;
            next = (trick.ordinal() + 1) % TRICKS.length;
            return true;
         }
      }
      return false;
   }

   private static void start() {
      if (pool == null) {
         pool = RenderSystem.getDevice().createTimestampQueryPool(RING * 2);
         period = RenderSystem.getDevice().getDeviceInfo().timestampPeriod() / 1.0E6;
      }
      Arrays.fill(RECORDED, 0);
      TRIAL.clear();
      frame = 0;
      candidateSum = 0L;
      candidateFrames = 0;
   }

   private static void stop() {
      if (running != null) {
         running.on = running.allowed;
         running = null;
         due = System.nanoTime() + SHORT_DELAY;
      }
   }

   public static void close() {
      stop();
      open = false;
      if (pool != null) {
         pool.close();
         pool = null;
      }
   }

   private static void collect(int index) {
      int recorded = RECORDED[index];
      if (recorded == 0) {
         return;
      }
      RECORDED[index] = 0;
      OptionalLong[] values = pool.getValues(index * 2, 2);
      if (values[0].isPresent() && values[1].isPresent()) {
         TRIAL.add(recorded == 2, (values[1].getAsLong() - values[0].getAsLong()) * period);
      }
   }

   private static void finish(long now) {
      Trick trick = running;
      running = null;
      due = now + (trick.trials == 0 ? SHORT_DELAY : LONG_DELAY);
      trick.trials++;
      if (!TRIAL.complete()) {
         trick.on = trick.allowed;
         return;
      }
      double saving = TRIAL.saving();
      if (trick == Trick.HIDDEN_TERRAIN) {
         int faces = candidateFrames == 0 ? 0 : (int) (candidateSum / candidateFrames);
         trick.measuredAt = faces;
         if (saving > NOISE) {
            breakEven = Math.max(LOWEST_BREAK_EVEN, Math.min(breakEven, faces * 3 / 4));
         } else if (saving < -NOISE) {
            breakEven = Math.min(HIGHEST_BREAK_EVEN, Math.max(breakEven, faces * 4 / 3));
         }
      } else if (saving < LOSS) {
         trick.allowed = ++trick.losses < 2;
      } else {
         trick.losses = 0;
      }
      trick.on = trick.allowed;
      trick.result = String.format(
         Locale.ROOT, "%s: %.2f ms with, %.2f ms without (%+.1f%% GPU time)%s", trick.label, TRIAL.median(true), TRIAL.median(false), -saving * 100.0,
         trick.allowed ? "" : ", turned off"
      );
      TitaniumCore.LOGGER.info("Measured {}", trick.result);
   }

   public static String describe() {
      if (!Switches.tuning) {
         return "Self-tuning off in the config";
      }
      StringBuilder text = new StringBuilder();
      for (Trick trick : TRICKS) {
         if (trick.result != null) {
            text.append(text.isEmpty() ? "Measured on this GPU: " : "; ").append(trick.result);
         }
      }
      return text.isEmpty() ? "Self-tuning has not measured anything yet; play for about 20 seconds" : text.toString();
   }
}
