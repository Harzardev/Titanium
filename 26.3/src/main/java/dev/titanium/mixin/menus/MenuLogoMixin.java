package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.titanium.intro.Intro;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.components.LogoRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LogoRenderer.class)
abstract class MenuLogoMixin {
   @WrapMethod(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IFI)V")
   private void titanium$logo(GuiGraphicsExtractor graphics, int width, float alpha, int heightOffset, Operation<Void> original) {
      graphics.pose().pushMatrix();
      if (Menus.pushDrawn(graphics, "titanium:logo")) {
         original.call(graphics, width, Intro.logo(alpha), heightOffset);
      }
      graphics.pose().popMatrix();
   }
}
