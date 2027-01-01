package dev.titanium.ui;

import java.util.Arrays;

public final class FrameHistory {
   private static final int CAPACITY = 512;
   private static final long WINDOW = 1_000_000_000L;
   private static final float[] MILLIS = new float[CAPACITY];
   private static int next;
   private static int size;
   private static long last;

   private FrameHistory() {
   }

   public static void record() {
      long now = System.nanoTime();
      if (last != 0L) {
         MILLIS[next] = Math.min((now - last) / 1.0E6F, 1000.0F);
         next = (next + 1) % CAPACITY;
         size = Math.min(size + 1, CAPACITY);
      }
      last = now;
   }

   public static int size() {
      return size;
   }

   public static float millis(int age) {
      return MILLIS[Math.floorMod(next - 1 - age, CAPACITY)];
   }

   public static double framesPerSecond() {
      double total = 0.0;
      int count = 0;
      while (count < size && total * 1.0E6 < WINDOW) {
         total += millis(count++);
      }
      return total == 0.0 ? 0.0 : count * 1000.0 / total;
   }

   public static double lowestPercent() {
      if (size == 0) {
         return 0.0;
      }
      float[] sorted = Arrays.copyOf(MILLIS, size);
      Arrays.sort(sorted);
      int count = Math.max(1, size / 100);
      double total = 0.0;
      for (int i = 0; i < count; i++) {
         total += sorted[size - 1 - i];
      }
      return count * 1000.0 / total;
   }
}
