package dev.titanium.menus;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.Minecraft;

public final class MenuPaint {
   private MenuPaint() {
   }

   private static boolean inWorld() {
      return Minecraft.getInstance().level != null;
   }

   public static boolean covers(Backdrop back) {
      return back != null && back.covers(inWorld());
   }

   public static void panorama(Screen screen, Backdrop back, GuiGraphicsExtractor graphics) {
      if (back != null) {
         back.draw(graphics, screen.width, screen.height, inWorld());
         graphics.nextStratum();
         if (back.blur && back.kind == Backdrop.Kind.PICTURE && screen instanceof TitleScreen && Minecraft.getInstance().options.getMenuBackgroundBlurriness() >= 1) {
            graphics.blurBeforeThisStratum();
         }
      }
   }

   public static boolean blurs(Backdrop back) {
      return back == null || inWorld() || !back.covers(false) || back.blur;
   }

   public static boolean over(Screen screen, GuiGraphicsExtractor graphics) {
      Backdrop back = Menus.backdrop(screen);
      if (back == null) {
         return false;
      }
      if (inWorld()) {
         back.draw(graphics, screen.width, screen.height, true);
      }
      return true;
   }
}
