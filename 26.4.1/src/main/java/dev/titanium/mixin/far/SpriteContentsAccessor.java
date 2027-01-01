package dev.titanium.mixin.far;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SpriteContents.class)
public interface SpriteContentsAccessor {
   @Accessor("originalImage")
   NativeImage titanium$image();
}
