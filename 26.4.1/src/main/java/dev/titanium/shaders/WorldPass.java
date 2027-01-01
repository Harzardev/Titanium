package dev.titanium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.core.math.ViewPlanes;
import dev.titanium.render.FrameView;
import dev.titanium.render.TerrainDrawList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Projection;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.OptionsRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.util.Util;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class WorldPass {
   private static final float NEAR = 0.05F;
   private static final Projection HAND = new Projection();
   private static final Matrix4f HAND_MATRIX = new Matrix4f();
   private static final ViewPlanes NO_PLANES = new ViewPlanes();
   private static final ShadowSections SECTIONS = new ShadowSections();

   private WorldPass() {
   }

   public static RenderPass begin(
      LevelRenderState state, OptionsRenderState options, ViewArea area, SectionRenderDispatcher dispatcher, GpuSampler sampler,
      FeatureRenderDispatcher.PreparedFrame features, Vector4f fogColor
   ) {
      PackRenderer renderer = Shaders.renderer();
      try {
         CameraRenderState camera = state.cameraRenderState;
         renderer.values().update(state, options, FrameView.projection(), renderer.width, renderer.height);
         HAND.setupPerspective(NEAR, camera.depthFar, camera.hudFov, renderer.width, renderer.height);
         renderer.upload(FrameView.projection(), HAND.getMatrix(HAND_MATRIX));
         if (renderer.hasShadows() && renderer.values().isShadowFresh() && Minecraft.getInstance().level.dimensionType().hasSkyLight()) {
            shadows(renderer, state, options, area, dispatcher, sampler, features);
         }
         return renderer.openWorld(fogColor);
      } catch (RuntimeException e) {
         Shaders.fail(e);
         return null;
      }
   }

   private static void shadows(
      PackRenderer renderer, LevelRenderState state, OptionsRenderState options, ViewArea area, SectionRenderDispatcher dispatcher, GpuSampler sampler,
      FeatureRenderDispatcher.PreparedFrame features
   ) {
      FrameValues values = renderer.values();
      PackProperties properties = renderer.pack.properties;
      CameraRenderState camera = state.cameraRenderState;
      List<SectionRenderDispatcher.RenderSection> sections = SECTIONS.collect(area, camera.pos, values.shadowView, values.shadowDistance());
      GpuTextureView atlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).textureView();
      GpuBufferSlice transform = RenderSystem.getDynamicUniforms().writeTerrainTransform(values.shadowView, atlas.getWidth(0), atlas.getHeight(0));
      ChunkSectionsToRender terrain = TerrainDrawList.shadow().build(
         dispatcher, sections, camera.pos, NO_PLANES, transform, null, false, Util.getMillis(), Util.toMillis(options.chunkSectionFadeInTime), false
      );
      RenderSystem.resizeAllAutoStorageIndexBuffers();
      try (RenderPass pass = renderer.openShadows(true)) {
         if (properties.flag("shadowTerrain", true)) {
            terrain.renderGroup(ChunkSectionLayerGroup.OPAQUE, pass, sampler, atlas, null, false, false);
         }
         if (properties.flag("shadowEntities", true)) {
            features.executeSolid(pass);
         }
      }
      if (properties.flag("shadowTranslucent", true)) {
         renderer.keepSolidShadows();
         try (RenderPass pass = renderer.openShadows(false)) {
            terrain.renderGroup(ChunkSectionLayerGroup.TRANSLUCENT, pass, sampler, atlas, null, false, false);
         }
      }
   }
}
