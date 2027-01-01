package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SplashRenderer.class)
abstract class MenuSplashMixin {
   @WrapMethod(method = "extractRenderState")
   private void titanium$splash(GuiGraphicsExtractor graphics, int screenWidth, Font font, float alpha, Operation<Void> original) {
      graphics.pose().pushMatrix();
      if (Menus.pushDrawn(graphics, "titanium:splash")) {
         original.call(graphics, screenWidth, font, alpha);
      }
      graphics.pose().popMatrix();
   }
}
