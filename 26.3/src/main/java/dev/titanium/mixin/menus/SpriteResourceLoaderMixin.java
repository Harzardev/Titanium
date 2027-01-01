package dev.titanium.mixin.menus;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.platform.NativeImage;
import dev.titanium.menus.MenuLook;
import net.minecraft.client.renderer.texture.atlas.SpriteResourceLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SpriteResourceLoader.class)
interface SpriteResourceLoaderMixin {
   @ModifyExpressionValue(
      method = "lambda$create$0",
      at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/NativeImage;read(Ljava/io/InputStream;)Lcom/mojang/blaze3d/platform/NativeImage;"),
      require = 0
   )
   private static NativeImage titanium$menus(NativeImage image, @Local(argsOnly = true) Identifier location, @Local(argsOnly = true) Resource resource) {
      return MenuLook.sprite(image, location, resource);
   }
}
