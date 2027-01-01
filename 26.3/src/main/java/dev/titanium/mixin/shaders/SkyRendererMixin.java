package dev.titanium.mixin.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.commands.RenderPass;
import dev.titanium.shaders.Shaders;
import dev.titanium.shaders.SkyPainter;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector3fc;
import org.joml.Vector4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(SkyRenderer.class)
abstract class SkyRendererMixin implements SkyPainter {
   @Unique
   private static final float TITANIUM$FAINTEST_FLASH = 1.0E-5F;

   @Shadow
   private void renderEndSky(RenderPass pass) {
      throw new AssertionError();
   }

   @Shadow
   private void renderEndFlash(RenderPass pass, PoseStack poseStack, float intensity, float xAngle, float yAngle) {
      throw new AssertionError();
   }

   @Shadow
   private void renderSkyDisc(RenderPass pass, Vector3fc skyColor) {
      throw new AssertionError();
   }

   @Shadow
   private void renderSunriseAndSunset(RenderPass pass, PoseStack poseStack, float sunAngle, Vector4fc color) {
      throw new AssertionError();
   }

   @Shadow
   private void renderSunMoonAndStars(
      RenderPass pass, PoseStack poseStack, float sunAngle, float moonAngle, float starAngle, MoonPhase moonPhase, float rainBrightness, float starBrightness
   ) {
      throw new AssertionError();
   }

   @Shadow
   private void renderDarkDisc(RenderPass pass) {
      throw new AssertionError();
   }

   @Override
   public void titanium$paint(RenderPass pass, SkyRenderState state) {
      RenderSystem.bindDefaultUniforms(pass);
      PoseStack poseStack = new PoseStack();
      if (state.skybox == DimensionType.Skybox.END) {
         this.renderEndSky(pass);
         if (state.endFlashIntensity > TITANIUM$FAINTEST_FLASH) {
            this.renderEndFlash(pass, poseStack, state.endFlashIntensity, state.endFlashXAngle, state.endFlashYAngle);
         }
         return;
      }
      this.renderSkyDisc(pass, state.skyColor);
      this.renderSunriseAndSunset(pass, poseStack, state.sunAngle, state.sunriseAndSunsetColor);
      this.renderSunMoonAndStars(
         pass, poseStack, state.sunAngle, state.moonAngle, state.starAngle, state.moonPhase, state.rainBrightness, state.starBrightness
      );
      if (state.shouldRenderDarkDisc && Shaders.renderer().pack.find("gbuffers_skybasic") == null) {
         this.renderDarkDisc(pass);
      }
   }
}
