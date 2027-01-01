package dev.titanium.intro;

final class Title {
   static final float WIDTH = 24.0F;
   static final float HEIGHT = WIDTH * 44.0F / 256.0F;
   static final float BOTTOM = 4.15F;
   static final int STRIPS = 16;
   private static final float RISE = 1.5F;
   private static final float PUSH = 0.09F;
   private static final float WIDE = WIDTH / STRIPS;
   private static final float HOP = 0.6F;
   private static final int PICTURE = 1024 / STRIPS;
   private static final int LAYERS = 6;
   final float[] starts = new float[STRIPS];

   static float middle(int strip) {
      return (strip + 0.5F) * WIDE - WIDTH / 2.0F;
   }

   private static float hop(int strip, float wave) {
      float since = wave - strip * 0.045F;
      return since > 0.0F && since < 0.36F ? (float) Math.sin(since / 0.36F * Math.PI) * HOP : 0.0F;
   }

   private float height(int strip, float time, float wave) {
      float t = time - this.starts[strip];
      if (t <= 0.0F) {
         return 0.0F;
      }
      float pushed = Math.min(1.0F, t / PUSH), after = t - PUSH;
      float spring = after > 0.0F ? (float) (Math.exp(-after * 8.0F) * Math.cos(after * 24.0F)) * 0.7F : 0.7F * pushed;
      return (RISE + spring) * pushed + hop(strip, wave);
   }

   private static int tone(int layer, float up, float glint, float alpha) {
      float light = layer == LAYERS ? 0.32F + 0.58F * up + 0.10F * glint : 0.13F + 0.20F * layer / LAYERS;
      return Stage.tint(light, light, layer == LAYERS ? light : light * 1.15F, alpha);
   }

   void draw(Stage stage, float time, float wave, float apart, float alpha) {
      float home = stage.shiftX;
      Sheet.Region picture = stage.sheet.get("title");
      for (int layer = -1; layer <= LAYERS; layer++) {
         for (int strip = 0; strip < STRIPS; strip++) {
            float z = this.height(strip, time, wave);
            if (z <= 0.0F) {
               continue;
            }
            stage.shiftX = home + (strip < STRIPS / 2 ? -apart : apart);
            float left = strip * WIDE - WIDTH / 2.0F, up = Math.min(1.0F, z / RISE), drop = layer < 0 ? 0.35F : 0.0F;
            int color = layer < 0 ? Stage.tint(0.0F, 0.0F, 0.0F, 0.6F * up * alpha) : tone(layer, up, hop(strip, wave) / HOP, alpha);
            stage.flat(
               left, BOTTOM - drop, left + WIDE, BOTTOM + HEIGHT - drop, layer < 0 ? 0.0F : z * layer / LAYERS, picture, strip * PICTURE, 0, (strip + 1) * PICTURE, 176, 0, color
            );
         }
      }
      stage.shiftX = home;
   }

   void fly(Stage stage, float part, float[] goal) {
      float ease = part * part * (3.0F - 2.0F * part), hop = (float) Math.sin(part * Math.PI) * stage.unit * 0.5F;
      for (int layer = 0; layer <= LAYERS; layer++) {
         float z = RISE * layer / LAYERS, left = stage.x(-WIDTH / 2.0F, z), right = stage.x(WIDTH / 2.0F, z), top = stage.y(BOTTOM + HEIGHT, z), bottom = stage.y(BOTTOM, z);
         left += (goal[0] - left) * ease - hop;
         top += (goal[1] - top) * ease;
         right += (goal[0] + goal[2] - right) * ease + hop;
         bottom += (goal[1] + goal[3] - bottom) * ease + hop * 0.35F;
         int color = layer == LAYERS ? tone(layer, 1.0F, ease, 1.0F) : tone(layer, 1.0F, 0.0F, 1.0F - ease);
         stage.raw(left, top, left, bottom, right, bottom, right, top, stage.sheet.get("title"), 0, 0, 1024, 176, 0, color);
      }
   }
}
