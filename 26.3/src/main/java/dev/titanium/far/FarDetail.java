package dev.titanium.far;

public enum FarDetail {
   FAST(96.0),
   BALANCED(176.0),
   FINE(320.0);

   final double full;

   FarDetail(double full) {
      this.full = full;
   }
}
