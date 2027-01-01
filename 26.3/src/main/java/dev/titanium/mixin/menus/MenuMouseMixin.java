package dev.titanium.mixin.menus;

import dev.titanium.menus.MenuEditor;
import java.util.List;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(MouseHandler.class)
abstract class MenuMouseMixin {
   @Shadow
   @Final
   private Minecraft minecraft;

   @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
   private void titanium$edit(long handle, MouseButtonInfo button, int action, CallbackInfo ci) {
      if (MenuEditor.isOpen()) {
         MouseHandler mouse = (MouseHandler) (Object) this;
         if (action == 1) {
            MenuEditor.press(mouse.getScaledXPos(this.minecraft.getWindow()), mouse.getScaledYPos(this.minecraft.getWindow()), button.button());
         } else {
            MenuEditor.release();
         }
         ci.cancel();
      }
   }

   @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
   private void titanium$scroll(long handle, double x, double y, CallbackInfo ci) {
      if (MenuEditor.isOpen()) {
         MouseHandler mouse = (MouseHandler) (Object) this;
         MenuEditor.scroll(mouse.getScaledXPos(this.minecraft.getWindow()), mouse.getScaledYPos(this.minecraft.getWindow()), y);
         ci.cancel();
      }
   }

   @Inject(method = "onDrop", at = @At("HEAD"), cancellable = true)
   private void titanium$drop(long handle, List<String> files, CallbackInfo ci) {
      if (MenuEditor.isOpen()) {
         MenuEditor.drop(files);
         ci.cancel();
      }
   }
}
