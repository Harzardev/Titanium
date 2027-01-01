package dev.titanium.qol.display;

import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Toggle;
import dev.titanium.ui.FrameHistory;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;

final class FpsDisplay extends OwnDisplay {
   private static final long REFRESH_MILLIS = 250L;
   private static final int GRAPH_WIDTH = 100;
   private static final int GRAPH_HEIGHT = 24;
   private static final float GRAPH_MILLIS = 33.3F;
   private static final int GOOD = 0xFF7BE88E;
   private static final int FAIR = 0xFFFFE66B;
   private static final int BAD = 0xFFFF6B5E;
   private long updated;
   private String fps = "";
   private String details = "";

   FpsDisplay(Toggle shown) {
      super(shown, "fps", 0.0F, 0.0F);
   }

   @Override
   protected boolean measure(boolean sample) {
      long now = Util.getMillis();
      if (now - this.updated > REFRESH_MILLIS || this.fps.isEmpty()) {
         this.updated = now;
         double rate = FrameHistory.framesPerSecond();
         this.fps = Math.round(rate) + " FPS";
         this.details = String.format(Locale.ROOT, "%.1f ms, 1%% low %.0f", rate == 0.0 ? 0.0 : 1000.0 / rate, FrameHistory.lowestPercent());
      }
      boolean simple = QualityOfLife.FPS_STYLE.is(QualityOfLife.FpsStyle.SIMPLE);
      boolean graph = QualityOfLife.FPS_STYLE.is(QualityOfLife.FpsStyle.GRAPH);
      this.width = this.font().width(this.fps);
      this.height = LINE - 2;
      if (!simple) {
         this.width = Math.max(this.width, this.font().width(this.details));
         this.height += LINE;
      }
      if (graph) {
         this.width = Math.max(this.width, GRAPH_WIDTH);
         this.height += GRAPH_HEIGHT + 3;
      }
      return true;
   }

   @Override
   protected void draw(GuiGraphicsExtractor graphics, boolean sample) {
      line(graphics, this.font(), this.fps, 0, 0);
      if (QualityOfLife.FPS_STYLE.is(QualityOfLife.FpsStyle.SIMPLE)) {
         return;
      }
      line(graphics, this.font(), this.details, 0, LINE);
      if (!QualityOfLife.FPS_STYLE.is(QualityOfLife.FpsStyle.GRAPH)) {
         return;
      }
      int count = Math.min(FrameHistory.size(), this.width);
      for (int i = 0; i < count; i++) {
         float millis = FrameHistory.millis(i);
         int size = Math.clamp(Math.round(millis / GRAPH_MILLIS * GRAPH_HEIGHT), 1, GRAPH_HEIGHT);
         int x = this.width - 1 - i;
         graphics.fill(x, this.height - size, x + 1, this.height, millis < 17.0F ? GOOD : millis < 34.0F ? FAIR : BAD);
      }
   }
}
