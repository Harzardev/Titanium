package dev.titanium.qol.display;

import dev.titanium.qol.Place;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public abstract class Display {
   public static final float SMALLEST = 0.5F;
   public static final float LARGEST = 3.0F;
   protected static final int LINE = 10;
   private static final int PADDING = 3;
   private static final int BACKDROP = 0x70000000;
   public final String id;
   protected final Minecraft minecraft = Minecraft.getInstance();
   protected final Place.Holder place;

   protected Display(String id, Place place) {
      this.id = id;
      this.place = new Place.Holder("display." + id + ".place", place);
   }

   public final Component title() {
      return Component.translatable("titanium.display." + this.id);
   }

   public abstract boolean isShown();

   public abstract void setShown(boolean shown);

   public abstract boolean canHide();

   public abstract boolean canResize();

   public abstract Box box(int screenWidth, int screenHeight, boolean sample);

   public abstract void moveTo(float left, float top, int screenWidth, int screenHeight);

   public void reset() {
      this.place.reset();
   }

   public void resize(float change) {
      Place old = this.place.get();
      float scale = Math.clamp(Math.round((old.scale() + change) * 20.0F) / 20.0F, SMALLEST, LARGEST);
      this.place.set(new Place(old.x(), old.y(), scale));
   }

   protected final Font font() {
      return this.minecraft.font;
   }

   protected static void line(GuiGraphicsExtractor graphics, Font font, String text, int x, int y) {
      line(graphics, font, text, x, y, QualityOfLife.COLOR.get().argb());
   }

   protected static void line(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
      graphics.text(font, text, x, y, color, true);
   }

   protected static void backdrop(GuiGraphicsExtractor graphics, int width, int height) {
      if (QualityOfLife.BACKGROUND.on()) {
         graphics.fill(-PADDING + 1, -PADDING, width + PADDING - 1, -PADDING + 1, BACKDROP);
         graphics.fill(-PADDING, -PADDING + 1, width + PADDING, height + PADDING - 1, BACKDROP);
         graphics.fill(-PADDING + 1, height + PADDING - 1, width + PADDING - 1, height + PADDING, BACKDROP);
      }
   }

   static int padding() {
      return PADDING;
   }

   public record Box(float left, float top, float width, float height) {
      public float right() {
         return this.left + this.width;
      }

      public float bottom() {
         return this.top + this.height;
      }

      public boolean contains(double x, double y) {
         return x >= this.left && x < this.right() && y >= this.top && y < this.bottom();
      }
   }
}
