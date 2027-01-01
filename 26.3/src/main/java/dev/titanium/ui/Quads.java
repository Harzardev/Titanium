package dev.titanium.ui;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

public final class Quads {
   private float[] corners = new float[16 * 32];
   private int[] colors = new int[32];
   private int count;

   public void add(
      float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, float u0, float v0, float u1, float v1, int color
   ) {
      if (this.count == this.colors.length) {
         this.colors = Arrays.copyOf(this.colors, this.count * 2);
         this.corners = Arrays.copyOf(this.corners, this.count * 32);
      }
      float[] list = {x0, y0, u0, v0, x1, y1, u0, v1, x2, y2, u1, v1, x3, y3, u1, v0};
      System.arraycopy(list, 0, this.corners, this.count * 16, 16);
      this.colors[this.count++] = color;
   }

   public void box(float left, float top, float right, float bottom, float u0, float v0, float u1, float v1, int color) {
      this.add(left, top, left, bottom, right, bottom, right, top, u0, v0, u1, v1, color);
   }

   public void draw(GuiGraphicsExtractor graphics, TextureSetup texture) {
      if (this.count > 0) {
         graphics.guiRenderState.addGuiElement(
            new Element(
               texture, new Matrix3x2f(graphics.pose()), Arrays.copyOf(this.corners, this.count * 16), Arrays.copyOf(this.colors, this.count),
               new ScreenRectangle(0, 0, graphics.guiWidth(), graphics.guiHeight())
            )
         );
         this.count = 0;
      }
   }

   private record Element(TextureSetup textureSetup, Matrix3x2f pose, float[] corners, int[] colors, ScreenRectangle bounds) implements GuiElementRenderState {
      @Override
      public void buildVertices(VertexConsumer consumer) {
         for (int i = 0; i < this.colors.length * 4; i++) {
            int at = i * 4;
            consumer.addVertexWith2DPose(this.pose, this.corners[at], this.corners[at + 1])
               .setUv(this.corners[at + 2], this.corners[at + 3])
               .setColor(this.colors[i >> 2]);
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
}
