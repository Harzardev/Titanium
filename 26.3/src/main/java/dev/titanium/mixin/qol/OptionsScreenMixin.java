package dev.titanium.mixin.qol;

import com.llamalad7.mixinextras.sugar.Local;
import dev.titanium.ui.SettingsScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionsScreen.class)
abstract class OptionsScreenMixin extends Screen {
   private OptionsScreenMixin(Component title) {
      super(title);
   }

   @Inject(
      method = "init",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addToContents(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;"
      ),
      require = 0
   )
   private void titanium$qualityOfLife(CallbackInfo ci, @Local GridLayout.RowHelper rows) {
      rows.addChild(
         Button.builder(Component.translatable("titanium.qol.open"), button -> this.minecraft.gui.setScreen(SettingsScreen.qualityOfLife(this))).width(308).build(), 2
      );
   }
}
