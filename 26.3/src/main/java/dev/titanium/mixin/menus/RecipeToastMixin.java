package dev.titanium.mixin.menus;

import dev.titanium.menus.MenuLook;
import dev.titanium.ui.Theme;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(RecipeToast.class)
abstract class RecipeToastMixin {
   @ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -16777216), require = 0)
   private int titanium$text(int color) {
      return MenuLook.lighter(color, Theme.TEXT);
   }

   @ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = -11534256), require = 0)
   private int titanium$title(int color) {
      return MenuLook.lighter(color, Theme.accent(0.45F));
   }
}
