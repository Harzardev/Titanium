package dev.titanium.intro;

final class Logo {
   private static final float SIZE = 1.42F;
   private final Stage stage;
   private final Sheet.Region[] faces;
   private final Sheet.Region[] letters;

   Logo(Stage stage) {
      this.stage = stage;
      Sheet.Region side = stage.sheet.get("block_side"), top = stage.sheet.get("block_top"), glow = stage.sheet.get("block_glow");
      this.faces = new Sheet.Region[] {side, side, side, side, top, top};
      this.letters = new Sheet.Region[] {glow, glow, glow, glow, null, null};
   }

   void draw(float x, float y, float z, float yaw, float pitch, float shine, float alpha) {
      float cy = (float) Math.cos(yaw), sy = (float) Math.sin(yaw), cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
      float[] across = {cy, sy * sp, -sy * cp}, up = {0.0F, cp, sp}, out = {sy, -cy * sp, cy * cp};
      float[] a = scale(across), b = scale(up), c = scale(out), origin = {x, y, z};
      float[] lights = {light(out, 1), light(out, -1), light(across, 1), light(across, -1), light(up, 1), light(up, -1)};
      this.stage.cuboid(origin, a, b, c, this.faces, lights, alpha);
      if (shine > 0.0F) {
         this.stage.cuboid(origin, a, b, c, this.letters, new float[] {1, 1, 1, 1, 0, 0}, shine * alpha * 0.999F);
      }
   }

   private static float[] scale(float[] axis) {
      return new float[] {axis[0] * SIZE, axis[1] * SIZE, axis[2] * SIZE};
   }

   private static float light(float[] axis, int side) {
      return Math.clamp(0.66F + side * (axis[1] * 0.34F - axis[0] * 0.12F + axis[2] * 0.24F), 0.3F, 1.0F);
   }
}
