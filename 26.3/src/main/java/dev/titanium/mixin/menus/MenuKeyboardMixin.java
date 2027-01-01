package dev.titanium.mixin.menus;

import dev.titanium.menus.MenuEditor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(KeyboardHandler.class)
abstract class MenuKeyboardMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
   private void titanium$edit(long handle, int action, KeyEvent event, CallbackInfo ci) {
      if (MenuEditor.isOpen()) {
         if (action != 0 && MenuEditor.pressKey(event)) {
            ci.cancel();
         }
         return;
      }
      Screen screen = this.minecraft.gui.screen();
      if (action == 1 && screen != null && this.minecraft.gui.overlay() == null && MenuEditor.key != null && MenuEditor.key.matches(event) && MenuEditor.canOpen(screen)) {
         MenuEditor.toggle(screen);
         ci.cancel();
      }
   }

   @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
   private void titanium$type(long handle, CharacterEvent event, CallbackInfo ci) {
      if (MenuEditor.isOpen()) {
         MenuEditor.type(event.codepointAsString());
         ci.cancel();
      }
   }
}
