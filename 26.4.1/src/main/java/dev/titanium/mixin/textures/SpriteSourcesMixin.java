package dev.titanium.mixin.textures;

import com.mojang.serialization.MapCodec;
import dev.titanium.textures.GlassTiles;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SpriteSources.class)
abstract class SpriteSourcesMixin {
   @Inject(method = "bootstrap", at = @At("RETURN"))
   private static void titanium$glass(WritableRegistry<MapCodec<? extends SpriteSource>> registry, CallbackInfo ci) {
      Registry.register(registry, "titanium:connected_glass", GlassTiles.CODEC);
   }
}
