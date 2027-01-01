package dev.titanium.net.mixin;

import dev.titanium.net.TitaniumNet;
import io.netty.channel.ChannelPipeline;
import net.minecraft.network.BandwidthDebugMonitor;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
abstract class ConnectionMixin {
   @Inject(method = "configureSerialization", at = @At("RETURN"))
   private static void titanium$configure(ChannelPipeline pipeline, PacketFlow flow, boolean local, BandwidthDebugMonitor monitor, CallbackInfo ci) {
      if (!local) {
         TitaniumNet.receive(pipeline.channel());
         if (flow == PacketFlow.SERVERBOUND) {
            TitaniumNet.configure(pipeline);
         }
      }
   }
}
