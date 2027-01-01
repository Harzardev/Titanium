package dev.titanium.mixin.chunks;

import dev.titanium.chunks.Unpacked;
import net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ClientboundLevelChunkPacketData.class)
abstract class ChunkPacketDataMixin implements Unpacked.Holder {
   @Unique
   private volatile Unpacked titanium$unpacked;

   @Override
   public Unpacked titanium$unpacked() {
      return this.titanium$unpacked;
   }

   @Override
   public void titanium$unpacked(Unpacked unpacked) {
      this.titanium$unpacked = unpacked;
   }
}
