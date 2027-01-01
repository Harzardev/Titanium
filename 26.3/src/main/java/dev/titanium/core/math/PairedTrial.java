package dev.titanium.core.math;

import java.util.Arrays;

public final class PairedTrial {
   public static final int BLOCK = 6;
   private static final int SETTLE = 2;
   private final float[][] samples;
   private final int[] counts = new int[2];
   private final int frames;

   public PairedTrial(int rounds) {
      this.frames = rounds * 4 * BLOCK;
      this.samples = new float[2][rounds * 2 * (BLOCK - SETTLE)];
   }

   public int frames() {
      return this.frames;
   }

   public static boolean enabledAt(int frame) {
      int block = frame / BLOCK & 3;
      return block == 0 || block == 3;
   }

   public static boolean measuredAt(int frame) {
      return frame % BLOCK >= SETTLE;
   }

   public void clear() {
      this.counts[0] = 0;
      this.counts[1] = 0;
   }

   public void add(boolean enabled, double milliseconds) {
      int side = enabled ? 1 : 0;
      if (milliseconds > 0.0 && this.counts[side] < this.samples[side].length) {
         this.samples[side][this.counts[side]++] = (float) milliseconds;
      }
   }

   public boolean complete() {
      return this.counts[0] * 2 >= this.samples[0].length && this.counts[1] * 2 >= this.samples[1].length;
   }

   public double median(boolean enabled) {
      int side = enabled ? 1 : 0;
      int count = this.counts[side];
      if (count == 0) {
         return 0.0;
      }
      float[] sorted = Arrays.copyOf(this.samples[side], count);
      Arrays.sort(sorted);
      return (count & 1) == 1 ? sorted[count / 2] : (sorted[count / 2 - 1] + sorted[count / 2]) * 0.5;
   }

   public double saving() {
      double without = this.median(false);
      return without == 0.0 ? 0.0 : (without - this.median(true)) / without;
   }
}
