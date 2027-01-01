package dev.titanium.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.qol.display.Display;
import dev.titanium.qol.display.Displays;
import dev.titanium.qol.display.OwnDisplay;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

public final class DisplayEditor extends Screen {
   private static final int PANEL_WIDTH = 216;
   private static final int PANEL_HEIGHT = 78;
   private static final int MARGIN = 2;
   private static final float SNAP = 4.0F;
   private static final float RESIZE = 0.1F;
   private static final int GUIDE = 0xFF5CB8FF;
   private static final int OUTLINE = 0x90FFFFFF;
   private static final int CHOSEN = 0xFF5CB8FF;
   private static final int VEIL = 0xB0101318;
   private final Screen parent;
   private Display chosen;
   private boolean dragging;
   private double grabX;
   private double grabY;
   private float guideX = Float.NaN;
   private float guideY = Float.NaN;

   public DisplayEditor(Screen parent) {
      super(Component.translatable("titanium.displays.move"));
      this.parent = parent;
   }

   @Override
   protected void init() {
      int left = (this.width - PANEL_WIDTH) / 2, top = (this.height - PANEL_HEIGHT) / 2 + PANEL_HEIGHT - 24;
      TabButton reset = new TabButton(Component.translatable("titanium.displays.reset"), true, () -> false, () -> Displays.all().forEach(Display::reset));
      reset.setRectangle(98, 18, left + 6, top);
      TabButton done = new TabButton(CommonComponents.GUI_DONE, true, () -> false, this::onClose);
      done.setRectangle(98, 18, left + PANEL_WIDTH - 104, top);
      this.addRenderableWidget(reset);
      this.addRenderableWidget(done);
   }

   private Display at(double x, double y) {
      List<Display> all = Displays.all();
      for (int i = 0; i < all.size(); i++) {
         Display display = all.get(i);
         Display.Box box = display.box(this.width, this.height, true);
         if (box != null && box.contains(x, y)) {
            return display;
         }
      }
      return null;
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      if (this.minecraft.level == null) {
         super.extractBackground(graphics, mouseX, mouseY, partialTick);
      }
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
      this.extractPanel(graphics);
      super.extractRenderState(graphics, mouseX, mouseY, partialTick);
      graphics.nextStratum();
      Display pointed = this.dragging ? this.chosen : this.at(mouseX, mouseY);
      for (Display display : Displays.all().reversed()) {
         Display.Box box = display.box(this.width, this.height, true);
         if (box == null) {
            continue;
         }
         int left = Math.round(box.left()), top = Math.round(box.top()), right = Math.round(box.right()), bottom = Math.round(box.bottom());
         if (display instanceof OwnDisplay own) {
            own.extract(graphics, true);
            if (!display.isShown()) {
               graphics.nextStratum();
               graphics.fill(left, top, right, bottom, VEIL);
            }
         } else if (display != pointed && !display.id.equals("hotbar")) {
            String name = SettingRow.fit(this.font, display.title(), right - left - 6);
            graphics.text(this.font, name, left + (right - left - this.font.width(name)) / 2, top + 3, OUTLINE, true);
         }
         graphics.outline(left, top, right - left, bottom - top, display == pointed || display == this.chosen ? CHOSEN : OUTLINE);
      }
      graphics.nextStratum();
      if (!Float.isNaN(this.guideX)) {
         graphics.fill(Math.round(this.guideX), 0, Math.round(this.guideX) + 1, this.height, GUIDE);
      }
      if (!Float.isNaN(this.guideY)) {
         graphics.fill(0, Math.round(this.guideY), this.width, Math.round(this.guideY) + 1, GUIDE);
      }
      if (pointed != null) {
         this.extractLabel(graphics, pointed);
      }
   }

   private void extractPanel(GuiGraphicsExtractor graphics) {
      int left = (this.width - PANEL_WIDTH) / 2, top = (this.height - PANEL_HEIGHT) / 2;
      Theme.rounded(graphics, left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, Theme.PANEL);
      Theme.accentBar(graphics, left + 1, top, left + PANEL_WIDTH - 1, top + 1, 0.0F, 1.0F);
      graphics.text(this.font, this.title, left + 7, top + 7, Theme.TEXT, false);
      int y = top + 19;
      for (FormattedCharSequence line : this.font.split(Component.translatable("titanium.displays.help"), PANEL_WIDTH - 14)) {
         graphics.text(this.font, line, left + 7, y, Theme.MUTED, false);
         y += 10;
      }
   }

