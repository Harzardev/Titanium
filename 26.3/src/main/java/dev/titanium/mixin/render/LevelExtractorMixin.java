package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.titanium.far.FarTerrain;
import dev.titanium.render.EntityCuller;
import dev.titanium.render.NameOnly;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
   @Shadow
   @Final
   private LevelRenderer levelRenderer;
   @Unique
   private boolean titanium$onlyName;

   @Inject(method = "extract", at = @At("HEAD"))
   private void titanium$begin(DeltaTracker delta, Camera camera, float partialTicks, CallbackInfo ci) {
      EntityCuller.get().begin(camera.position());
   }

   @Inject(method = "setLevel", at = @At("HEAD"))
   private void titanium$forget(CallbackInfo ci, @Local(argsOnly = true) ClientLevel level) {
      EntityCuller.get().forget();
      if (level == null) {
         FarTerrain.enter(null);
      }
   }

   @WrapOperation(
      method = "extractVisibleEntities",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;isEntityVisible(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDFJ)Z"
      )
   )
   private boolean titanium$visible(
      LevelExtractor extractor, Entity entity, Frustum frustum, double x, double y, double z, float partialTicks, long fade, Operation<Boolean> original
   ) {
      this.titanium$onlyName = false;
      if (!original.call(extractor, entity, frustum, x, y, z, partialTicks, fade)) {
         return false;
      }
      if (!EntityCuller.get().hides(entity, partialTicks)) {
         return true;
      }
      EntityRenderDispatcher dispatcher = this.levelRenderer.entityRenderDispatcher();
      this.titanium$onlyName = ((EntityRendererAccessor) dispatcher.getRenderer(entity)).titanium$showsName(entity, dispatcher.distanceToSqr(entity));
      return this.titanium$onlyName;
   }

   @WrapOperation(
      method = "extractVisibleEntities",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
      )
   )
   private EntityRenderState titanium$extract(LevelExtractor extractor, Entity entity, float partialTicks, Operation<EntityRenderState> original) {
      EntityRenderState state = original.call(extractor, entity, partialTicks);
      if (this.titanium$onlyName) {
         ((NameOnly) state).titanium$showOnlyName();
      }
      return state;
   }

   @WrapOperation(
      method = "extractVisibleBlockEntities",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;tryExtractRenderState(Lnet/minecraft/world/level/block/entity/BlockEntity;FLnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;Z)Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;",
         ordinal = 0
      )
   )
   private BlockEntityRenderState titanium$blockEntity(
      BlockEntityRenderDispatcher dispatcher, BlockEntity entity, float partialTicks, ModelFeatureRenderer.CrumblingOverlay breaking, boolean global,
      Operation<BlockEntityRenderState> original
   ) {
      return EntityCuller.get().hides(entity) ? null : original.call(dispatcher, entity, partialTicks, breaking, global);
   }
}
