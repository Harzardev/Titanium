package dev.titanium.mixin.bench;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.titanium.core.config.Switches;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkSectionsToRender.DrawIndirect.class)
abstract class DrawIndirectMixin {
   @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0)
   private void titanium$before(CallbackInfo ci, @Local(argsOnly = true) RenderPass pass) {
      if (Switches.skipTerrain) {
         ci.cancel();
      } else if (Switches.geometryOnly) {
         pass.enableScissor(0, 0, 1, 1);
      }
   }

   @Inject(method = "render", at = @At("RETURN"), require = 0)
   private void titanium$after(CallbackInfo ci, @Local(argsOnly = true) RenderPass pass) {
      if (Switches.geometryOnly) {
         pass.disableScissor();
      }
   }
}
