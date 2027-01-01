package dev.titanium.mixin.qol;

import dev.titanium.qol.skin.SkinLayer;
import dev.titanium.qol.skin.SkinLayers;
import dev.titanium.qol.skin.SkinnedModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerModel.class)
abstract class PlayerModelMixin extends HumanoidModel<AvatarRenderState> implements SkinnedModel {
   @Shadow
   @Final
   public ModelPart leftSleeve;
   @Shadow
   @Final
   public ModelPart rightSleeve;
   @Shadow
   @Final
   public ModelPart leftPants;
   @Shadow
   @Final
   public ModelPart rightPants;
   @Shadow
   @Final
   public ModelPart jacket;
   @Unique
   private final SkinLayer.Wearer titanium$wearer = new SkinLayer.Wearer();

   private PlayerModelMixin(ModelPart root) {
      super(root);
   }

   @Inject(method = "<init>", at = @At("RETURN"))
   private void titanium$attach(ModelPart root, boolean slim, CallbackInfo ci) {
      if (!this.jacket.isEmpty()) {
         SkinLayers.attach(this.titanium$wearer, this.hat, this.jacket, this.leftSleeve, this.rightSleeve, this.leftPants, this.rightPants);
      }
   }

   @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("RETURN"))
   private void titanium$dress(AvatarRenderState state, CallbackInfo ci) {
      this.titanium$wearer.wear(SkinLayers.worn(state));
   }

   @Override
   public void titanium$wear(Identifier skin) {
      this.titanium$wearer.wear(SkinLayers.held(skin));
   }
}
