package dev.titanium.intro;

import dev.titanium.ui.Theme;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class Light {
   private static final int WIDE = 60;
   private static final int HIGH = 36;
   private static final float WAVE_SPEED = 19.0F;
   private static final float WAVE_REACH = 30.0F;
   private static final float WAVE_WIDTH = 2.6F;
   private static final float WAVE_LIFT = 0.55F;
   private final float[] red = new float[WIDE * HIGH];
   private final float[] violet = new float[WIDE * HIGH];
   private final float[] warm = new float[WIDE * HIGH];
   private final float[] result = new float[3];
   private final List<Wave> waves = new ArrayList<>();

   private record Wave(float x, float y, float radius, float strength, int color) {
      float at(float x, float y) {
         float dx = x - this.x, dy = y - this.y, near = 1.0F - Math.abs((float) Math.sqrt(dx * dx + dy * dy) - this.radius) / WAVE_WIDTH;
         return near <= 0.0F ? 0.0F : near * near * this.strength;
      }
   }

   void clear() {
      Arrays.fill(this.red, 0.0F);
      Arrays.fill(this.violet, 0.0F);
      Arrays.fill(this.warm, 0.0F);
      this.waves.clear();
   }

   void wave(float x, float y, float since, float strength) {
      float radius = since * WAVE_SPEED, left = 1.0F - radius / WAVE_REACH;
      if (since > 0.0F && left > 0.0F) {
         this.waves.add(new Wave(x, y, radius, strength * left, Theme.accent(1.0F - left)));
      }
   }

   float lift(float x, float y) {
      float all = 0.0F;
      for (int i = 0; i < this.waves.size(); i++) {
         all += this.waves.get(i).at(x, y);
      }
      return all * WAVE_LIFT;
   }

   private static void spread(float[] target, float x, float y, float reach, float strength) {
      if (strength <= 0.0F) {
         return;
      }
      int column = (int) Math.floor(x) + WIDE / 2, row = (int) Math.floor(y) + HIGH / 2, steps = (int) Math.ceil(reach);
      for (int j = Math.max(0, row - steps); j <= Math.min(HIGH - 1, row + steps); j++) {
         for (int i = Math.max(0, column - steps); i <= Math.min(WIDE - 1, column + steps); i++) {
            float level = 1.0F - (Math.abs(i - column) + Math.abs(j - row)) / reach;
            int at = j * WIDE + i;
            target[at] = Math.max(target[at], level * strength);
         }
      }
   }

   void redstone(float x, float y, float strength) {
      spread(this.red, x, y, 5.5F, strength);
   }

   void logo(float x, float y, float strength) {
      spread(this.violet, x, y, 13.0F, strength);
   }

   void lamp(float x, float y, float strength) {
      spread(this.warm, x, y, 9.0F, strength);
   }

   float[] at(float x, float y) {
      int column = Math.clamp((int) Math.floor(x) + WIDE / 2, 0, WIDE - 1), row = Math.clamp((int) Math.floor(y) + HIGH / 2, 0, HIGH - 1);
      int at = row * WIDE + column;
      float r = this.red[at] * this.red[at], v = this.violet[at] * this.violet[at], w = this.warm[at] * this.warm[at];
      this.result[0] = 0.175F + r * 0.85F + v * 0.58F + w * 0.95F;
      this.result[1] = 0.185F + r * 0.10F + v * 0.46F + w * 0.66F;
      this.result[2] = 0.235F + r * 0.06F + v * 0.98F + w * 0.30F;
      for (int i = 0; i < this.waves.size(); i++) {
         Wave wave = this.waves.get(i);
         float strength = wave.at(x, y) / 255.0F;
         this.result[0] += (wave.color >> 16 & 255) * strength;
         this.result[1] += (wave.color >> 8 & 255) * strength;
         this.result[2] += (wave.color & 255) * strength;
      }
      return this.result;
   }
}
