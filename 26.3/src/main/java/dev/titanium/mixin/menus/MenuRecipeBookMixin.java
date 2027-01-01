package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(RecipeBookComponent.class)
abstract class MenuRecipeBookMixin {
   @ModifyReturnValue(method = "getXOrigin", at = @At("RETURN"))
   private int titanium$x(int x) {
      return x + Menus.shiftX(Minecraft.getInstance().gui.screen());
   }

   @ModifyReturnValue(method = "getYOrigin", at = @At("RETURN"))
   private int titanium$y(int y) {
      return y + Menus.shiftY(Minecraft.getInstance().gui.screen());
   }
}
