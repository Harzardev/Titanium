package dev.titanium.mixin.menus;

import dev.titanium.menus.MenuLook;
import dev.titanium.ui.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Screen.class)
abstract class ScreenMixin {
   @Inject(method = "extractListSeparators(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIIZ)V", at = @At("HEAD"), cancellable = true, require = 0)
   private static void titanium$separators(
      GuiGraphicsExtractor graphics, int left, int top, int bottom, int width, int height, boolean inWorld, CallbackInfo ci
   ) {
      if (MenuLook.isActive()) {
         Theme.accentBar(graphics, left, top - 1, left + width, top, 0.0F, 1.0F);
         graphics.fill(left, bottom, left + width, bottom + 1, Theme.LINE);
         ci.cancel();
      }
   }
}
