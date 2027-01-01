package dev.titanium.qol.display;

import dev.titanium.qol.Place;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.Toggle;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public abstract class OwnDisplay extends Display {
   private static final int MARGIN = 2;
   public final Toggle shown;
   protected int width;
   protected int height;

   protected OwnDisplay(Toggle shown, String id, float x, float y) {
      super(id, new Place(x, y, 1.0F));
      this.shown = shown;
   }

   protected abstract boolean measure(boolean sample);

   protected abstract void draw(GuiGraphicsExtractor graphics, boolean sample);

   @Override
   public final boolean isShown() {
      return this.shown.on();
   }

   @Override
   public final void setShown(boolean shown) {
      this.shown.set(shown);
   }

   @Override
   public final boolean canHide() {
      return true;
   }

   @Override
   public final boolean canResize() {
      return true;
   }

   @Override
   public final Box box(int screenWidth, int screenHeight, boolean sample) {
      if (!this.measure(false) && !(sample && this.measure(true))) {
         return null;
      }
      Place place = this.place.get();
      float wide = (this.width + padding() * 2) * place.scale(), high = (this.height + padding() * 2) * place.scale();
      return new Box(
         Math.round(MARGIN + place.x() * (screenWidth - MARGIN * 2 - wide)), Math.round(MARGIN + place.y() * (screenHeight - MARGIN * 2 - high)), wide, high
      );
   }

   @Override
   public final void moveTo(float left, float top, int screenWidth, int screenHeight) {
      Box box = this.box(screenWidth, screenHeight, true);
      float x = fraction(left, screenWidth - MARGIN * 2 - box.width()), y = fraction(top, screenHeight - MARGIN * 2 - box.height());
      this.place.set(new Place(x, y, this.place.get().scale()));
   }

   private static float fraction(float edge, float space) {
      return space <= 0.0F ? 0.0F : Math.clamp((edge - MARGIN) / space, 0.0F, 1.0F);
   }

   public final void extract(GuiGraphicsExtractor graphics, boolean sample) {
      Box box = this.box(graphics.guiWidth(), graphics.guiHeight(), sample);
      if (box == null) {
         return;
      }
      boolean real = this.measure(false);
      if (!real) {
         this.measure(true);
      }
      float scale = this.place.get().scale();
      graphics.pose().pushMatrix();
      graphics.pose().translate(box.left() + padding() * scale, box.top() + padding() * scale);
      graphics.pose().scale(scale);
      if (QualityOfLife.BACKGROUND.on() && this.hasBackdrop()) {
         backdrop(graphics, this.width, this.height);
      }
      this.draw(graphics, !real);
      graphics.pose().popMatrix();
   }

   protected boolean hasBackdrop() {
      return true;
   }
}
