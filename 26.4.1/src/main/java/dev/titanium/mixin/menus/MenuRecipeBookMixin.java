package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(RecipeBookComponent.class)
abstract class MenuRecipeBookMixin {
   @WrapOperation(method = "initVisuals", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/recipebook/RecipeBookComponent;setPosition(II)V"))
   private void titanium$place(RecipeBookComponent<?> book, int x, int y, Operation<Void> original) {
      Screen screen = Minecraft.getInstance().gui.screen();
      original.call(book, x + Menus.shiftX(screen), y + Menus.shiftY(screen));
   }
}
