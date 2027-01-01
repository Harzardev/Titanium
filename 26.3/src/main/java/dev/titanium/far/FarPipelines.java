package dev.titanium.far;

import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.resources.Identifier;

public final class FarPipelines {
   public static final String SHADER = "core/far_terrain";
   public static final String QUADS = "FarQuads";
   static final VertexFormat TILE = VertexFormat.builder(1).addAttribute("TileOffset", GpuFormat.RGB32_FLOAT).build();
   static final RenderPipeline SOLID = create("far_terrain", ColorTargetState.DEFAULT);
   static final RenderPipeline WATER = create("far_water", new ColorTargetState(BlendFunction.TRANSLUCENT));

   private FarPipelines() {
   }

   private static RenderPipeline create(String name, ColorTargetState target) {
      Identifier shader = Identifier.fromNamespaceAndPath("titanium", SHADER);
      return RenderPipeline.builder()
         .withLocation(Identifier.fromNamespaceAndPath("titanium", "pipeline/" + name))
         .withVertexShader(shader)
         .withFragmentShader(shader)
         .withBindGroupLayout(BindGroupLayouts.GLOBALS)
         .withBindGroupLayout(BindGroupLayouts.FOG)
         .withBindGroupLayout(BindGroupLayouts.PROJECTION)
         .withBindGroupLayout(BindGroupLayouts.SAMPLER2)
         .withBindGroupLayout(
            BindGroupLayout.builder()
               .withUniform("TerrainUniform", UniformType.UNIFORM_BUFFER)
               .withUniform(QUADS, UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_UINT)
               .build()
         )
         .withVertexBinding(0, TILE)
         .withPrimitiveTopology(PrimitiveTopology.QUADS)
         .withDepthStencilState(DepthStencilState.DEFAULT)
         .withColorTargetState(target)
         .build();
   }
}
