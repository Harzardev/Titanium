package dev.titanium.vulkan.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(RenderPassLayout.Builder.Subpass.class)
abstract class SubpassBuilderMixin {
   @ModifyConstant(
      method = "withColorAttachment(Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Builder$Attachment;I)Lcom/mojang/renderpearl/api/pipeline/RenderPassLayout$Builder$Subpass;",
      constant = @Constant(intValue = RenderPassLayout.MAX_COLOR_ATTACHMENTS, ordinal = 0)
   )
   private int titanium$moreColors(int original) {
      return Math.max(original, 7);
   }
}
