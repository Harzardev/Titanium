package dev.titanium.shaders;

import com.mojang.renderpearl.api.commands.RenderPass;
import net.minecraft.client.renderer.state.level.SkyRenderState;

public interface SkyPainter {
   void titanium$paint(RenderPass pass, SkyRenderState state);
}
