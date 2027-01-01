package dev.titanium.intro;

import dev.titanium.ui.Theme;
import java.util.ArrayList;
import java.util.List;

final class Sparks {
   private static final float FALL = 15.0F;
   private static final float DRAG = 2.6F;
   private static final float BOUNCE = 0.36F;
   private static final float ROUND = (float) (Math.PI * 2.0);
   private static final int MOTES = 30;
   private final List<Burst> bursts = new ArrayList<>();

   enum Kind {
      RED,
      BRIGHT,
      COLORED,
      DUST
   }

   private record Burst(Kind kind, float time, float x, float y, float z, int count, float speed, float lift, float life, int seed) {
   }

   void add(Kind kind, float time, float x, float y, float z, int count, float speed, float lift, float life) {
      this.bursts.add(new Burst(kind, time, x, y, z, count, speed, lift, life, this.bursts.size() * 31 + 7));
   }

   private static float random(int seed, int index, int part) {
      int hash = seed * 73428767 ^ index * 912931 ^ part * 0x5F3759DF;
      hash ^= hash >>> 15;
      hash *= 0x2C1B3C6D;
      hash ^= hash >>> 12;
      hash *= 0x297A2D39;
      hash ^= hash >>> 15;
      return (hash & 0xFFFFFF) / (float) 0x1000000;
   }

   private static float height(float from, float lift, float time) {
      float landing = (lift + (float) Math.sqrt(lift * lift + 2.0F * FALL * from)) / FALL;
      if (time <= landing) {
         return from + lift * time - FALL * time * time / 2.0F;
      }
      float after = time - landing, hop = (FALL * landing - lift) * BOUNCE;
      return Math.max(0.0F, hop * after - FALL * after * after / 2.0F);
   }

   void draw(Stage stage, float now, float apart) {
      float home = stage.shiftX;
      for (Burst burst : this.bursts) {
         float since = now - burst.time;
         if (since <= 0.0F || since >= burst.life) {
            continue;
         }
         stage.shiftX = home + (burst.x < 0.0F ? -apart : apart);
         for (int i = 0; i < burst.count; i++) {
            float part = since / (burst.life * (0.55F + 0.45F * random(burst.seed, i, 3)));
            if (part < 1.0F) {
               this.draw(stage, burst, i, since, part);
            }
         }
      }
      stage.shiftX = home;
   }

   private void draw(Stage stage, Burst burst, int index, float since, float part) {
      float angle = random(burst.seed, index, 0) * ROUND, speed = burst.speed * (0.3F + 0.7F * random(burst.seed, index, 1));
      float away = speed * (1.0F - (float) Math.exp(-DRAG * since)) / DRAG, x = burst.x + (float) Math.cos(angle) * away, y = burst.y + (float) Math.sin(angle) * away;
      if (burst.kind == Kind.DUST) {
         float size = 0.10F + 0.26F * part, tone = 0.42F + 0.16F * random(burst.seed, index, 4);
         square(stage, x, y, burst.z + part * 0.5F, size, Stage.tint(tone, tone, tone * 1.08F, 0.34F * (1.0F - part)));
         return;
      }
      float z = height(burst.z, burst.lift * (0.45F + 0.55F * random(burst.seed, index, 2)), since), left = 1.0F - part * part;
      int color = switch (burst.kind) {
         case RED -> Stage.tint(1.0F, 0.30F + 0.45F * (1.0F - part), 0.10F + 0.25F * (1.0F - part), left);
         case BRIGHT -> Stage.tint(1.0F, 0.93F, 0.80F, left);
         default -> Stage.fade(Theme.accent(random(burst.seed, index, 4)), left);
      };
      square(stage, x, y, z + 0.05F, 0.085F * (1.0F - 0.45F * part), color);
      stage.glow(x, y, z + 0.05F, 0.55F, Stage.fade(color, 0.30F * left));
   }

   private static void square(Stage stage, float x, float y, float z, float size, int color) {
      stage.box(x - size, y - size, x + size, y + size, z, color);
   }

   void motes(Stage stage, float since, float x, float y, float alpha) {
      if (alpha <= 0.0F) {
         return;
      }
      for (int i = 0; i < MOTES; i++) {
         float length = 2.2F + 1.8F * random(99, i, 0), turn = since / length + random(99, i, 1), part = turn - (float) Math.floor(turn);
         int round = (int) Math.floor(turn);
         float angle = random(round, i, 5) * ROUND + part * 0.9F, away = 1.9F + 6.2F * random(round, i, 6);
         float glow = (float) Math.sin(part * Math.PI) * alpha;
         int color = Theme.accent(random(round, i, 7));
         float moteX = x + (float) Math.cos(angle) * away, moteY = y + (float) Math.sin(angle) * away * 0.55F, z = part * 8.0F;
         square(stage, moteX, moteY, z, 0.055F, Stage.fade(color, 0.85F * glow));
         stage.glow(moteX, moteY, z, 0.6F, Stage.fade(color, 0.22F * glow));
      }
   }
}
