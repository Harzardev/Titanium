package dev.titanium.mixin.render;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.GlslCompiler;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.titanium.render.CompactCorners;
import dev.titanium.render.TerrainShaders;
import net.minecraft.client.renderer.ShaderDefines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(GlslCompiler.class)
abstract class GlslCompilerMixin {
   @ModifyVariable(method = "compileToSpv", at = @At("HEAD"), argsOnly = true, ordinal = 1)
   private String titanium$source(String source, @Local(argsOnly = true) ShaderType type, @Local(argsOnly = true) ShaderDefines defines) {
      return CompactCorners.rewrite(type, defines.flags().contains(TerrainShaders.FLAG) ? TerrainShaders.rewrite(type, defines.flags(), source) : source);
   }
}
