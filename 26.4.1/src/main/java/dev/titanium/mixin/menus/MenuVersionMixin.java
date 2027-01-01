package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TitleScreen.class)
abstract class MenuVersionMixin {
   @WrapOperation(
      method = "extractRenderState",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V")
   )
   private void titanium$version(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color, Operation<Void> original) {
      graphics.pose().pushMatrix();
      if (Menus.pushDrawn(graphics, "titanium:version")) {
         original.call(graphics, font, text, x, y, color);
      }
      graphics.pose().popMatrix();
   }
}
