package dev.titanium.mixin.details;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class BlockEntityRenderDispatcherMixin {
   @WrapOperation(
      method = "tryExtractRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;shouldRender(Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/phys/Vec3;)Z"
      )
   )
   private boolean titanium$near(BlockEntityRenderer<?, ?> renderer, BlockEntity entity, Vec3 camera, Operation<Boolean> original) {
      int distance = QualityOfLife.CHEST_DISTANCE.get();
      if (distance < QualityOfLife.CHEST_DISTANCE.highest && !renderer.shouldRenderOffScreen()
         && !Vec3.atCenterOf(entity.getBlockPos()).closerThan(camera, distance)) {
         return false;
      }
      return original.call(renderer, entity, camera);
   }
}
