package dev.titanium.mixin.chunks;

import dev.titanium.chunks.Unpacked;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
   @Shadow
   private ClientLevel level;

   @Inject(method = "handleLevelChunkWithLight", at = @At("HEAD"))
   private void titanium$unpackEarly(ClientboundLevelChunkWithLightPacket packet, CallbackInfo ci) {
      ClientLevel level = this.level;
      if (level != null && !Minecraft.getInstance().isSameThread()) {
         Unpacked.begin(level, packet.x(), packet.z(), packet.chunkData());
      }
   }
}
