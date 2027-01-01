package dev.titanium.apps.web;

import dev.titanium.qol.QualityOfLife;
import dev.titanium.ui.Painted;
import dev.titanium.ui.Quads;
import dev.titanium.ui.Theme;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class WebWindow {
   static final int BAR = 18;
   static final int EDGE = 3;
   static final int SIDE = 20;
   private static final int SMALLEST_WIDTH = 210;
   private static final int SMALLEST_HEIGHT = 110;
   private static final float MILLIS = 260.0F;
   private static final long NOTE_SHOWN = 5000L;
   private static final int YOUTUBE_DARK = 0x0F0F0F;
   private static final Identifier ICON = Identifier.fromNamespaceAndPath("titanium", "textures/intro/block_side.png");
   private static final Quads QUADS = new Quads();
   private static Page current = Page.DISCORD;
   private static Component note;
   private static long noteUntil;
   private static boolean open;
   private static long changed;

   private WebWindow() {
   }

   static Page current() {
      if (!current.isOn()) {
         for (Page page : Page.ALL) {
            current = page.isOn() ? page : current;
         }
      }
      return current;
   }

   static void choose(Page page) {
      current = page;
   }

   static void tell(Component text) {
      note = text;
      noteUntil = Util.getMillis() + NOTE_SHOWN;
   }

   private static List<Page> shown() {
      return Page.ALL.stream().filter(Page::isOn).toList();
   }

   record Area(int left, int top, int width, int height) {
      int right() {
         return this.left + this.width;
      }

      int bottom() {
         return this.top + this.height;
      }

      boolean contains(double x, double y) {
         return x >= this.left && x < this.right() && y >= this.top && y < this.bottom();
      }
   }

   static Area area(int width, int height) {
      int wide = Math.clamp(width * QualityOfLife.DISCORD_WIDTH.get() / 1000, Math.min(SMALLEST_WIDTH, width), width);
      int high = Math.clamp(height * QualityOfLife.DISCORD_HEIGHT.get() / 1000, Math.min(SMALLEST_HEIGHT, height), height);
      int left = Math.clamp(width * QualityOfLife.DISCORD_LEFT.get() / 1000, 0, width - wide);
      int top = Math.clamp(height * QualityOfLife.DISCORD_TOP.get() / 1000, 0, height - high);
      return new Area(left, top, wide, high);
   }

   static void move(int left, int top, int width, int height) {
      QualityOfLife.DISCORD_LEFT.set(part(left, width, 0));
      QualityOfLife.DISCORD_TOP.set(part(top, height, 0));
   }

   static void stretch(int wide, int high, int width, int height) {
      QualityOfLife.DISCORD_WIDTH.set(part(wide, width, 200));
      QualityOfLife.DISCORD_HEIGHT.set(part(high, height, 200));
   }

   private static int part(int length, int whole, int least) {
      return Math.clamp((int) Math.ceil(length * 1000.0 / Math.max(1, whole)), least, 1000);
   }

   static Area page(Area window) {
      return new Area(window.left + EDGE, window.top + BAR, window.width - EDGE * 2, window.height - BAR - EDGE);
   }

   static Area side(int width, int height) {
      return new Area(width - SIDE, Math.clamp(height * QualityOfLife.DISCORD_TAB.get() / 1000, 0, height - SIDE), SIDE, SIDE);
   }

   private static String label(Page page) {
      return page == Page.DISCORD && Web.unread() > 0 ? page.name + " (" + Web.unread() + ")" : page.name;
   }

   static Area tab(Area window, Page page) {
      Font font = Minecraft.getInstance().font;
      int left = window.left + 2;
      for (Page other : shown()) {
         int wide = font.width(label(other)) + 24;
         if (other == page) {
            return new Area(left, window.top + 2, wide, BAR - 2);
         }
         left += wide + 2;
      }
      return new Area(window.left, window.top, 0, 0);
   }

   static Page tabAt(Area window, double x, double y) {
      for (Page page : shown()) {
         if (tab(window, page).contains(x, y)) {
            return page;
         }
      }
      return null;
   }

   static double pixels() {
      return Minecraft.getInstance().getWindow().getGuiScale();
   }

   static double zoom() {
      return QualityOfLife.DISCORD_ZOOM.get() / 100.0;
   }

   static void wake(Page page, int visible) {
      var window = Minecraft.getInstance().getWindow();
      Area area = page(area(window.getGuiScaledWidth(), window.getGuiScaledHeight()));
      double scale = pixels() / zoom();
      Web.wake(page, Math.max(64, (int) Math.round(area.width * scale)), Math.max(64, (int) Math.round(area.height * scale)), zoom(), visible, Engine.SMOOTH);
   }

   static void setOpen(boolean value) {
      if (open != value) {
         long now = Util.getMillis();
         float before = progress();
         open = value;
         changed = now - (long) ((value ? before : 1.0F - before) * MILLIS);
      }
   }

   static boolean isOpen() {
      return open;
   }

   static float progress() {
      float part = Math.min(1.0F, (Util.getMillis() - changed) / MILLIS);
      return open ? part : 1.0F - part;
   }

   private static float ease(float value) {
      float t = Math.clamp(value, 0.0F, 1.0F);
      return t * t * (3.0F - 2.0F * t);
   }

   public static void extractClosing(GuiGraphicsExtractor graphics) {
      if (!open && progress() > 0.0F) {
         extract(graphics, -1, -1);
      }
   }

   static void extract(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      int width = graphics.guiWidth(), height = graphics.guiHeight();
      Area window = area(width, height), side = side(width, height);
      float progress = progress();
      if (open || !Videos.isSmall() || current() != Page.YOUTUBE) {
         current().update();
      }
      graphics.nextStratum();
      if (progress >= 1.0F) {
         frame(graphics, window, mouseX, mouseY, 0.0F);
         return;
      }
      float wide = 0.06F + 0.94F * ease(progress * 1.7F), high = 0.03F + 0.97F * ease((progress - 0.35F) / 0.65F), way = ease(progress * 1.25F);
      float fromX = side.left + SIDE / 2.0F, fromY = side.top + SIDE / 2.0F, toX = window.left + window.width / 2.0F, toY = window.top + window.height / 2.0F;
      graphics.pose().pushMatrix();
      graphics.pose().translate(fromX + (toX - fromX) * way, fromY + (toY - fromY) * way);
      graphics.pose().scale(wide, high);
      graphics.pose().translate(-toX, -toY);
      frame(graphics, window, -1, -1, 1.0F - ease(progress));
      graphics.pose().popMatrix();
   }

   private static void frame(GuiGraphicsExtractor graphics, Area window, int mouseX, int mouseY, float folded) {
      Font font = Minecraft.getInstance().font;
      Page shown = current();
      int left = window.left, top = window.top, right = window.right(), bottom = window.bottom();
      int alpha = 255 - 255 * QualityOfLife.DISCORD_SEE_THROUGH.get() / 100;
      Theme.rounded(graphics, left - 1, top - 1, right + 1, bottom + 1, alpha << 24 | Theme.LINE & 0xFFFFFF);
      Theme.rounded(graphics, left, top, right, top + BAR, Math.max(alpha, 160) << 24 | 0x12161C);
      Theme.accentBar(graphics, left + 1, top, right - 1, top + 1, 0.0F, 1.0F);
      graphics.fill(left, top + BAR, left + EDGE, bottom, alpha << 24 | 0x12161C);
      graphics.fill(right - EDGE, top + BAR, right, bottom, alpha << 24 | 0x12161C);
      graphics.fill(left + EDGE, bottom - EDGE, right - EDGE, bottom, alpha << 24 | 0x12161C);
      tabs(graphics, font, window, mouseX, mouseY);
      buttons(graphics, window, mouseX, mouseY);
      Area page = page(window);
      Painted picture = shown.picture;
      if (shown.isRunning()) {
         QUADS.box(page.left, page.top, page.right(), page.bottom(), 0.0F, 0.0F, 1.0F, 1.0F, alpha << 24 | 0xFFFFFF);
         QUADS.draw(graphics, picture.setup());
      } else {
         graphics.fill(page.left, page.top, page.right(), page.bottom(), alpha << 24 | (shown == Page.YOUTUBE ? YOUTUBE_DARK : 0x0D1015));
         if (open || shown.state != Page.State.OFF) {
            status(graphics, font, shown, page, mouseX, mouseY);
         }
      }
      if (note != null && Util.getMillis() < noteUntil) {
         String text = Theme.fit(font, note.getString(), page.width - 20);
         int wide = font.width(text) + 14, start = page.left + (page.width - wide) / 2;
         Theme.rounded(graphics, start, page.bottom() - 24, start + wide, page.bottom() - 7, 0xF0101419);
         Theme.accentBar(graphics, start + 1, page.bottom() - 24, start + wide - 1, page.bottom() - 23, 0.0F, 1.0F);
         graphics.text(font, text, start + 7, page.bottom() - 19, Theme.TEXT, false);
      }
      for (int i = 0; i < 3; i++) {
         graphics.fill(right - 3 - i * 2, bottom - 2, right - 2 - i * 2, bottom - 1, Theme.MUTED);
         graphics.fill(right - 2, bottom - 3 - i * 2, right - 1, bottom - 2 - i * 2, Theme.MUTED);
      }
      if (folded > 0.01F) {
         for (int i = 0; i < 6; i++) {
            float shade = (i % 2 == 0 ? 0.75F : 0.25F) * folded;
            graphics.fill(left + window.width * i / 6, top, left + window.width * (i + 1) / 6, bottom, Math.round(shade * 255.0F) << 24);
         }
      }
   }

   static void icon(GuiGraphicsExtractor graphics, Page page, int x, int y, int size) {
      if (page == Page.YOUTUBE) {
         SmallPlayer.icon(graphics, x, y, size);
      } else {
         Theme.picture(graphics, ICON, x, y, size);
      }
   }

   private static void tabs(GuiGraphicsExtractor graphics, Font font, Area window, int mouseX, int mouseY) {
      List<Page> all = shown();
      for (Page page : all) {
         Area tab = tab(window, page);
         boolean chosen = page == current(), over = tab.contains(mouseX, mouseY);
         if (all.size() > 1 && (chosen || over)) {
            Theme.rounded(graphics, tab.left, tab.top, tab.right(), tab.bottom(), chosen ? 0x30FFFFFF : 0x18FFFFFF);
         }
         icon(graphics, page, tab.left + 4, tab.top + 2, 12);
         graphics.text(font, label(page), tab.left + 20, tab.top + 4, chosen || over ? Theme.TEXT : Theme.MUTED, false);
      }
   }

   static Area button(Area window, int index) {
      return new Area(window.right() - 4 - (index + 1) * 14, window.top + 3, 12, 12);
   }

   private static void buttons(GuiGraphicsExtractor graphics, Area window, int mouseX, int mouseY) {
      for (int i = 0; i < 3; i++) {
         Area button = button(window, i);
         boolean over = button.contains(mouseX, mouseY);
         Theme.rounded(graphics, button.left, button.top, button.right(), button.bottom(), over ? Theme.TRACK : 0x30FFFFFF);
         int color = over ? i == 0 ? Theme.HEAVY : Theme.TEXT : Theme.MUTED, x = button.left, y = button.top;
         switch (i) {
            case 0 -> {
               for (int step = 0; step < 6; step++) {
                  graphics.fill(x + 3 + step, y + 3 + step, x + 4 + step, y + 4 + step, color);
                  graphics.fill(x + 8 - step, y + 3 + step, x + 9 - step, y + 4 + step, color);
               }
            }
            case 1 -> graphics.fill(x + 3, y + 8, x + 9, y + 9, color);
            default -> {
               graphics.fill(x + 4, y + 3, x + 8, y + 4, color);
               graphics.fill(x + 3, y + 4, x + 4, y + 8, color);
               graphics.fill(x + 4, y + 8, x + 8, y + 9, color);
               graphics.fill(x + 8, y + 6, x + 9, y + 8, color);
               graphics.fill(x + 7, y + 5, x + 10, y + 6, color);
            }
         }
      }
   }

   static Area retryButton(Area page) {
      return new Area(page.left + page.width / 2 - 55, page.top + page.height / 2 + 14, 110, 18);
   }

   private static void status(GuiGraphicsExtractor graphics, Font font, Page shown, Area page, int mouseX, int mouseY) {
      int middle = page.left + page.width / 2, y = page.top + page.height / 2 - 22;
      int unpacked = Web.unpacked();
      Page.State state = shown.state;
      Component text = switch (state) {
         case FAILED -> Component.translatable("titanium.web.failed", shown.name);
         default -> unpacked < 0 ? Component.translatable("titanium.web.starting", shown.name) : Component.translatable("titanium.discord.unpacking", unpacked);
      };
      icon(graphics, shown, middle - 12, y - 28, 24);
      String line = Theme.fit(font, text.getString(), page.width - 10);
      graphics.text(font, line, middle - font.width(line) / 2, y, Theme.TEXT, false);
      if (state == Page.State.FAILED) {
         String reason = Theme.fit(font, shown.problem, page.width - 10);
         graphics.text(font, reason, middle - font.width(reason) / 2, y + 13, Theme.MUTED, false);
         Area button = retryButton(page);
         button(graphics, font, button, Component.translatable("titanium.discord.retry"), button.contains(mouseX, mouseY));
      } else {
         int length = 90, start = middle - length / 2;
         if (unpacked >= 0) {
            graphics.fill(start, y + 16, start + length, y + 18, Theme.TRACK);
            Theme.accentBar(graphics, start, y + 16, start + length * unpacked / 100, y + 18, 0.0F, 1.0F);
            return;
         }
         float at = (Util.getMillis() % 1400L) / 1400.0F;
         graphics.fill(start, y + 16, start + length, y + 18, Theme.TRACK);
         int from = Math.max(start, Math.round(start + (at * 1.4F - 0.4F) * length)), to = Math.min(start + length, Math.round(start + at * 1.4F * length));
         if (to > from) {
            Theme.accentBar(graphics, from, y + 16, to, y + 18, 0.0F, 1.0F);
         }
      }
   }

   private static void button(GuiGraphicsExtractor graphics, Font font, Area area, Component text, boolean over) {
      Theme.rounded(graphics, area.left, area.top, area.right(), area.bottom(), Theme.TRACK);
      if (over) {
         Theme.accentBar(graphics, area.left + 1, area.top + 1, area.right() - 1, area.bottom() - 1, 0.0F, 0.7F);
      }
      String line = Theme.fit(font, text.getString(), area.width - 6);
      graphics.text(font, line, area.left + (area.width - font.width(line)) / 2, area.top + (area.height - 8) / 2, Theme.TEXT, false);
   }

   public static void extractSide(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
      if (!Web.isOn() || Web.isBlocked() || !QualityOfLife.DISCORD_BUTTON.on() || open) {
         return;
      }
      Area side = side(graphics.guiWidth(), graphics.guiHeight());
      boolean over = side.contains(mouseX, mouseY);
      graphics.nextStratum();
      int left = over ? side.left : side.left + 4;
      Theme.rounded(graphics, left - 1, side.top - 1, side.right() + 2, side.bottom() + 1, Theme.LINE);
      Theme.rounded(graphics, left, side.top, side.right() + 2, side.bottom(), over ? 0xF0232A34 : 0xC0101419);
      for (int y = 1; y < SIDE - 1; y++) {
         graphics.fill(left, side.top + y, left + 1, side.top + y + 1, Theme.accent(y / (float) SIDE));
      }
      icon(graphics, Page.DISCORD.isOn() ? Page.DISCORD : Page.YOUTUBE, left + 3, side.top + 4, 12);
      if (Web.unread() > 0) {
         Font font = Minecraft.getInstance().font;
         String count = Integer.toString(Web.unread());
         int size = font.width(count) + 4;
         Theme.rounded(graphics, left - size / 2, side.top - 3, left + size / 2 + 1, side.top + 7, Theme.HEAVY);
         graphics.text(font, count, left - size / 2 + 2, side.top - 2, Theme.TEXT, false);
      }
   }

   public static boolean isOnSide(double x, double y, int width, int height) {
      return Web.isOn() && !Web.isBlocked() && QualityOfLife.DISCORD_BUTTON.on() && !open && side(width, height).contains(x, y);
   }
}
