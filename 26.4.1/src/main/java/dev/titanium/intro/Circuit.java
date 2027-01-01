package dev.titanium.intro;

import java.util.ArrayList;
import java.util.List;

final class Circuit {
   private final List<Wire> wires = new ArrayList<>();
   private float lastX;
   private float lastY;

   private static final class Wire {
      private final float x;
      private final float y;
      private final boolean repeater;
      private final int facing;
      private final float start;
      private int joins;

      private Wire(float x, float y, boolean repeater, int facing, float start) {
         this.x = x;
         this.y = y;
         this.repeater = repeater;
         this.facing = facing;
         this.start = start;
      }
   }

   float run(float fromX, float fromY, float toX, float toY, float start, float each, int repeaterAt) {
      float dx = Math.signum(toX - fromX), dy = Math.signum(toY - fromY), time = start;
      int steps = Math.round(Math.abs(toX - fromX) + Math.abs(toY - fromY)), facing = dy > 0.0F ? 0 : dx > 0.0F ? 1 : dy < 0.0F ? 2 : 3;
      for (int i = 0; i <= steps; i++) {
         boolean repeater = i == repeaterAt;
         time += repeater ? 0.10F : each;
         Wire wire = new Wire(fromX + dx * i, fromY + dy * i, repeater, facing, time);
         if (!this.wires.isEmpty()) {
            Wire last = this.wires.getLast();
            float gapX = wire.x - last.x, gapY = wire.y - last.y;
            if (Math.abs(gapX) + Math.abs(gapY) < 1.5F) {
               last.joins |= side(gapX, gapY);
               wire.joins |= side(-gapX, -gapY);
            }
         }
         this.wires.add(wire);
      }
      return time;
   }

   void open(int joins) {
      this.wires.getLast().joins |= joins;
   }

   private static int side(float x, float y) {
      return y > 0.5F ? 1 : x > 0.5F ? 2 : y < -0.5F ? 4 : 8;
   }

   List<Float> clicks() {
      return this.wires.stream().filter(wire -> wire.repeater).map(wire -> wire.start).toList();
   }

   void sparks(Sparks sparks) {
      for (int i = 0; i < this.wires.size(); i++) {
         Wire wire = this.wires.get(i);
         sparks.add(Sparks.Kind.RED, wire.start, wire.x, wire.y, 0.1F, wire.repeater ? 9 : i % 2 == 0 ? 3 : 1, wire.repeater ? 4.2F : 2.6F, 3.4F, 0.55F);
      }
   }

   float reaches(float x, float row) {
      Wire best = null;
      for (Wire wire : this.wires) {
         if (wire.y == row && (best == null || Math.abs(wire.x - x) < Math.abs(best.x - x))) {
            best = wire;
         }
      }
      return best == null ? 0.0F : best.start;
   }

   private static float power(Wire wire, float time, float pulse) {
      if (time < wire.start) {
         return 0.0F;
      }
      float dim = pulse - wire.start;
      return dim > 0.0F && dim < 0.16F ? 0.25F : 1.0F;
   }

   void light(Light light, float time, float pulse) {
      for (Wire wire : this.wires) {
         light.redstone(wire.x, wire.y, power(wire, time, pulse));
      }
   }

   void draw(Stage stage, float time, float pulse, float apart, Light light, float alpha) {
      Sheet.Region dot = stage.sheet.get("redstone_dust_dot"), line = stage.sheet.get("redstone_dust_line0");
      float home = stage.shiftX;
      for (Wire wire : this.wires) {
         stage.shiftX = home + (wire.x < 0.0F ? -apart : apart);
         float power = power(wire, time, pulse), fresh = Math.max(0.0F, 1.0F - (time - wire.start) * 4.0F) * (power > 0.0F ? 1.0F : 0.0F);
         float x = wire.x - 0.5F, y = wire.y - 0.5F, z = light.lift(wire.x, wire.y);
         if (wire.repeater) {
            float[] around = light.at(wire.x, wire.y);
            int color = Stage.tint(around[0] + 0.12F, around[1] + 0.12F, around[2] + 0.12F, alpha);
            int turn = wire.facing;
            stage.flat(x, y, x + 1.0F, y + 1.0F, z, stage.sheet.get(power > 0.0F ? "repeater_on" : "repeater"), 0, 0, 16, 16, turn, color);
         } else {
            int color = Stage.tint(0.30F + power * 0.70F, power * 0.16F + fresh * 0.55F, power * 0.03F + fresh * 0.4F, alpha);
            boolean straight = wire.joins == 5 || wire.joins == 10;
            if (!straight) {
               stage.flat(x, y, x + 1.0F, y + 1.0F, z, dot, color);
            }
            if ((wire.joins & 1) != 0) {
               stage.flat(x, y + 0.5F, x + 1.0F, y + 1.0F, z, line, 0, 0, 16, 8, 0, color);
            }
            if ((wire.joins & 4) != 0) {
               stage.flat(x, y, x + 1.0F, y + 0.5F, z, line, 0, 8, 16, 16, 0, color);
            }
            if ((wire.joins & 2) != 0) {
               stage.flat(x + 0.5F, y, x + 1.0F, y + 1.0F, z, line, 0, 0, 16, 8, 1, color);
            }
            if ((wire.joins & 8) != 0) {
               stage.flat(x, y, x + 0.5F, y + 1.0F, z, line, 0, 8, 16, 16, 1, color);
            }
         }
         if (power > 0.0F) {
            stage.glow(wire.x, wire.y, z, 1.5F + fresh * 1.4F, Stage.fade(0xFFFF2A0A, (0.16F * power + fresh * 0.34F) * alpha));
         }
      }
      stage.shiftX = home;
   }
}
