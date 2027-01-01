package dev.titanium.mixin.render.mesh;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.WeightedVariants;
import net.minecraft.util.random.WeightedList;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(WeightedVariants.class)
public interface WeightedVariantsAccessor {
   @Accessor("list")
   WeightedList<BlockStateModel> titanium$list();
}
