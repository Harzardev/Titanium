package dev.titanium.mixin.qol;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.titanium.qol.skin.LayeredCube;
import dev.titanium.qol.skin.SkinLayer;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.Cube.class)
abstract class ModelCubeMixin implements LayeredCube {
   @Unique
   private SkinLayer titanium$layer;

   @Override
   public void titanium$layer(SkinLayer layer) {
      this.titanium$layer = layer;
   }

   @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
   private void titanium$drawLayer(PoseStack.Pose pose, VertexConsumer output, int light, int overlay, int color, CallbackInfo ci) {
      if (this.titanium$layer != null && this.titanium$layer.draw(pose, output, light, overlay, color)) {
         ci.cancel();
      }
   }
}
