package dev.titanium.bench;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.commands.GpuQueryPool;
import java.util.Map;
import java.util.OptionalLong;
import java.util.TreeMap;

final class GpuTimers implements AutoCloseable {
   private static final int FRAMES = 8;
   private static final int SLOTS = 40;
   private final GpuQueryPool pool = RenderSystem.getDevice().createTimestampQueryPool(FRAMES * SLOTS);
   private final double period = RenderSystem.getDevice().getDeviceInfo().timestampPeriod();
   private final String[][] names = new String[FRAMES][SLOTS];
   private final int[] counts = new int[FRAMES];
   private final Stage[] stages = new Stage[FRAMES];
   private int current;
   private boolean open;

   static final class Stage {
      final Map<String, Double> passes = new TreeMap<>();
      double total;
      int frames;

      double average() {
         return this.frames == 0 ? 0.0 : this.total / this.frames;
      }
   }

   void begin(Stage stage) {
      this.current = (this.current + 1) % FRAMES;
      this.collect(this.current);
      this.stages[this.current] = stage;
      this.counts[this.current] = 0;
      this.open = true;
      this.write("start");
   }

   void mark(String name) {
      if (this.open && this.counts[this.current] < SLOTS - 1) {
         this.write(name);
      }
   }

   void end(String name) {
      if (this.open) {
         this.write(name);
         this.open = false;
      }
   }

   private void write(String name) {
      int slot = this.counts[this.current]++;
      this.names[this.current][slot] = name;
      RenderSystem.getDevice().createCommandEncoder().writeTimestamp(this.pool, this.current * SLOTS + slot);
   }

   private void collect(int frame) {
      Stage stage = this.stages[frame];
      int count = this.counts[frame];
      if (stage == null || count < 2) {
         return;
      }
      OptionalLong[] values = this.pool.getValues(frame * SLOTS, count);
      for (OptionalLong value : values) {
         if (value.isEmpty()) {
            return;
         }
      }
      for (int i = 1; i < count; i++) {
         if (values[i].getAsLong() < values[i - 1].getAsLong()) {
            return;
         }
      }
      for (int i = 1; i < count; i++) {
         stage.passes.merge(this.names[frame][i], (values[i].getAsLong() - values[i - 1].getAsLong()) * this.period / 1.0E6, Double::sum);
      }
      stage.total += (values[count - 1].getAsLong() - values[0].getAsLong()) * this.period / 1.0E6;
      stage.frames++;
   }

   @Override
   public void close() {
      this.pool.close();
   }
}
