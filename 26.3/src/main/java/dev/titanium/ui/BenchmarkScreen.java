package dev.titanium.ui;

import dev.titanium.core.config.Option;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class BenchmarkScreen extends Screen {
   private static final int PANEL_WIDTH = 300;
   private static final int PADDING = 12;
   private static final int BAR = 14;
   private static final int LINE = 11;
   private static final float GROW_MILLIS = 700.0F;
   private final Score titanium;
   private final Score original;
   private final List<Loss> losses;
   private final long opened = Util.getMillis();
   private int left;
   private int top;
   private int panelHeight;

   public record Score(double fps, double low) {
   }

   public record Loss(Option option, double fps) {
   }

   public BenchmarkScreen(Score titanium, Score original, List<Loss> losses) {
      super(Component.translatable("titanium.result.title"));
      this.titanium = titanium;
      this.original = original;
      this.losses = losses;
   }

   @Override
   protected void init() {
      this.panelHeight = 126 + this.losses.size() * LINE;
      this.left = (this.width - PANEL_WIDTH) / 2;
      this.top = Math.max(2, (this.height - this.panelHeight) / 2);
      TabButton done = new TabButton(CommonComponents.GUI_DONE, true, () -> false, this::onClose);
      done.setRectangle(70, 18, this.left + PANEL_WIDTH - PADDING - 70, this.top + this.panelHeight - 24);
      this.addRenderableWidget(done);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      graphics.fill(0, 0, this.width, this.height, 0x60000000);
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      int right = this.left + PANEL_WIDTH;
      Theme.rounded(graphics, this.left, this.top, right, this.top + this.panelHeight, Theme.PANEL);
      Theme.accentBar(graphics, this.left + 1, this.top, right - 1, this.top + 1, 0.0F, 1.0F);
      int x = this.left + PADDING;
      int y = this.top + 10;
      graphics.text(this.font, this.title, x, y, Theme.MUTED, false);
      double gain = this.original.fps == 0.0 ? 0.0 : (this.titanium.fps / this.original.fps - 1.0) * 100.0;
      String percent = String.format(Locale.ROOT, "%.0f", Math.abs(gain));
      Component verdict = Component.translatable(gain >= 0.0 ? "titanium.result.gain" : "titanium.result.loss", percent);
      graphics.text(this.font, verdict, x, y + 14, gain >= 0.0 ? Theme.GOOD : Theme.HEAVY, false);
      double highest = Math.max(1.0, Math.max(this.titanium.fps, this.original.fps));
      this.extractBar(graphics, x, y + 30, right - PADDING, "titanium.result.titanium", this.titanium, highest, true);
      this.extractBar(graphics, x, y + 30 + BAR + 4, right - PADDING, "titanium.result.original", this.original, highest, false);
      y += 30 + (BAR + 4) * 2 + 4;
      for (Loss loss : this.losses) {
         String value = String.format(Locale.ROOT, "%+.1f FPS", loss.fps);
         graphics.text(this.font, Component.translatable("titanium.option." + loss.option.key), x, y, Theme.MUTED, false);
         graphics.text(this.font, value, right - PADDING - this.font.width(value), y, loss.fps >= 0.0 ? Theme.TEXT : Theme.HEAVY, false);
         y += LINE;
      }
      String saved = SettingRow.fit(this.font, Component.translatable("titanium.result.saved"), PANEL_WIDTH - PADDING * 2 - 78);
      graphics.text(this.font, saved, x, this.top + this.panelHeight - 19, Theme.FAINT, false);
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
   }

   private void extractBar(GuiGraphicsExtractor graphics, int x, int y, int right, String key, Score score, double highest, boolean accented) {
      int start = x + 56;
      float progress = Math.min(1.0F, (Util.getMillis() - this.opened) / GROW_MILLIS);
      progress = 1.0F - (1.0F - progress) * (1.0F - progress);
      int end = start + Math.round((float) (score.fps / highest) * (right - start) * progress);
      graphics.text(this.font, Component.translatable(key), x, y + 3, Theme.TEXT, false);
      Theme.rounded(graphics, start, y, right, y + BAR, Theme.TRACK);
      if (accented) {
         Theme.accentBar(graphics, start, y, end, y + BAR, 0.0F, 0.75F);
      } else {
         graphics.fill(start, y, end, y + BAR, Theme.FAINT);
      }
      String text = String.format(Locale.ROOT, "%.0f FPS, 1%% low %.0f", score.fps, score.low);
      graphics.text(this.font, text, start + 5, y + 3, Theme.TEXT, true);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
