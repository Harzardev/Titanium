package dev.titanium.qol;

import com.mojang.blaze3d.platform.InputConstants;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

public final class Clicks {
   private static final long SECOND = 1_000_000_000L;
   private static final LongArrayFIFOQueue ATTACK = new LongArrayFIFOQueue();
   private static final LongArrayFIFOQueue USE = new LongArrayFIFOQueue();

   private Clicks() {
   }

   public static void record(InputConstants.Key key) {
      Options options = Minecraft.getInstance().options;
      if (options == null) {
         return;
      }
      if (key.equals(KeyMappingHelper.getBoundKeyOf(options.keyAttack))) {
         ATTACK.enqueue(System.nanoTime());
         count(ATTACK);
      }
      if (key.equals(KeyMappingHelper.getBoundKeyOf(options.keyUse))) {
         USE.enqueue(System.nanoTime());
         count(USE);
      }
   }

   public static int attacks() {
      return count(ATTACK);
   }

   public static int uses() {
      return count(USE);
   }

   private static int count(LongArrayFIFOQueue times) {
      long now = System.nanoTime();
      while (!times.isEmpty() && now - times.firstLong() > SECOND) {
         times.dequeueLong();
      }
      return times.size();
   }
}
