package dev.titanium.mixin.details;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.titanium.qol.Moving;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SpriteContents.class)
abstract class SpriteContentsMixin {
   @Shadow
   @Final
   private Identifier name;

   @ModifyReturnValue(method = "createAnimationState", at = @At("RETURN"))
   private SpriteContents.AnimationState titanium$name(SpriteContents.AnimationState state) {
      if (state != null) {
         ((Moving) state).titanium$setting(Moving.find(this.name));
      }
      return state;
   }
}
