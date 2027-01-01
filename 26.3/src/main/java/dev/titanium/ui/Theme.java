package dev.titanium.ui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.InputType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

public final class Theme {
   public static final int PANEL = 0xEB0F1217;
   public static final int SIDEBAR = 0xF50A0C10;
   public static final int ROW = 0x14FFFFFF;
   public static final int ROW_ACTIVE = 0x26FFFFFF;
   public static final int LINE = 0xFF252B35;
   public static final int TRACK = 0xFF38414E;
   public static final int KNOB = 0xFFF3F6FA;
   public static final int TEXT = 0xFFE9EDF3;
   public static final int MUTED = 0xFF8F99A8;
   public static final int FAINT = 0xFF5C6675;
   public static final int GOOD = 0xFF5FD39A;
   public static final int FAIR = 0xFFE8B75A;
   public static final int HEAVY = 0xFFE8705F;
   private static final int[] ANODISED = {0xFF3FA7F5, 0xFF7C6CF2, 0xFFC062D9, 0xFFF09A5B};
   private static final int SEGMENT = 6;

   private Theme() {
   }

   public static int accent(float position) {
      float scaled = Math.clamp(position, 0.0F, 1.0F) * (ANODISED.length - 1);
      int index = Math.min((int) scaled, ANODISED.length - 2);
      return ARGB.srgbLerp(scaled - index, ANODISED[index], ANODISED[index + 1]);
   }

   public static void accentBar(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, float from, float to) {
      int width = right - left;
      for (int x = 0; x < width; x += SEGMENT) {
         float position = from + (to - from) * x / Math.max(1, width);
         graphics.fill(left + x, top, Math.min(right, left + x + SEGMENT), bottom, accent(position));
      }
   }

   public static void rounded(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom, int color) {
      if (right - left < 3 || bottom - top < 3) {
         graphics.fill(left, top, right, bottom, color);
         return;
      }
      graphics.fill(left + 1, top, right - 1, top + 1, color);
      graphics.fill(left, top + 1, right, bottom - 1, color);
      graphics.fill(left + 1, bottom - 1, right - 1, bottom, color);
   }

   static boolean isHighlighted(AbstractWidget widget) {
      InputType input = Minecraft.getInstance().getLastInputType();
      return input.isMouse() ? widget.isHovered() : input.isKeyboard() && widget.isFocused();
   }

   public static void panel(GuiGraphicsExtractor graphics, int left, int top, int right, int bottom) {
      rounded(graphics, left - 1, top - 1, right + 1, bottom + 1, LINE);
      rounded(graphics, left, top, right, bottom, 0xF810141A);
      accentBar(graphics, left + 1, top, right - 1, top + 1, 0.0F, 1.0F);
   }

   public static AbstractWidget button(Component text, BooleanSupplier selected, int x, int y, int width, int height, Runnable action) {
      TabButton button = new TabButton(text, true, selected, action);
      button.setRectangle(width, height, x, y);
      return button;
   }

   public static String fit(Font font, String text, int width) {
      return SettingRow.fit(font, Component.literal(text), width);
   }

   public static void picture(GuiGraphicsExtractor graphics, Identifier picture, int x, int y, int size) {
      graphics.blit(RenderPipelines.GUI_TEXTURED, picture, x, y, 0.0F, 0.0F, size, size, size, size);
   }

   public static double notches(double amount) {
      double sensitivity = Minecraft.getInstance().options.mouseWheelSensitivity().get();
      return sensitivity > 0.0 && sensitivity < 1.0 ? amount / sensitivity : amount;
   }
}
