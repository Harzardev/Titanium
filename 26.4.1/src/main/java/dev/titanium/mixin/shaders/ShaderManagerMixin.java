package dev.titanium.mixin.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.titanium.core.TitaniumCore;
import dev.titanium.render.CompactCorners;
import dev.titanium.shaders.Shaders;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ShaderManager.class)
abstract class ShaderManagerMixin {
   @Inject(method = "apply", at = @At("RETURN"))
   private void titanium$reloaded(CallbackInfo ci) {
      if (!TitaniumCore.SODIUM) {
         CompactCorners.reloaded(RenderSystem.currentPipelineCache.shaderSource.getShader(Identifier.withDefaultNamespace("core/terrain"), ShaderType.VERTEX));
      }
      Shaders.refresh();
   }
}
