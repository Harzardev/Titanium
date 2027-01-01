package dev.titanium.intro;

import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;

final class Stage {
   private static final float EYE = 24.0F;
   private static final float VANISH_X = 0.0F;
   private static final float VANISH_Y = -3.0F;
   private static final float INSET = 0.03F;
   final Sheet sheet;
   final float unit;
   final float halfWidth;
   final float halfHeight;
   final int width;
   final int height;
   private final float centerX;
   private final float centerY;
   final float scale;
   final float lookX;
   final float lookY;
   private float[] corners = new float[16 * 1024];
   private int[] colors = new int[1024];
   private int count;
   float shiftX;
   float shiftY;

   Stage(Sheet sheet, int width, int height, Camera camera) {
      this.sheet = sheet;
      this.width = width;
      this.height = height;
      this.unit = Math.min(width * 0.66F / Title.WIDTH, height / 20.4F);
      this.halfWidth = width / this.unit / 2.0F;
      this.halfHeight = height / this.unit / 2.0F;
      this.centerX = width / 2.0F;
      this.centerY = height / 2.0F;
      this.scale = this.unit * camera.zoom;
      this.lookX = camera.x;
      this.lookY = camera.y;
   }

   float x(float x, float z) {
      return this.centerX + (VANISH_X + (x + this.shiftX - this.lookX - VANISH_X) * EYE / (EYE - z)) * this.scale;
   }

   float y(float y, float z) {
      return this.centerY - (VANISH_Y + (y + this.shiftY - this.lookY - VANISH_Y) * EYE / (EYE - z)) * this.scale;
   }

   static int tint(float red, float green, float blue, float alpha) {
      return channel(alpha) << 24 | channel(red) << 16 | channel(green) << 8 | channel(blue);
   }

   static int channel(float value) {
      return Math.clamp(Math.round(value * 255.0F), 0, 255);
   }

   static int fade(int color, float alpha) {
      return Math.round((color >>> 24) * Math.clamp(alpha, 0.0F, 1.0F)) << 24 | color & 0xFFFFFF;
   }

   void raw(
      float ax, float ay, float bx, float by, float cx, float cy, float dx, float dy, Sheet.Region r, float u0, float v0, float u1, float v1, int turn, int color
   ) {
      if (color >>> 24 == 0) {
         return;
      }
      if (this.count == this.colors.length) {
         this.colors = Arrays.copyOf(this.colors, this.count * 2);
         this.corners = Arrays.copyOf(this.corners, this.count * 32);
      }
      float left = (r.x() + u0 + INSET) / Sheet.WIDE, right = (r.x() + u1 - INSET) / Sheet.WIDE;
      float top = (r.y() + v0 + INSET) / Sheet.HIGH, bottom = (r.y() + v1 - INSET) / Sheet.HIGH;
      float[] u = {left, left, right, right}, v = {top, bottom, bottom, top};
      float[] x = {ax, bx, cx, dx}, y = {ay, by, cy, dy};
      boolean flipped = (cx - ax) * (by - dy) - (cy - ay) * (bx - dx) < 0.0F;
      int at = this.count * 16;
      for (int i = 0; i < 4; i++) {
         int corner = flipped ? 3 - i : i, picture = corner + turn & 3;
         this.corners[at++] = x[corner];
         this.corners[at++] = y[corner];
         this.corners[at++] = u[picture];
         this.corners[at++] = v[picture];
      }
      this.colors[this.count++] = color;
   }

   void flat(float left, float bottom, float right, float top, float z, Sheet.Region r, float u0, float v0, float u1, float v1, int turn, int color) {
      float x0 = this.x(left, z), x1 = this.x(right, z), y0 = this.y(top, z), y1 = this.y(bottom, z);
      if (x1 < 0.0F || x0 > this.width || y1 < 0.0F || y0 > this.height) {
         return;
      }
      this.raw(x0, y0, x0, y1, x1, y1, x1, y0, r, u0, v0, u1, v1, turn, color);
   }

   void flat(float left, float bottom, float right, float top, float z, Sheet.Region r, int color) {
      this.flat(left, bottom, right, top, z, r, 0.0F, 0.0F, r.width(), r.height(), 0, color);
   }

   void box(float left, float bottom, float right, float top, float z, int color) {
      this.flat(left, bottom, right, top, z, this.sheet.get("white"), color);
   }

   void glow(float x, float y, float z, float radius, int color) {
      this.flat(x - radius, y - radius, x + radius, y + radius, z, this.sheet.get("glow"), color);
   }

   void wall(float x0, float y0, float x1, float y1, float low, float high, Sheet.Region r, float u0, float v0, float u1, float v1, int color) {
      this.raw(
         this.x(x0, high), this.y(y0, high), this.x(x0, low), this.y(y0, low), this.x(x1, low), this.y(y1, low), this.x(x1, high), this.y(y1, high), r, u0, v0, u1, v1, 0,
         color
      );
   }

   void cuboid(float[] origin, float[] a, float[] b, float[] c, Sheet.Region[] faces, float[] lights, float alpha) {
      for (int face = 0; face < 6; face++) {
         if (faces[face] == null) {
            continue;
         }
         float[] out = face < 2 ? c : face < 4 ? a : b, across = face < 2 ? a : face < 4 ? c : a, down = face < 2 || face < 4 ? b : c;
         float side = (face & 1) == 0 ? 1.0F : -1.0F;
         float turn = face < 2 ? side : face < 4 ? -side : 1.0F, drop = face < 4 ? -1.0F : side;
         float[] px = new float[4], py = new float[4];
         for (int corner = 0; corner < 4; corner++) {
            float s = corner < 2 ? -turn : turn, t = corner == 0 || corner == 3 ? -drop : drop;
            float x = origin[0] + out[0] * side + across[0] * s + down[0] * t, y = origin[1] + out[1] * side + across[1] * s + down[1] * t;
            float z = origin[2] + out[2] * side + across[2] * s + down[2] * t;
            px[corner] = this.x(x, z);
            py[corner] = this.y(y, z);
         }
         if ((px[2] - px[0]) * (py[1] - py[3]) - (py[2] - py[0]) * (px[1] - px[3]) <= 0.0F) {
            continue;
         }
         Sheet.Region r = faces[face];
         float light = lights[face];
         this.raw(px[0], py[0], px[1], py[1], px[2], py[2], px[3], py[3], r, 0.0F, 0.0F, r.width(), r.height(), 0, tint(light, light, light, alpha));
      }
   }

   void draw(GuiGraphicsExtractor graphics) {
      if (this.count > 0) {
         graphics.guiRenderState.addGuiElement(
            new Layer(this.sheet.setup(), Arrays.copyOf(this.corners, this.count * 16), Arrays.copyOf(this.colors, this.count), this.count, new ScreenRectangle(0, 0, this.width, this.height))
         );
         this.count = 0;
      }
   }
}
