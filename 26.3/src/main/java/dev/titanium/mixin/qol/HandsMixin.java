package dev.titanium.mixin.qol;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.titanium.qol.QualityOfLife;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class HandsMixin {
   @Unique
   private static final float LOWEST_SHIELD = 0.5F;

   @WrapMethod(method = "submitArmWithItem")
   private void titanium$shield(
      PlayerRenderState player, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack item,
      float height, PoseStack pose, SubmitNodeCollector nodes, int light, Operation<Void> original
   ) {
      boolean lowered = item.getItem() instanceof ShieldItem && QualityOfLife.SHIELD.get() < 100;
      if (lowered) {
         pose.pushPose();
         pose.translate(0.0F, (QualityOfLife.SHIELD.fraction() - 1.0F) * LOWEST_SHIELD, 0.0F);
      }
      original.call(player, state, partialTicks, xRot, hand, attack, item, height, pose, nodes, light);
      if (lowered) {
         pose.popPose();
      }
   }
}
