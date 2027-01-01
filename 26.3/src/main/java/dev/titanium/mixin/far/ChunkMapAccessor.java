package dev.titanium.mixin.far;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.world.level.chunk.status.WorldGenContext;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ChunkMap.class)
public interface ChunkMapAccessor {
   @Accessor("worldGenContext")
   WorldGenContext titanium$context();

   @Invoker("upgradeChunkTag")
   CompoundTag titanium$upgrade(CompoundTag tag);
}
