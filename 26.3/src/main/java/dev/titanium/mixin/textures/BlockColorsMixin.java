package dev.titanium.mixin.textures;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.textures.Vivid;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.FoliageColor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockColors.class)
abstract class BlockColorsMixin {
   @WrapOperation(
      method = "createDefault",
      at = @At(
         value = "INVOKE", target = "Lnet/minecraft/client/color/block/BlockTintSources;constant(I)Lnet/minecraft/client/color/block/BlockTintSource;"
      )
   )
   private static BlockTintSource titanium$leaves(int color, Operation<BlockTintSource> original) {
      return color == FoliageColor.FOLIAGE_EVERGREEN || color == FoliageColor.FOLIAGE_BIRCH ? new Vivid.Tint(color) : original.call(color);
   }
}
