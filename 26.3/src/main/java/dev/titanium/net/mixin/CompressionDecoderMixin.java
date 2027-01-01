package dev.titanium.net.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.core.config.Option;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.CompressionDecoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CompressionDecoder.class)
abstract class CompressionDecoderMixin {
   @WrapOperation(method = "decode", at = @At(value = "INVOKE", target = "Lio/netty/buffer/ByteBuf;readBytes(I)Lio/netty/buffer/ByteBuf;"))
   private ByteBuf titanium$slice(ByteBuf in, int length, Operation<ByteBuf> original) {
      return Option.NETWORK_CODEC.on() ? in.readRetainedSlice(length) : original.call(in, length);
   }
}
