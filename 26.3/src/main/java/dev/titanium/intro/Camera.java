package dev.titanium.intro;

import java.util.ArrayList;
import java.util.List;

final class Camera {
   private final List<float[]> stops = new ArrayList<>();
   float x;
   float y;
   float zoom = 1.0F;

   void stop(float time, float x, float y, float zoom) {
      this.stops.add(new float[] {time, x, y, (float) Math.log(zoom)});
   }

   void aim(float time) {
      int last = this.stops.size() - 1, at = 0;
      float now = Math.clamp(time, this.stops.getFirst()[0], this.stops.getLast()[0]);
      while (at < last - 1 && now > this.stops.get(at + 1)[0]) {
         at++;
      }
      float[] from = this.stops.get(at), to = this.stops.get(at + 1);
      float length = to[0] - from[0], part = (now - from[0]) / length;
      this.x = curve(from[1], to[1], this.slope(at, 1) * length, this.slope(at + 1, 1) * length, part);
      this.y = curve(from[2], to[2], this.slope(at, 2) * length, this.slope(at + 1, 2) * length, part);
      this.zoom = (float) Math.exp(curve(from[3], to[3], this.slope(at, 3) * length, this.slope(at + 1, 3) * length, part));
   }

   void leave(float gone) {
      float back = Math.min(1.0F, gone / 0.6F), home = 1.0F - back * back * (3.0F - 2.0F * back);
      this.x *= home;
      this.y *= home;
      this.zoom = (float) Math.exp(Math.log(this.zoom) * home) * (1.0F + gone * gone * 0.9F);
   }

   private float slope(int at, int value) {
      if (at == 0 || at == this.stops.size() - 1) {
         return 0.0F;
      }
      float[] before = this.stops.get(at - 1), here = this.stops.get(at), after = this.stops.get(at + 1);
      float in = (here[value] - before[value]) / (here[0] - before[0]), out = (after[value] - here[value]) / (after[0] - here[0]);
      return in * out <= 0.0F ? 0.0F : 2.0F * in * out / (in + out);
   }

   private static float curve(float from, float to, float leaving, float arriving, float t) {
      float square = t * t, cube = square * t;
      return from * (2.0F * cube - 3.0F * square + 1.0F) + leaving * (cube - 2.0F * square + t) + to * (3.0F * square - 2.0F * cube) + arriving * (cube - square);
   }
}
