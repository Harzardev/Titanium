package dev.titanium.core.math;

public final class ViewPlanes {
   private static final float EPSILON = 0.05F;
   private final float[] planes = new float[20];
   private boolean valid;

   public void set(
      float m00, float m01, float m03,
      float m10, float m11, float m13,
      float m20, float m21, float m23,
      float m30, float m31, float m33
   ) {
      this.plane(0, m03 + m00, m13 + m10, m23 + m20, m33 + m30);
      this.plane(1, m03 - m00, m13 - m10, m23 - m20, m33 - m30);
      this.plane(2, m03 + m01, m13 + m11, m23 + m21, m33 + m31);
      this.plane(3, m03 - m01, m13 - m11, m23 - m21, m33 - m31);
      this.plane(4, m03, m13, m23, m33);
      this.valid = true;
      for (float value : this.planes) {
         if (!Float.isFinite(value)) {
            this.valid = false;
            break;
         }
      }
   }

   private void plane(int index, float a, float b, float c, float d) {
      int i = index * 4;
      this.planes[i] = a;
      this.planes[i + 1] = b;
      this.planes[i + 2] = c;
      this.planes[i + 3] = d + EPSILON * (Math.abs(a) + Math.abs(b) + Math.abs(c));
   }

   public void invalidate() {
      this.valid = false;
   }

   public boolean isValid() {
      return this.valid;
   }

   public boolean intersects(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
      float[] p = this.planes;
      for (int i = 0; i < 20; i += 4) {
         float a = p[i], b = p[i + 1], c = p[i + 2];
         if (a * (a >= 0.0F ? maxX : minX) + b * (b >= 0.0F ? maxY : minY) + c * (c >= 0.0F ? maxZ : minZ) + p[i + 3] < 0.0F) {
            return false;
         }
      }
      return true;
   }
}
