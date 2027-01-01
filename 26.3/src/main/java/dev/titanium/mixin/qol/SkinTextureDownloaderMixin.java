package dev.titanium.mixin.qol;

import com.mojang.blaze3d.platform.NativeImage;
import dev.titanium.qol.skin.SkinLayers;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkinTextureDownloader.class)
abstract class SkinTextureDownloaderMixin {
   @Inject(method = "registerTextureInManager", at = @At("HEAD"))
   private void titanium$remember(ClientAsset.Texture texture, NativeImage image, CallbackInfoReturnable<CompletableFuture<ClientAsset.Texture>> cir) {
      SkinLayers.remember(texture.texturePath(), image);
   }
}
