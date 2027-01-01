package dev.titanium.mixin.shaders;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.titanium.shaders.ColorSplit;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.impl.client.indigo.renderer.mesh.MutableQuadViewImpl;
import net.fabricmc.fabric.impl.client.indigo.renderer.render.AltModelBlockRendererImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AltModelBlockRendererImpl.class, remap = false)
abstract class BlockRendererMixin {
   @Unique
   private final int[] titanium$brightness = new int[4];

   @WrapOperation(
      method = "transform",
      at = @At(
         value = "INVOKE",
         target = "Lnet/fabricmc/fabric/impl/client/indigo/renderer/render/AltModelBlockRendererImpl;shadeQuad(Lnet/fabricmc/fabric/impl/client/indigo/renderer/mesh/MutableQuadViewImpl;ZZZ)V"
      ),
      require = 0
   )
   private void titanium$shade(
      AltModelBlockRendererImpl renderer, MutableQuadViewImpl quad, boolean occlusion, boolean emissive, boolean vanilla, Operation<Void> original
   ) {
      if (!ColorSplit.isActive()) {
         original.call(renderer, quad, occlusion, emissive, vanilla);
         return;
      }
      int color0 = quad.color(0), color1 = quad.color(1), color2 = quad.color(2), color3 = quad.color(3);
      quad.color(-1, -1, -1, -1);
      original.call(renderer, quad, occlusion, emissive, vanilla);
      for (int i = 0; i < 4; i++) {
         this.titanium$brightness[i] = quad.color(i) & 255;
      }
      quad.color(color0, color1, color2, color3);
   }

   @WrapOperation(
      method = "transform",
      at = @At(
         value = "INVOKE",
         target = "Lnet/fabricmc/fabric/impl/client/indigo/renderer/render/AltModelBlockRendererImpl;tintQuad(Lnet/fabricmc/fabric/api/client/renderer/v1/mesh/MutableQuadView;)V"
      ),
      require = 0
   )
   private void titanium$tint(AltModelBlockRendererImpl renderer, MutableQuadView quad, Operation<Void> original) {
      original.call(renderer, quad);
      if (ColorSplit.isActive()) {
         for (int i = 0; i < 4; i++) {
            quad.color(i, ColorSplit.join(this.titanium$brightness[i], quad.color(i)));
         }
      }
   }
}
