package dev.titanium.intro;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

record Layer(TextureSetup textureSetup, float[] corners, int[] colors, int count, ScreenRectangle bounds) implements GuiElementRenderState {
   private static final Matrix3x2f PLAIN = new Matrix3x2f();

   @Override
   public void buildVertices(VertexConsumer consumer) {
      for (int i = 0; i < this.count; i++) {
         int color = this.colors[i];
         for (int corner = 0; corner < 4; corner++) {
            int at = i * 16 + corner * 4;
            consumer.addVertexWith2DPose(PLAIN, this.corners[at], this.corners[at + 1]).setUv(this.corners[at + 2], this.corners[at + 3]).setColor(color);
         }
      }
   }

   @Override
   public RenderPipeline pipeline() {
      return RenderPipelines.GUI_TEXTURED;
   }

   @Override
   public ScreenRectangle scissorArea() {
      return null;
   }
}
