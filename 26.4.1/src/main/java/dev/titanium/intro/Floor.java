package dev.titanium.intro;

final class Floor {
   static final int DOOR = 2;
   static final float DOOR_Y = -4.0F;
   private static final float DEEP = -5.0F;
   private static final int THICK = 3;
   private static final int AROUND = 2;
   private final int left;
   private final int right;
   private final int bottom;
   private final int top;

   Floor(Stage stage) {
      float wide = stage.halfWidth * stage.unit / stage.scale, high = stage.halfHeight * stage.unit / stage.scale;
      this.left = (int) Math.floor(stage.lookX - wide) - AROUND;
      this.right = (int) Math.ceil(stage.lookX + wide) + AROUND;
      this.bottom = (int) Math.floor(stage.lookY - high) - AROUND;
      this.top = (int) Math.ceil(stage.lookY + high) + AROUND;
   }

   private static int noise(int x, int y) {
      int hash = x * 73428767 ^ y * 912931 ^ 0x5F3759DF;
      hash ^= hash >>> 13;
      return hash * 1274126177 >>> 8 & 0xFFFF;
   }

   private static boolean isDoor(int column, int row) {
      return column >= -DOOR && column < DOOR && row >= DOOR_Y - DOOR && row < DOOR_Y + DOOR;
   }

   void pit(Stage stage, float open, float shine, float alpha) {
      if (open <= 0.0F) {
         return;
      }
      float bottom = DOOR_Y - DOOR, top = DOOR_Y + DOOR;
      stage.box(-DOOR, bottom, DOOR, top, DEEP, Stage.tint(0.02F, 0.02F, 0.04F, alpha));
      Sheet.Region side = stage.sheet.get("piston_side");
      for (int i = 0; i < DOOR * 2; i++) {
         for (int deep = 0; deep < 5; deep++) {
            float light = Math.max(0.03F, (0.30F + shine * 0.55F) * (1.0F - deep / 5.5F)), x = i - DOOR, y = bottom + i;
            int color = Stage.tint(light * 0.86F, light * 0.72F, light * 1.15F, alpha);
            stage.wall(x, top, x + 1, top, -deep - 1, -deep, side, 0, 0, 16, 16, color);
            stage.wall(x, bottom, x + 1, bottom, -deep - 1, -deep, side, 0, 0, 16, 16, color);
            stage.wall(-DOOR, y, -DOOR, y + 1, -deep - 1, -deep, side, 0, 0, 16, 16, color);
            stage.wall(DOOR, y, DOOR, y + 1, -deep - 1, -deep, side, 0, 0, 16, 16, color);
         }
      }
      stage.glow(0.0F, DOOR_Y, DEEP, 4.5F, Stage.fade(0xFF8C7CFF, shine * alpha));
   }

   void door(Stage stage, float open, Light light, float alpha) {
      float sink = Math.min(1.0F, open * 3.0F), slide = Math.clamp((open - 0.33F) / 0.67F, 0.0F, 1.0F) * DOOR;
      if (slide >= DOOR) {
         return;
      }
      for (int row = -DOOR; row < DOOR; row++) {
         for (int column = -DOOR; column < DOOR; column++) {
            float x = column + (column < 0 ? -slide : slide), y = DOOR_Y + row;
            this.tile(stage, x, y, -sink, column, (int) y, light, 1.0F - sink * 0.45F, alpha);
         }
      }
   }

   void tiles(Stage stage, float time, float apart, Light light, boolean hole, float alpha) {
      float home = stage.shiftX;
      for (int row = this.bottom; row < this.top; row++) {
         for (int column = this.left; column < this.right; column++) {
            if (hole && isDoor(column, row)) {
               continue;
            }
            stage.shiftX = home + (column < 0 ? -apart : apart);
            this.tile(stage, column, row, light.lift(column + 0.5F, row + 0.5F), column, row, light, 1.0F, alpha);
         }
      }
      if (apart > 0.0F) {
         Sheet.Region side = stage.sheet.get("piston_side");
         for (int row = this.bottom; row < this.top; row++) {
            for (int half = -1; half <= 1; half += 2) {
               stage.shiftX = home + half * apart;
               for (int deep = 0; deep < THICK; deep++) {
                  float tone = 0.62F - deep * 0.18F;
                  stage.wall(0.0F, row, 0.0F, row + 1, -deep - 1, -deep, side, 0, 0, 16, 16, Stage.tint(tone, tone, tone * 1.2F, alpha));
               }
            }
         }
      }
      stage.shiftX = home;
   }

   private void tile(Stage stage, float x, float y, float z, int column, int row, Light light, float dim, float alpha) {
      int noise = noise(column, row);
      String name = noise % 100 < 74 ? "deepslate_tiles" : noise % 100 < 86 ? "cracked_deepslate_tiles" : noise % 100 < 95 ? "deepslate_bricks" : "polished_deepslate";
      float tone = (0.88F + (noise >> 7 & 15) / 62.0F) * dim * 1.35F;
      float[] around = light.at(column + 0.5F, row + 0.5F);
      stage.flat(x, y, x + 1.0F, y + 1.0F, z, stage.sheet.get(name), Stage.tint(around[0] * tone, around[1] * tone, around[2] * tone, alpha));
   }
}
