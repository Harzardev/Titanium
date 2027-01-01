package dev.titanium.mesh;

import net.minecraft.world.level.block.state.BlockState;

public interface Unpacking {
   BlockState titanium$only();

   BlockState[] titanium$unpack(int[] ids);
}
