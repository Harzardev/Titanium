package dev.titanium.mixin.menus;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import dev.titanium.menus.Menus;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuiGraphicsExtractor.class)
abstract class MenuWindowMixin {
   @ModifyVariable(
      method = "innerBlit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIFFFFI)V", at = @At("HEAD"), argsOnly = true, ordinal = 4
   )
   private int titanium$tint(int color, RenderPipeline pipeline, Identifier texture) {
      return Menus.tint(texture.getPath(), color);
   }
}
