package dev.titanium.mixin.ui;

import dev.titanium.core.TitaniumCore;
import dev.titanium.ui.SettingsScreen;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Gui.class)
abstract class GuiMixin {
   @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true, require = 0)
   private Screen titanium$settings(Screen screen) {
      return TitaniumCore.SODIUM ? screen : SettingsScreen.replace(screen);
   }
}
