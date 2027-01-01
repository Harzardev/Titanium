package dev.titanium.far;

public final class FarThread extends Thread {
   private static final int BELOW_GROUND = 1 << 3 | 1 << 5 | 1 << 6 | 1 << 7 | 1 << 8;
   public int step;

   FarThread(Runnable work, int number) {
      super(work, "Titanium far terrain " + number);
      this.setDaemon(true);
      this.setPriority(MIN_PRIORITY);
   }

   public boolean isBelowGround() {
      return (BELOW_GROUND >> this.step & 1) != 0;
   }

   public static boolean isCurrent() {
      return Thread.currentThread() instanceof FarThread;
   }
}
