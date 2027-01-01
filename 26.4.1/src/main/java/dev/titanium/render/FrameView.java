package dev.titanium.render;

import dev.titanium.core.math.ViewPlanes;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

public final class FrameView {
   private static final Matrix4f PROJECTION = new Matrix4f();
   private static final Matrix4f CLIP = new Matrix4f();
   private static final ViewPlanes PLANES = new ViewPlanes();
   private static final float SNAP_TOLERANCE = 0.125F;
   private static final float FALLBACK_FOCAL_LENGTH = 100.0F;
   private static final Matrix4f PRODUCT = new Matrix4f();
   private static boolean captured;
   private static boolean fused;
   private static float snapMargin = SNAP_TOLERANCE / FALLBACK_FOCAL_LENGTH;

   private FrameView() {
   }

   public static void capture(Matrix4fc projection) {
      PROJECTION.set(projection);
      captured = true;
   }

   public static Matrix4fc projection() {
      return PROJECTION;
   }

   public static Matrix4f clip() {
      return CLIP;
   }

   public static boolean isReady() {
      return PLANES.isValid();
   }

   public static void setFused(boolean value) {
      fused = value;
   }

   public static Matrix4f product(Matrix4fc m) {
      Matrix4f p = PROJECTION;
      PRODUCT.set(
         dot(p.m00(), p.m10(), p.m20(), p.m30(), m.m00(), m.m01(), m.m02(), m.m03()), dot(p.m01(), p.m11(), p.m21(), p.m31(), m.m00(), m.m01(), m.m02(), m.m03()),
         dot(p.m02(), p.m12(), p.m22(), p.m32(), m.m00(), m.m01(), m.m02(), m.m03()), dot(p.m03(), p.m13(), p.m23(), p.m33(), m.m00(), m.m01(), m.m02(), m.m03()),
         dot(p.m00(), p.m10(), p.m20(), p.m30(), m.m10(), m.m11(), m.m12(), m.m13()), dot(p.m01(), p.m11(), p.m21(), p.m31(), m.m10(), m.m11(), m.m12(), m.m13()),
         dot(p.m02(), p.m12(), p.m22(), p.m32(), m.m10(), m.m11(), m.m12(), m.m13()), dot(p.m03(), p.m13(), p.m23(), p.m33(), m.m10(), m.m11(), m.m12(), m.m13()),
         dot(p.m00(), p.m10(), p.m20(), p.m30(), m.m20(), m.m21(), m.m22(), m.m23()), dot(p.m01(), p.m11(), p.m21(), p.m31(), m.m20(), m.m21(), m.m22(), m.m23()),
         dot(p.m02(), p.m12(), p.m22(), p.m32(), m.m20(), m.m21(), m.m22(), m.m23()), dot(p.m03(), p.m13(), p.m23(), p.m33(), m.m20(), m.m21(), m.m22(), m.m23()),
         dot(p.m00(), p.m10(), p.m20(), p.m30(), m.m30(), m.m31(), m.m32(), m.m33()), dot(p.m01(), p.m11(), p.m21(), p.m31(), m.m30(), m.m31(), m.m32(), m.m33()),
         dot(p.m02(), p.m12(), p.m22(), p.m32(), m.m30(), m.m31(), m.m32(), m.m33()), dot(p.m03(), p.m13(), p.m23(), p.m33(), m.m30(), m.m31(), m.m32(), m.m33())
      );
      return PRODUCT;
   }

   private static float dot(float a, float b, float c, float d, float x, float y, float z, float w) {
      if (fused) {
         return Math.fma(a, x, Math.fma(b, y, Math.fma(c, z, d * w)));
      }
      return a * x + (b * y + (c * z + d * w));
   }

   public static float snapMargin() {
      return snapMargin;
   }

   private static float focalLength(int width, int height) {
      float x = (float) Math.sqrt(PROJECTION.m00() * PROJECTION.m00() + PROJECTION.m10() * PROJECTION.m10() + PROJECTION.m20() * PROJECTION.m20());
      float y = (float) Math.sqrt(PROJECTION.m01() * PROJECTION.m01() + PROJECTION.m11() * PROJECTION.m11() + PROJECTION.m21() * PROJECTION.m21());
      float focal = Math.min(x * width, y * height) * 0.5F;
      return focal > FALLBACK_FOCAL_LENGTH ? focal : FALLBACK_FOCAL_LENGTH;
   }

   public static ViewPlanes consume(Matrix4fc modelView, int width, int height) {
      if (!captured) {
         snapMargin = SNAP_TOLERANCE / FALLBACK_FOCAL_LENGTH;
         PLANES.invalidate();
         return PLANES;
      }
      captured = false;
      snapMargin = SNAP_TOLERANCE / focalLength(width, height);
      Matrix4f m = PROJECTION.mul(modelView, CLIP);
      PLANES.set(m.m00(), m.m01(), m.m03(), m.m10(), m.m11(), m.m13(), m.m20(), m.m21(), m.m23(), m.m30(), m.m31(), m.m33());
      return PLANES;
   }
}