   private void extractLabel(GuiGraphicsExtractor graphics, Display display) {
      Display.Box box = display.box(this.width, this.height, true);
      if (box == null) {
         return;
      }
      String text = display.title().getString() + (display.isShown() ? "" : " (" + CommonComponents.OPTION_OFF.getString() + ")");
      int size = this.font.width(text) + 8;
      int left = Math.clamp(Math.round(box.left() + (box.width() - size) / 2.0F), 0, Math.max(0, this.width - size));
      int top = box.top() >= 15.0F ? Math.round(box.top()) - 15 : Math.round(box.bottom()) + 2;
      Theme.rounded(graphics, left, top, left + size, top + 13, Theme.PANEL);
      graphics.text(this.font, text, left + 4, top + 3, Theme.TEXT, false);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      Display display = this.at(event.x(), event.y());
      if (display == null) {
         this.chosen = null;
         return super.mouseClicked(event, doubleClick);
      }
      this.chosen = display;
      this.setFocused(null);
      if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
         if (display.canHide()) {
            display.setShown(!display.isShown());
         }
         return true;
      }
      Display.Box box = display.box(this.width, this.height, true);
      this.dragging = event.button() == InputConstants.MOUSE_BUTTON_LEFT;
      this.grabX = event.x() - box.left();
      this.grabY = event.y() - box.top();
      return true;
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (!this.dragging || this.chosen == null) {
         return super.mouseDragged(event, dx, dy);
      }
      Display.Box box = this.chosen.box(this.width, this.height, true);
      float left = (float) (event.x() - this.grabX), top = (float) (event.y() - this.grabY);
      this.guideX = Float.NaN;
      this.guideY = Float.NaN;
      if (!event.hasShiftDown()) {
         left = this.snap(left, box.width(), this.width, true);
         top = this.snap(top, box.height(), this.height, false);
      }
      this.chosen.moveTo(left, top, this.width, this.height);
      return true;
   }

   private float snap(float start, float size, int space, boolean sideways) {
      float best = SNAP, result = start, guide = Float.NaN;
      float middle = (space - size) / 2.0F;
      if (Math.abs(start - middle) < best) {
         best = Math.abs(start - middle);
         result = middle;
         guide = space / 2.0F;
      }
      for (float edge : new float[]{MARGIN, space - MARGIN - size}) {
         if (Math.abs(start - edge) < best) {
            best = Math.abs(start - edge);
            result = edge;
            guide = Float.NaN;
         }
      }
      for (Display other : Displays.all()) {
         Display.Box box = other == this.chosen || !other.isShown() ? null : other.box(this.width, this.height, true);
         if (box == null) {
            continue;
         }
         float low = sideways ? box.left() : box.top(), high = sideways ? box.right() : box.bottom();
         float[] starts = {low, high - size, high + MARGIN, low - MARGIN - size};
         float[] guides = {low, high, high, low};
         for (int i = 0; i < starts.length; i++) {
            if (Math.abs(start - starts[i]) < best) {
               best = Math.abs(start - starts[i]);
               result = starts[i];
               guide = guides[i];
            }
         }
      }
      if (sideways) {
         this.guideX = guide;
      } else {
         this.guideY = guide;
      }
      return result;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      this.dragging = false;
      this.guideX = Float.NaN;
      this.guideY = Float.NaN;
      return super.mouseReleased(event);
   }

   @Override
   public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
      Display display = this.at(x, y);
      if (display == null || !display.canResize() || scrollY == 0.0) {
         return false;
      }
      display.resize(scrollY > 0.0 ? RESIZE : -RESIZE);
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (this.chosen == null || !(event.isLeft() || event.isRight() || event.isUp() || event.isDown())) {
         return super.keyPressed(event);
      }
      Display.Box box = this.chosen.box(this.width, this.height, true);
      int step = event.hasShiftDown() ? 10 : 1;
      float x = event.isLeft() ? -step : event.isRight() ? step : 0, y = event.isUp() ? -step : event.isDown() ? step : 0;
      this.chosen.moveTo(box.left() + x, box.top() + y, this.width, this.height);
      return true;
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      QualityOfLife.save();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
