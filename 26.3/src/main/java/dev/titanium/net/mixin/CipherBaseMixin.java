package dev.titanium.net.mixin;

import dev.titanium.core.config.Option;
import dev.titanium.net.BulkCfb8;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import javax.crypto.Cipher;
import javax.crypto.ShortBufferException;
import net.minecraft.network.CipherBase;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CipherBase.class)
abstract class CipherBaseMixin {
   @Shadow
   @Final
   private Cipher cipher;
   @Unique
   private BulkCfb8 titanium$bulk;
   @Unique
   private boolean titanium$resolved;

   @Shadow
   protected abstract byte[] bufToByte(ByteBuf in);

   @Inject(method = "decipher", at = @At("HEAD"), cancellable = true)
   private void titanium$decipher(ChannelHandlerContext ctx, ByteBuf in, CallbackInfoReturnable<ByteBuf> cir) throws ShortBufferException {
      if (!this.titanium$resolved) {
         this.titanium$resolved = true;
         this.titanium$bulk = Option.NETWORK_CODEC.on() ? BulkCfb8.tryCreate(this.cipher) : null;
      }
      BulkCfb8 bulk = this.titanium$bulk;
      if (bulk == null) {
         return;
      }
      int length = in.readableBytes();
      byte[] input = this.bufToByte(in);
      ByteBuf output = ctx.alloc().heapBuffer(length);
      bulk.decrypt(input, 0, length, output.array(), output.arrayOffset());
      output.writerIndex(length);
      cir.setReturnValue(output);
   }
}
