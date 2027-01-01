package dev.titanium.shaders;

import net.minecraft.client.Minecraft;

public final class ColorSplit {
   private static final ThreadLocal<Boolean> COMPILING = ThreadLocal.withInitial(() -> false);
   private static volatile boolean wanted;

   private ColorSplit() {
   }

   static void want(boolean split) {
      if (split != wanted) {
         wanted = split;
         Minecraft minecraft = Minecraft.getInstance();
         minecraft.schedule(minecraft.levelExtractor::allChanged);
      }
   }

   public static void begin() {
      COMPILING.set(wanted);
   }

   public static void end() {
      COMPILING.set(false);
   }

   public static boolean isActive() {
      return COMPILING.get();
   }

   public static int join(int brightness, int tint) {
      return brightness << 24 | tint & 0xFFFFFF;
   }
}
