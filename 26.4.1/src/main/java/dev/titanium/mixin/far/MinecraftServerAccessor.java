package dev.titanium.mixin.far;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(MinecraftServer.class)
public interface MinecraftServerAccessor {
   @Accessor("storageSource")
   LevelStorageSource.LevelStorageAccess titanium$storage();
}
