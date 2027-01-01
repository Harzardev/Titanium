package dev.titanium.intro;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

final class Studio {
   private Studio() {
   }

   static void draw(GuiGraphicsExtractor graphics, float alpha) {
      int color = ARGB.white(Math.clamp(alpha, 0.0F, 1.0F));
      double high = Math.min(graphics.guiWidth() * 0.75, graphics.guiHeight()) * 0.25;
      int half = (int) (high * 2.0), left = (int) (graphics.guiWidth() * 0.5), top = (int) (graphics.guiHeight() * 0.5) - (int) (high * 0.5);
      Identifier logo = LoadingOverlay.MOJANG_STUDIOS_LOGO_LOCATION;
      graphics.blit(RenderPipelines.MOJANG_LOGO, logo, left - half, top, -0.0625F, 0.0F, half, (int) high, 120, 60, 120, 120, color);
      graphics.blit(RenderPipelines.MOJANG_LOGO, logo, left, top, 0.0625F, 60.0F, half, (int) high, 120, 60, 120, 120, color);
   }
}
