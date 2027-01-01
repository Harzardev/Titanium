package dev.titanium.mixin.render.mesh;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SectionBufferBuilder.class)
abstract class SectionBufferBuilderMixin {
   @Unique
   private static final int TITANIUM$SLOTS = 256;
   @Unique
   private final BakedQuad[] titanium$quads = new BakedQuad[TITANIUM$SLOTS];
   @Unique
   private final int[] titanium$numbers = new int[TITANIUM$SLOTS];

   @WrapOperation(
      method = "addQuad(Lnet/minecraft/client/resources/model/geometry/BakedQuad;FFFIIJ)V",
      at = @At(
         value = "INVOKE",
         target = "Lcom/mojang/blaze3d/vertex/SectionBufferBuilder;getOrRegisterBakedQuad(Lnet/minecraft/client/resources/model/geometry/BakedQuad;)I"
      )
   )
   private int titanium$recall(SectionBufferBuilder builder, BakedQuad quad, Operation<Integer> register) {
      int hash = System.identityHashCode(quad), slot = (hash ^ hash >>> 12) & TITANIUM$SLOTS - 1;
      if (this.titanium$quads[slot] == quad) {
         return this.titanium$numbers[slot];
      }
      int number = register.call(builder, quad);
      this.titanium$quads[slot] = quad;
      this.titanium$numbers[slot] = number;
      return number;
   }
}
