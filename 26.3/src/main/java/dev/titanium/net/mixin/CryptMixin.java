package dev.titanium.net.mixin;

import dev.titanium.net.BulkCfb8;
import java.security.Key;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import net.minecraft.util.Crypt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Crypt.class)
abstract class CryptMixin {
   @Inject(method = "getCipher", at = @At("RETURN"))
   private static void titanium$remember(int mode, Key key, CallbackInfoReturnable<Cipher> cir) {
      if (mode == Cipher.DECRYPT_MODE) {
         BulkCfb8.remember(cir.getReturnValue(), key, new IvParameterSpec(key.getEncoded()));
      }
   }
}
