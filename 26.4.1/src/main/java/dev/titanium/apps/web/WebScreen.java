package dev.titanium.apps.web;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.mojang.blaze3d.platform.InputConstants;
import dev.titanium.apps.Apps;
import dev.titanium.bench.Benchmark;
import dev.titanium.qol.QualityOfLife;
import dev.titanium.ui.Plain;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class WebScreen extends Plain {
   private static final double WHEEL_STEP = 100.0;
   private static final long DOUBLE_CLICK = 400L;
   private final Screen parent;
   private Drag drag = Drag.NONE;
   private double grabX;
   private double grabY;
   private int held;
   private int clicks;
   private long clickedAt;
   private double clickX;
   private double clickY;

   private enum Drag {
      NONE,
      WINDOW,
      SIZE,
      PAGE
   }

   private WebScreen(Screen parent) {
      super(Component.literal(WebWindow.current().name));
      this.parent = parent;
   }

   public static void toggle(Minecraft minecraft) {
      if (minecraft.gui.screen() instanceof WebScreen screen) {
         screen.onClose();
      } else if (Benchmark.isActive()) {
         minecraft.player.sendOverlayMessage(Component.translatable("titanium.benchmark.running"));
      } else if (Web.isOn()) {
         minecraft.gui.setScreen(new WebScreen(minecraft.gui.screen()));
      } else if (minecraft.player != null && QualityOfLife.EXTRAS.on()) {
         minecraft.player.sendOverlayMessage(Web.isPossible() ? Component.translatable("titanium.discord.turned_off") : Web.impossible());
      }
   }

   @Override
   protected int shade() {
      return 0;
   }

   @Override
   protected void init() {
      WebWindow.setOpen(true);
      this.look(WebWindow.current());
      this.minecraft.onTextInputFocusChange(this, true);
   }

   private void look(Page page) {
      WebWindow.choose(page);
      if (page == Page.YOUTUBE) {
         Videos.opened();
      }
      WebWindow.wake(page, Engine.ACTIVE);
   }

   private static void leave(Page page) {
      if (page == Page.YOUTUBE) {
         Videos.left();
      } else {
         Web.hide(page);
         if (QualityOfLife.DISCORD_HIDDEN.is(QualityOfLife.DiscordHidden.CLOSE)) {
            Web.close(page);
         }
      }
   }

   private void change(Page page) {
      if (page != WebWindow.current()) {
         this.letGo();
         leave(WebWindow.current());
         this.look(page);
      }
   }

   private void letGo() {
      if (this.drag == Drag.PAGE && this.canType()) {
         Web.engine().press(WebWindow.current(), -1.0, -1.0, this.held, false, 1, 0);
      }
      this.drag = Drag.NONE;
   }

   @Override
   public void tick() {
      Page page = WebWindow.current();
      if (!Web.isOpen(page) && (page.state == Page.State.OFF || page.state == Page.State.SLEEPING)) {
         this.look(page);
      }
   }

   private WebWindow.Area area() {
      return WebWindow.area(this.width, this.height);
   }

   @Override
   protected void paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      WebWindow.extract(graphics, mouseX, mouseY);
      if (this.canType() && this.drag != Drag.WINDOW && this.drag != Drag.SIZE && WebWindow.page(this.area()).contains(mouseX, mouseY)) {
         CursorType cursor = switch (WebWindow.current().cursor) {
            case 1 -> CursorTypes.CROSSHAIR;
            case 2, 41, 42 -> CursorTypes.POINTING_HAND;
            case 3, 30 -> CursorTypes.IBEAM;
            case 6, 13, 15, 18 -> CursorTypes.RESIZE_EW;
            case 7, 10, 14, 19 -> CursorTypes.RESIZE_NS;
            case 8, 9, 11, 12, 16, 17, 29 -> CursorTypes.RESIZE_ALL;
            case 35, 38 -> CursorTypes.NOT_ALLOWED;
            default -> null;
         };
         if (cursor != null) {
            graphics.requestCursor(cursor);
         }
      }
   }

   private boolean canType() {
      return Web.isUsable(WebWindow.current());
   }

   private int keys() {
      return (this.minecraft.hasShiftDown() ? Engine.SHIFT : 0) | (this.minecraft.hasControlDown() ? Engine.CONTROL : 0) | (this.minecraft.hasAltDown() ? Engine.ALT : 0);
   }

   private double pageX(double x) {
      return (x - WebWindow.page(this.area()).left()) * WebWindow.pixels() / WebWindow.zoom();
   }

   private double pageY(double y) {
      return (y - WebWindow.page(this.area()).top()) * WebWindow.pixels() / WebWindow.zoom();
   }

   @Override
   public void mouseMoved(double x, double y) {
      if (this.canType() && this.drag == Drag.NONE && WebWindow.page(this.area()).contains(x, y)) {
         Web.engine().move(WebWindow.current(), this.pageX(x), this.pageY(y), this.keys());
      }
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      WebWindow.Area window = this.area(), page = WebWindow.page(window);
      double x = event.x(), y = event.y();
      if (!window.contains(x, y)) {
         this.onClose();
         return true;
      }
      for (int i = 0; i < 3; i++) {
         if (WebWindow.button(window, i).contains(x, y)) {
            Apps.click();
            switch (i) {
               case 0 -> {
                  Web.close(WebWindow.current());
                  this.onClose();
               }
               case 1 -> this.onClose();
               default -> {
                  if (this.canType()) {
                     Web.engine().home(WebWindow.current());
                  } else {
                     this.again();
                  }
               }
            }
            return true;
         }
      }
      Page chosen = WebWindow.tabAt(window, x, y);
      if (chosen != null && chosen != WebWindow.current()) {
         Apps.click();
         this.change(chosen);
         return true;
      }
      if (x >= window.right() - 8 && y >= window.bottom() - 8) {
         this.drag = Drag.SIZE;
         this.grabX = window.right() - x;
         this.grabY = window.bottom() - y;
         return true;
      }
      if (y < page.top()) {
         this.drag = Drag.WINDOW;
         this.grabX = x - window.left();
         this.grabY = y - window.top();
         return true;
      }
      if (WebWindow.current().state == Page.State.FAILED && WebWindow.retryButton(page).contains(x, y)) {
         Apps.click();
         this.again();
         return true;
      }
      if (this.canType() && page.contains(x, y) && event.button() <= 2) {
         long now = System.currentTimeMillis();
         boolean again = now - this.clickedAt < DOUBLE_CLICK && Math.abs(x - this.clickX) < 3.0 && Math.abs(y - this.clickY) < 3.0;
         this.clicks = again ? Math.min(3, this.clicks + 1) : 1;
         this.clickedAt = now;
         this.clickX = x;
         this.clickY = y;
         this.drag = Drag.PAGE;
         this.held = button(event);
         Web.engine().press(WebWindow.current(), this.pageX(x), this.pageY(y), button(event), true, this.clicks, this.keys());
      }
      return true;
   }

   private static int button(MouseButtonEvent event) {
      return event.button() == InputConstants.MOUSE_BUTTON_RIGHT ? 2 : event.button() == InputConstants.MOUSE_BUTTON_LEFT ? 0 : 1;
   }

   private void again() {
      Web.retry(WebWindow.current());
      this.look(WebWindow.current());
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      WebWindow.Area window = this.area();
      switch (this.drag) {
         case WINDOW -> WebWindow.move(
            Math.clamp((int) (event.x() - this.grabX), 0, this.width - window.width()), Math.clamp((int) (event.y() - this.grabY), 0, this.height - window.height()),
            this.width, this.height
         );
         case SIZE -> WebWindow.stretch(
            Math.min(this.width - window.left(), (int) (event.x() + this.grabX) - window.left()),
            Math.min(this.height - window.top(), (int) (event.y() + this.grabY) - window.top()), this.width, this.height
         );
         case PAGE -> {
            if (this.canType()) {
               Web.engine().move(WebWindow.current(), this.pageX(event.x()), this.pageY(event.y()), this.keys());
            }
         }
         case NONE -> {
         }
      }
      return true;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent event) {
      if (this.drag == Drag.PAGE && this.canType()) {
         Web.engine().press(WebWindow.current(), this.pageX(event.x()), this.pageY(event.y()), button(event), false, this.clicks, this.keys());
      }
      if (this.drag == Drag.SIZE) {
         WebWindow.wake(WebWindow.current(), Engine.ACTIVE);
      }
      this.drag = Drag.NONE;
      return true;
   }

   @Override
   public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
      if (this.canType() && WebWindow.page(this.area()).contains(x, y)) {
         double sensitivity = this.minecraft.options.mouseWheelSensitivity().get(), usual = sensitivity > 0.0 && sensitivity < 1.0 ? 1.0 / sensitivity : 1.0;
         Web.engine().wheel(WebWindow.current(), this.pageX(x), this.pageY(y), scrollX * usual * WHEEL_STEP, scrollY * usual * WHEEL_STEP, this.keys());
      }
      return true;
   }

   @Override
   public boolean keyPressed(KeyEvent event) {
      if (event.isEscape() || Apps.isDiscordKey(event)) {
         this.onClose();
         return true;
      }
      if (Apps.isVideoKey(event)) {
         Videos.playOrPause(this.minecraft);
         return true;
      }
      if (!this.canType()) {
         return true;
      }
      Engine engine = Web.engine();
      Page page = WebWindow.current();
      boolean control = event.hasControlDown(), shift = event.hasShiftDown(), alt = event.hasAltDown();
      int keys = (shift ? Engine.SHIFT : 0) | (control ? Engine.CONTROL : 0) | (alt ? Engine.ALT : 0), special = Keys.special(event.key()), letter = Keys.letter(event.key());
      if (special != 0) {
         engine.stroke(page, special, keys);
      } else if (control && !alt) {
         if (event.isPaste()) {
            engine.paste(page, this.minecraft.keyboardHandler.getClipboard());
         } else if (event.isCopy()) {
            engine.edit(page, "copy");
         } else if (event.isCut()) {
            engine.edit(page, "cut");
         } else if (event.isSelectAll()) {
            engine.edit(page, "all");
         } else if (letter == 'Z' || letter == 'Y') {
            engine.edit(page, shift || letter == 'Y' ? "redo" : "undo");
         } else if (letter != 0) {
            engine.stroke(page, letter, keys);
         }
      }
      return true;
   }

   @Override
   public boolean charTyped(CharacterEvent event) {
      if (this.canType()) {
         Web.engine().type(WebWindow.current(), event.codepointAsString());
      }
      return true;
   }

   @Override
   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   @Override
   public void removed() {
      this.letGo();
      this.minecraft.onTextInputFocusChange(this, false);
      WebWindow.setOpen(false);
      leave(WebWindow.current());
      QualityOfLife.save();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
