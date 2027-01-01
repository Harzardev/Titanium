package dev.titanium.render;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.titanium.core.TitaniumCore;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.shaderc.ShadercIncludeResult;

public final class TerrainPipelines {
   private static final ShaderDefines SHARP = new ShaderDefines(Map.of(), Set.of(TerrainShaders.FLAG));
   private static final ShaderDefines SUPERSAMPLED = new ShaderDefines(Map.of(), Set.of(TerrainShaders.FLAG, TerrainShaders.SUPERSAMPLED));
   private static final ShaderDefines ANISOTROPIC = new ShaderDefines(Map.of(), Set.of(TerrainShaders.FLAG, TerrainShaders.ANISOTROPIC));
   private static final ShaderDefines SOLID = new ShaderDefines(Map.of(), Set.of(TerrainShaders.SOLID));
   private static final Identifier TERRAIN = Identifier.withDefaultNamespace("core/terrain");
   private static final Identifier SAMPLING = Identifier.withDefaultNamespace("texture_sampling.glsl");
   private static final Map<RenderPipeline, RenderPipeline> SHARP_TWINS = new IdentityHashMap<>();
   private static final Map<RenderPipeline, RenderPipeline> SUPERSAMPLED_TWINS = new IdentityHashMap<>();
   private static final Map<RenderPipeline, RenderPipeline> ANISOTROPIC_TWINS = new IdentityHashMap<>();
   private static PipelineCache cache;
   private static boolean usable;

   private TerrainPipelines() {
   }

   public static boolean usable() {
      PipelineCache current = RenderSystem.currentPipelineCache;
      if (current != cache) {
         cache = current;
         FrameView.setFused(RenderSystem.getDevice().getDeviceInfo().vendorName().equalsIgnoreCase("INTEL"));
         usable = current != null && matches(current.shaderSource);
         if (current != null && !usable) {
            TitaniumCore.LOGGER.info("Titanium keeps the terrain shaders of the active resource packs");
         }
      }
      return usable;
   }

   public static CompiledRenderPipeline find(RenderPipeline pipeline, RenderPassLayout.Subpass subpass, boolean supersampled) {
      if (!usable()) {
         return null;
      }
      boolean anisotropic = !supersampled && Minecraft.getInstance().options.textureFiltering().get() == TextureFilteringMethod.ANISOTROPIC;
      Map<RenderPipeline, RenderPipeline> twins = supersampled ? SUPERSAMPLED_TWINS : anisotropic ? ANISOTROPIC_TWINS : SHARP_TWINS;
      RenderPipeline twin = twins.get(pipeline);
      if (twin == null) {
         twin = twin(
            pipeline, supersampled ? SUPERSAMPLED : anisotropic ? ANISOTROPIC : SHARP, supersampled ? "supersampled/" : anisotropic ? "anisotropic/" : "sharp/"
         );
         twins.put(pipeline, twin);
      }
      CompiledRenderPipeline compiled = cache.get(twin, subpass);
      if (compiled == null) {
         usable = false;
         TitaniumCore.LOGGER.warn("Titanium could not compile its terrain shaders and uses the original ones");
      }
      return compiled;
   }

   private static boolean matches(ShaderSource source) {
      return TerrainShaders.accepts(source.getShader(TERRAIN, ShaderType.VERTEX), source.getShader(TERRAIN, ShaderType.FRAGMENT))
         && TerrainShaders.acceptsSampling(include(source, SAMPLING));
   }

   private static String include(ShaderSource source, Identifier id) {
      ShaderSource.CachedIncludeSource include = source.getInclude(id);
      if (include == null) {
         return null;
      }
      long result = include.includeResultPtr();
      long text = MemoryUtil.memGetAddress(result + ShadercIncludeResult.CONTENT);
      return MemoryUtil.memUTF8(text, (int)ShadercIncludeResult.ncontent_length(result));
   }

   private static boolean isSolid(RenderPipeline pipeline) {
      List<ColorTargetState> targets = pipeline.getColorTargetStates();
      return targets.size() == 1 && targets.getFirst() != null && targets.getFirst().blendFunction().isEmpty();
   }

   private static RenderPipeline twin(RenderPipeline pipeline, ShaderDefines defines, String folder) {
      return new RenderPipeline(
         Identifier.fromNamespaceAndPath("titanium", folder + pipeline.getLocation().getPath()), pipeline.getShaders(), pipeline.getShaderDefines().withOverrides(defines).withOverrides(isSolid(pipeline) ? SOLID : ShaderDefines.EMPTY),
         pipeline.getBindGroupLayouts(), pipeline.getColorTargetStates().toArray(ColorTargetState[]::new), pipeline.getDepthStencilState(),
         pipeline.getPolygonMode(), pipeline.isCull(), pipeline.getVertexFormatBindings().toArray(VertexFormat[]::new), pipeline.getPrimitiveTopology(),
         pipeline.pushConstantSize()
      );
   }
}
