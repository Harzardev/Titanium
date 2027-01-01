package dev.titanium.qol.display;

import dev.titanium.qol.Place;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class GameDisplay extends Display {
   private static final Place UNMOVED = new Place(0.0F, 0.0F, 1.0F);
   private final Area area;

   interface Area {
      Box find(int screenWidth, int screenHeight);
   }

   GameDisplay(String id, Area area, List<Identifier> elements) {
      super(id, UNMOVED);
      this.area = area;
      this.place.plain(UNMOVED);
      elements.forEach(element -> HudElementRegistry.replaceElement(element, original -> new Moved(original, this)));
   }

   @Override
   public boolean isShown() {
      return true;
   }

   @Override
   public void setShown(boolean shown) {
   }

   @Override
   public boolean canHide() {
      return false;
   }

   @Override
   public boolean canResize() {
      return false;
   }

   private int shiftX(int screenWidth) {
      return Math.round(this.place.get().x() * screenWidth);
   }

   private int shiftY(int screenHeight) {
      return Math.round(this.place.get().y() * screenHeight);
   }

   @Override
   public Box box(int screenWidth, int screenHeight, boolean sample) {
      Box usual = this.area.find(screenWidth, screenHeight);
      return new Box(usual.left() + this.shiftX(screenWidth), usual.top() + this.shiftY(screenHeight), usual.width(), usual.height());
   }

   @Override
   public void moveTo(float left, float top, int screenWidth, int screenHeight) {
      Box usual = this.area.find(screenWidth, screenHeight);
      float x = Math.clamp(left, 0.0F, Math.max(0.0F, screenWidth - usual.width())) - usual.left();
      float y = Math.clamp(top, 0.0F, Math.max(0.0F, screenHeight - usual.height())) - usual.top();
      this.place.set(new Place(x / screenWidth, y / screenHeight, 1.0F));
   }

   private record Moved(HudElement original, GameDisplay display) implements HudElement {
      @Override
      public void update(DeltaTracker delta) {
         this.original.update(delta);
      }

      @Override
      public void extractRenderState(GuiGraphicsExtractor graphics) {
         int x = this.display.shiftX(graphics.guiWidth()), y = this.display.shiftY(graphics.guiHeight());
         if (x == 0 && y == 0) {
            this.original.extractRenderState(graphics);
            return;
         }
         graphics.pose().pushMatrix();
         graphics.pose().translate(x, y);
         this.original.extractRenderState(graphics);
         graphics.pose().popMatrix();
      }
   }
}
