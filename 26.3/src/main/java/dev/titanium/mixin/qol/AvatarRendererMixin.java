package dev.titanium.mixin.qol;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.titanium.qol.skin.SkinnedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
   @Inject(method = "renderHand", at = @At("HEAD"))
   private void titanium$dressHand(PoseStack pose, SubmitNodeCollector nodes, int light, Identifier skin, ModelPart arm, boolean hasSleeve, CallbackInfo ci) {
      ((SkinnedModel) ((AvatarRenderer<?>) (Object) this).getModel()).titanium$wear(skin);
   }
}
