package dev.titanium.mixin.details;

import dev.titanium.qol.Moving;
import dev.titanium.qol.Toggle;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$AnimationState")
abstract class AnimationStateMixin implements Moving {
   @Shadow
   private boolean isDirty;
   @Unique
   private Toggle titanium$setting;
   @Unique
   private boolean titanium$still;

   @Override
   public void titanium$setting(Toggle setting) {
      this.titanium$setting = setting;
   }

   @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
   private void titanium$rest(CallbackInfo ci) {
      this.titanium$still = this.titanium$setting != null && !this.titanium$setting.on();
      if (this.titanium$still) {
         this.isDirty = false;
         ci.cancel();
      }
   }

   @Inject(method = "needsToDraw", at = @At("HEAD"), cancellable = true)
   private void titanium$unchanged(CallbackInfoReturnable<Boolean> cir) {
      if (this.titanium$still) {
         cir.setReturnValue(this.isDirty);
      }
   }
}
