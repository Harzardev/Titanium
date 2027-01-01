package dev.titanium.xz;

public class ArrayCache {
   private static final ArrayCache dummyCache = new ArrayCache();

   private static volatile ArrayCache defaultCache = dummyCache;

   public static ArrayCache getDummyCache() {
      return dummyCache;
   }

   public static ArrayCache getDefaultCache() {
      return defaultCache;
   }

   public static void setDefaultCache(ArrayCache arrayCache) {
      if (arrayCache == null)
         throw new NullPointerException();

      defaultCache = arrayCache;
   }

   public ArrayCache() {}

   public byte[] getByteArray(int size, boolean fillWithZeros) {
      return new byte[size];
   }

   public void putArray(byte[] array) {}

   public int[] getIntArray(int size, boolean fillWithZeros) {
      return new int[size];
   }

   public void putArray(int[] array) {}
}
