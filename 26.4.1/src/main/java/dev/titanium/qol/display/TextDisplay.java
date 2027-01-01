package dev.titanium.qol.display;

import dev.titanium.qol.Toggle;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class TextDisplay extends OwnDisplay {
   private final Function<Minecraft, List<String>> text;
   private final Supplier<List<String>> example;
   private List<String> lines = List.of();

   TextDisplay(Toggle shown, String id, float x, float y, Function<Minecraft, List<String>> text, Supplier<List<String>> example) {
      super(shown, id, x, y);
      this.text = text;
      this.example = example;
   }

   @Override
   protected boolean measure(boolean sample) {
      this.lines = sample ? this.example.get() : this.minecraft.player == null ? List.of() : this.text.apply(this.minecraft);
      this.width = this.lines.stream().mapToInt(this.font()::width).max().orElse(0);
      this.height = this.lines.size() * LINE - 2;
      return !this.lines.isEmpty();
   }

   @Override
   protected void draw(GuiGraphicsExtractor graphics, boolean sample) {
      int y = 0;
      for (String line : this.lines) {
         line(graphics, this.font(), line, 0, y);
         y += LINE;
      }
   }
}
