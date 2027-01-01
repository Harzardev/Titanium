package dev.titanium.bench;

public final class Waits {
   private static long acquire;
   private static long submit;
   private static long present;

   private Waits() {
   }

   public static void acquired(long started) {
      acquire = System.nanoTime() - started;
   }

   public static void submitted(long started) {
      submit = System.nanoTime() - started;
   }

   public static void presented(long started) {
      present = System.nanoTime() - started;
   }

   static long acquire() {
      return acquire;
   }

   static long submit() {
      return submit;
   }

   static long present() {
      return present;
   }
}
