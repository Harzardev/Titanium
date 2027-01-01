package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import dev.titanium.menus.MenuLook;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(TextureContents.class)
abstract class TextureContentsMixin {
   @ModifyExpressionValue(
      method = "load",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/NativeImage;read(Ljava/io/InputStream;)Lcom/mojang/blaze3d/platform/NativeImage;"),
      require = 0
   )
   private static NativeImage titanium$menus(NativeImage image, @Local(argsOnly = true) Identifier location, @Local Resource resource) {
      return MenuLook.texture(image, location, resource);
   }
}
