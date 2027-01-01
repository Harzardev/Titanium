package dev.titanium.mixin.menus;

import dev.titanium.menus.MenuLook;
import dev.titanium.ui.Theme;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TutorialToast.class)
abstract class TutorialToastMixin {
   @ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -16777216), require = 0)
   private int titanium$text(int color) {
      return MenuLook.lighter(color, Theme.TEXT);
   }
}
