package dev.titanium.shaders;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.shaders.glsl.Program;
import dev.titanium.shaders.glsl.Samplers;
import dev.titanium.shaders.glsl.Stage;
import dev.titanium.shaders.glsl.UniformTable;
import dev.titanium.vulkan.CompareSampler;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryUtil;

public final class PackRenderer implements AutoCloseable {
   private static final int LARGEST_LAYOUT = 8;
   private static final int ALIGNMENT = 256;
   private static final int PHASES = Phase.values().length;
   private static final String COLOR = "colortex";
   private static final String DOWNSAMPLE = """
      #version 460 core
      layout(location = 0) in vec2 coord;
      layout(location = 0) out vec4 result;
      uniform sampler2D Source;
      void main() {
         result = textureLod(Source, coord, 0.0);
      }
      """;
   private static final String CENTER = """
      layout(location = 0) in vec2 coord;
      layout(location = 0) out vec4 result;
      uniform sampler2D Depth;
      uniform sampler2D Previous;
      void main() {
         result = vec4(mix(texelFetch(Previous, ivec2(0), 0).r, texture(Depth, vec2(0.5)).r, titanium_CenterFade));
      }
      """;
   public final ShaderPack pack;
   public final int width;
   public final int height;
   private final BlockIds ids;
   private final FrameValues values;
   private final Map<Integer, ColorBuffer> buffers = new TreeMap<>();
   private final Map<Integer, ColorBuffer> shadowColors = new TreeMap<>();
   private final PackImages images;
   private final Map<GpuFormat, CompiledRenderPipeline> downsamplers = new EnumMap<>(GpuFormat.class);
   private final PackPipelines pipelines;
   private final PackPipelines.Layout worldLayout;
   private final PackPipelines.Layout shadowLayout;
   private final List<Integer> worldTargets;
   private final List<ScreenPass> prepare = new ArrayList<>();
   private final List<ScreenPass> deferred = new ArrayList<>();
   private final List<ScreenPass> composite = new ArrayList<>();
   private final Set<String> worldSamplers = new LinkedHashSet<>();
   private final Set<String> volumes = new HashSet<>();
   private final PackTexture depth;
   private final PackTexture depthOpaque;
   private final PackTexture depthNoHand;
   private final PackTexture unshadowed;
   private final PackTexture shadowDepth;
   private final PackTexture shadowDepthOpaque;
   private final PackTexture[] center;
   private final CompiledRenderPipeline horizon;
   private final CompiledRenderPipeline centering;
   private final PackPipelines.Layout centerLayout = new PackPipelines.Layout("Titanium center depth", List.of(0), List.of(GpuFormat.R32_FLOAT), null);
   private final PackPipelines.Layout lastLayout = new PackPipelines.Layout("Color Only", List.of(0), List.of(GpuFormat.RGBA8_UNORM), null);
   private final Set<String> lastSamplers = new LinkedHashSet<>();
   private final List<Integer> lastMipmaps;
   private final CompiledRenderPipeline last;
   private final MappableRingBuffer uniformRing;
   private final int uniformStride;
   private final GpuSampler nearest;
   private final GpuSampler linear;
   private final GpuSampler smooth;
   private final GpuSampler comparing;
   private final Matrix4f converted = new Matrix4f();
   private Phase phase = Phase.WORLD;
   private boolean translucent;

   public PackRenderer(ShaderPack pack, BlockIds ids, int width, int height) {
      this.pack = pack;
      this.ids = ids;
      this.width = width;
      this.height = height;
      this.values = new FrameValues(pack, ids);
      this.images = new PackImages(pack);
      this.nearest = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
      this.linear = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
      this.smooth = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR, true);
      this.comparing = CompareSampler.create(AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR);
      List<Program> world = pack.worldPrograms();
      this.worldTargets = this.targets(world);
      this.worldLayout = this.layout("Titanium world", this.worldTargets, GpuFormat.D32_FLOAT);
      boolean shadows = pack.find("shadow") != null && (pack.samples("shadowtex0") || pack.samples("shadowtex1") || pack.samples("shadowcolor0"));
      this.shadowLayout = shadows ? this.shadowLayout() : null;
      this.pipelines = new PackPipelines(pack, this.worldLayout, this.shadowLayout);
      world.forEach(program -> this.collect(program, "gbuffers", this.worldSamplers));
      this.depth = new PackTexture("depth", GpuFormat.D32_FLOAT, width, height, 1);
      this.depthOpaque = pack.samples("depthtex1") || this.worldSamplers.contains("depthtex0") ? new PackTexture("solid depth", GpuFormat.D32_FLOAT, width, height, 1) : null;
      this.depthNoHand = pack.samples("depthtex2") ? new PackTexture("depth without hand", GpuFormat.D32_FLOAT, width, height, 1) : null;
      this.unshadowed = new PackTexture("no shadow", GpuFormat.D32_FLOAT, 1, 1, 1);
      int resolution = Math.clamp((int) pack.number("shadowMapResolution", 1024.0), 128, 8192);
      this.shadowDepth = shadows ? new PackTexture("shadow", GpuFormat.D32_FLOAT, resolution, resolution, 1) : null;
      this.shadowDepthOpaque = shadows && pack.samples("shadowtex1") ? new PackTexture("solid shadow", GpuFormat.D32_FLOAT, resolution, resolution, 1) : null;
      boolean centered = pack.all().stream().anyMatch(program -> program.fragment.uniforms.containsKey("centerDepthSmooth") || program.vertex.uniforms.containsKey("centerDepthSmooth"));
      this.center = centered ? new PackTexture[]{this.small("center depth"), this.small("center depth")} : null;
      this.screens("prepare", this.prepare);
      this.screens("deferred", this.deferred);
      this.screens("composite", this.composite);
      this.centering = centered ? this.pipelines.plain(Program.withUniforms(pack.uniforms.table, CENTER), this.centerLayout, "Depth", "Previous") : null;
      this.last = this.last(pack.exact("final"));
      this.lastMipmaps = this.mipmapped(pack.exact("final"));
      Program sky = pack.find("gbuffers_skybasic");
      this.horizon = sky == null ? null : this.pipelines.horizon(sky, this.worldLayout);
      this.buffers.values().forEach(ColorBuffer::current);
      this.shadowColors.values().forEach(ColorBuffer::current);
      this.uniformStride = pack.uniforms.table.size() + ALIGNMENT - 1 & -ALIGNMENT;
      this.uniformRing = new MappableRingBuffer(() -> "Titanium shader values", GpuBuffer.USAGE_MAP_WRITE | GpuBuffer.USAGE_UNIFORM, this.uniformStride * PHASES);
   }

   private PackTexture small(String name) {
      PackTexture result = new PackTexture(name, GpuFormat.R32_FLOAT, 1, 1, 1);
      RenderSystem.getDevice().createCommandEncoder().clearColorTexture(result.texture, new Vector4f(1.0F));
      return result;
   }

   private List<Integer> targets(List<Program> programs) {
      TreeSet<Integer> all = new TreeSet<>();
      all.add(0);
      programs.forEach(program -> all.addAll(program.targets()));
      while (all.size() > LARGEST_LAYOUT) {
         this.pack.problems.add("The world writes to more than " + LARGEST_LAYOUT + " buffers");
         all.pollLast();
      }
      return List.copyOf(all);
   }

   private PackPipelines.Layout layout(String name, List<Integer> targets, GpuFormat depthFormat) {
      return new PackPipelines.Layout(name, targets, targets.stream().map(target -> this.buffer(target).format).toList(), depthFormat);
   }

   private PackPipelines.Layout shadowLayout() {
      List<Integer> targets = new ArrayList<>();
      List<GpuFormat> formats = new ArrayList<>();
      for (int i = 0; i < 2; i++) {
         String name = "shadowcolor" + i;
         if (this.pack.samples(name)) {
            int size = Math.clamp((int) this.pack.number("shadowMapResolution", 1024.0), 128, 8192);
            ColorBuffer buffer = new ColorBuffer(name, ColorBuffer.format(this.pack.formats.getOrDefault(name, "RGBA8")), size, size, false, true, new Vector4f(1.0F));
            this.shadowColors.put(i, buffer);
            targets.add(i);
            formats.add(buffer.format);
         }
      }
      return new PackPipelines.Layout("Titanium shadows", targets, formats, GpuFormat.D32_FLOAT);
   }

   private ColorBuffer buffer(int index) {
      ColorBuffer known = this.buffers.get(index);
      if (known != null) {
         return known;
      }
      String name = COLOR + index;
      int w = this.width, h = this.height;
      String size = this.pack.properties.forBuffer("size.buffer.", name);
      if (size != null) {
         String[] parts = size.split("\\s+");
         w = size(parts[0], this.width);
         h = size(parts[parts.length - 1], this.height);
      }
      boolean mipmapped = this.pack.all().stream().anyMatch(program -> isMipmapped(program, name));
      float[] color = this.pack.clearColors.get(name);
      Vector4f clear = color != null ? new Vector4f(color[0], color[1], color[2], color[3]) : index == 0 ? null : new Vector4f(index == 1 ? 1.0F : 0.0F);
      ColorBuffer result = new ColorBuffer(name, ColorBuffer.format(this.pack.formats.getOrDefault(name, "RGBA8")), w, h, mipmapped, this.pack.clears.getOrDefault(name, true), clear);
      this.buffers.put(index, result);
      return result;
   }

   private static int size(String text, int whole) {
      double value = Double.parseDouble(text);
      return Math.max(1, (int) Math.round(text.contains(".") ? value * whole : value));
   }

   private static boolean isMipmapped(Program program, String buffer) {
      return program.fragment.directives.entrySet().stream().anyMatch(
         entry -> entry.getKey().endsWith("MipmapEnabled") && entry.getValue().equals("true")
            && Samplers.buffer(entry.getKey().substring(0, entry.getKey().length() - "MipmapEnabled".length())).equals(buffer)
      );
   }

   private void collect(Program program, String group, Set<String> names) {
      this.volumes.addAll(program.volumes());
      for (Stage stage : List.of(program.vertex, program.fragment)) {
         names.addAll(stage.samplers.keySet());
         for (String sampler : stage.samplers.keySet()) {
            if (sampler.startsWith(COLOR) && this.images.custom(group, sampler) == null) {
               this.buffer(Integer.parseInt(sampler.substring(COLOR.length())));
            }
         }
      }
   }

   private void screens(String group, List<ScreenPass> passes) {
      for (Program program : this.pack.passes(group)) {
         List<Integer> targets = program.targets();
         if (targets.isEmpty() || targets.size() > LARGEST_LAYOUT) {
            continue;
         }
         PackPipelines.Layout layout = this.layout("Titanium " + program.name, targets, null);
         CompiledRenderPipeline pipeline = this.pipelines.screen(program, layout, false);
         if (pipeline == null) {
            this.pack.problems.add(program.name + " did not compile");
            continue;
         }
         Set<String> samplers = new LinkedHashSet<>();
         this.collect(program, group, samplers);
         String scale = this.pack.properties.get("scale." + program.name);
         double[] area = {1.0, 0.0, 0.0};
         if (scale != null) {
            String[] parts = scale.split("\\s+");
            for (int i = 0; i < Math.min(3, parts.length); i++) {
               area[i] = Double.parseDouble(parts[i]);
            }
         }
         List<Integer> flips = targets.stream().filter(target -> !"false".equals(this.pack.properties.forBuffer("flip." + program.name + ".", COLOR + target))).toList();
         passes.add(new ScreenPass(program.name, layout, pipeline, targets, flips, samplers, this.mipmapped(program), area));
      }
   }

   private List<Integer> mipmapped(Program program) {
      return program == null ? List.of() : this.buffers.entrySet().stream().filter(entry -> isMipmapped(program, entry.getValue().name)).map(Map.Entry::getKey).toList();
   }

   private CompiledRenderPipeline last(Program program) {
      if (program != null) {
         this.lastLayout.slots.clear();
         this.lastLayout.slots.put(program.target(0), 0);
         this.collect(program, "composite", this.lastSamplers);
         CompiledRenderPipeline result = this.pipelines.screen(program, this.lastLayout, true);
         if (result != null) {
            return result;
         }
         this.lastSamplers.clear();
         this.pack.problems.add("final did not compile");
      }
      return this.pipelines.plain(DOWNSAMPLE, this.lastLayout, "Source");
   }

   public boolean owns(RenderPassLayout layout) {
      return layout == this.worldLayout.pass || this.shadowLayout != null && layout == this.shadowLayout.pass;
   }

   public CompiledRenderPipeline pipeline(RenderPipeline pipeline) {
      return this.pipelines.world(pipeline, this.phase);
   }

   public FrameValues values() {
      return this.values;
   }

   public boolean hasShadows() {
      return this.shadowDepth != null;
   }

   public void upload(Matrix4fc worldProjection, Matrix4fc handProjection) {
      PackUniforms uniforms = this.pack.uniforms;
      try (GpuBufferSlice.MappedView view = this.uniformRing.currentBuffer().slice(0L, (long) this.uniformStride * PHASES).map(false, true)) {
         long address = MemoryUtil.memAddress(view.data());
         this.values.projection(handProjection, FrameValues.convert(handProjection, this.converted), true);
         uniforms.write(address + (long) Phase.HAND.ordinal() * this.uniformStride);
         this.values.projection(worldProjection, this.values.projection, false);
         uniforms.write(address);
         uniforms.set("titanium_GlProjection", this.values.shadowProjection);
         uniforms.write(address + (long) Phase.SHADOW.ordinal() * this.uniformStride);
      }
   }

   private void values(RenderPass pass, Phase wanted) {
      this.phase = wanted;
      GpuBuffer buffer = this.uniformRing.currentBuffer();
      pass.setUniform(UniformTable.BLOCK, buffer.slice((long) wanted.ordinal() * this.uniformStride, this.pack.uniforms.table.size()));
   }

   public RenderPass openShadows(boolean solid) {
      RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(this.shadowLayout.pass);
      for (ColorBuffer buffer : this.shadowColors.values()) {
         if (solid) {
            builder.withAttachment(buffer.current().attachment(), buffer.clearColor);
         } else {
            builder.withAttachment(buffer.current().attachment());
         }
      }
      if (solid) {
         builder.withAttachment(this.shadowDepth.view, 1.0F);
      } else {
         builder.withAttachment(this.shadowDepth.view);
      }
      RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(builder.build());
      RenderSystem.bindDefaultUniforms(pass);
      this.values(pass, Phase.SHADOW);
      this.common(pass);
      return pass;
   }

   public void keepSolidShadows() {
      if (this.shadowDepthOpaque != null) {
         this.shadowDepthOpaque.copyFrom(this.shadowDepth);
      }
   }

   public RenderPass openWorld(Vector4f fogColor) {
      this.images.refresh();
      this.translucent = false;
      for (Map.Entry<Integer, ColorBuffer> entry : this.buffers.entrySet()) {
         ColorBuffer buffer = entry.getValue();
         if (buffer.cleared && (!this.worldTargets.contains(entry.getKey()) || !this.prepare.isEmpty())) {
            RenderSystem.getDevice().createCommandEncoder().clearColorTexture(buffer.current().texture, clearColor(buffer, fogColor));
         }
      }
      this.run(this.prepare, "prepare");
      RenderPass pass = this.world(this.prepare.isEmpty() ? fogColor : null, true);
      if (this.horizon != null) {
         pass.setPipeline(this.horizon);
         pass.draw(14, 1, 0, 0);
      }
      return pass;
   }

   private static Vector4f clearColor(ColorBuffer buffer, Vector4f fogColor) {
      return buffer.clearColor != null ? buffer.clearColor : new Vector4f(fogColor.x, fogColor.y, fogColor.z, 1.0F);
   }

   private RenderPass world(Vector4f fogColor, boolean clearDepth) {
      RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(this.worldLayout.pass);
      for (int target : this.worldTargets) {
         ColorBuffer buffer = this.buffer(target);
         if (fogColor != null && buffer.cleared) {
            builder.withAttachment(buffer.current().attachment(), clearColor(buffer, fogColor));
         } else {
            builder.withAttachment(buffer.current().attachment());
         }
      }
      if (clearDepth) {
         builder.withAttachment(this.depth.view, 1.0F);
      } else {
         builder.withAttachment(this.depth.view);
      }
      RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(builder.build());
      try {
         RenderSystem.bindDefaultUniforms(pass);
         this.values(pass, Phase.WORLD);
         this.common(pass);
         this.bind(pass, this.worldSamplers, "gbuffers", this.worldTargets);
         return pass;
      } catch (RuntimeException e) {
         pass.close();
         throw e;
      }
   }

   public void beforeHand() {
      if (this.depthNoHand != null) {
         this.depthNoHand.copyFrom(this.depth);
      }
   }

   public RenderPass openHand() {
      RenderPass pass = this.world(null, false);
      this.values(pass, Phase.HAND);
      return pass;
   }

   public RenderPass openTranslucent() {
      this.phase = Phase.WORLD;
      if (this.depthOpaque != null) {
         this.depthOpaque.copyFrom(this.depth);
      }
      this.run(this.deferred, "deferred");
      this.translucent = true;
      for (int target : this.worldTargets) {
         if (this.worldSamplers.contains(COLOR + target)) {
            ColorBuffer buffer = this.buffer(target);
            buffer.snapshot().copyFrom(buffer.current());
         }
      }
      return this.world(null, false);
   }

   public void finish(RenderTarget screen) {
      this.phase = Phase.WORLD;
      this.updateCenter();
      this.run(this.composite, "composite");
      this.mipmaps(this.lastMipmaps);
      RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(() -> "Titanium final", this.lastLayout.pass);
      builder.withAttachment(screen.getColorTextureView());
      try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(builder.build())) {
         pass.setPipeline(this.last);
         this.values(pass, Phase.WORLD);
         this.common(pass);
         pass.setUniform("Source", this.buffer(0).current().view, this.linear);
         this.bind(pass, this.lastSamplers, "composite", List.of());
         pass.draw(3, 1, 0, 0);
      }
      this.uniformRing.rotate();
   }

   private void updateCenter() {
      if (this.center == null) {
         return;
      }
      RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(this.centerLayout.pass);
      builder.withAttachmentDontLoad(this.center[1].view);
      try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(builder.build())) {
         pass.setPipeline(this.centering);
         this.values(pass, Phase.WORLD);
         pass.setUniform("Depth", this.depth.view, this.nearest);
         pass.setUniform("Previous", this.center[0].view, this.nearest);
         pass.draw(3, 1, 0, 0);
      }
      PackTexture updated = this.center[1];
      this.center[1] = this.center[0];
      this.center[0] = updated;
   }

   private void run(List<ScreenPass> passes, String group) {
      for (ScreenPass screen : passes) {
         this.mipmaps(screen.mipmapped);
         RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(() -> screen.name, screen.layout.pass);
         boolean whole = screen.area[0] == 1.0;
         for (int target : screen.targets) {
            GpuTextureView view = this.buffer(target).other().attachment();
            if (whole) {
               builder.withAttachmentDontLoad(view);
            } else {
               builder.withAttachment(view);
            }
         }
         try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(builder.build())) {
            if (!whole) {
               ColorBuffer first = this.buffer(screen.targets.getFirst());
               int x = (int) (screen.area[1] * first.width()), y = (int) (screen.area[2] * first.height());
               int w = Math.clamp((int) (screen.area[0] * first.width()), 1, first.width() - x), h = Math.clamp((int) (screen.area[0] * first.height()), 1, first.height() - y);
               pass.setViewport(x, y, w, h);
            }
            pass.setPipeline(screen.pipeline);
            this.values(pass, Phase.WORLD);
            this.common(pass);
            this.bind(pass, screen.samplers, group, List.of());
            pass.draw(3, 1, 0, 0);
         }
         screen.flips.forEach(target -> this.buffer(target).flip());
      }
   }

   private void mipmaps(List<Integer> targets) {
      for (int target : targets) {
         ColorBuffer buffer = this.buffer(target);
         PackTexture texture = buffer.current();
         if (buffer.isInteger() || texture.mipLevels() == 1) {
            continue;
         }
         PackPipelines.Layout layout = new PackPipelines.Layout("Titanium mipmaps", List.of(0), List.of(buffer.format), null);
         CompiledRenderPipeline pipeline = this.downsamplers.computeIfAbsent(buffer.format, format -> this.pipelines.plain(DOWNSAMPLE, layout, "Source"));
         for (int level = 1; level < texture.mipLevels(); level++) {
            RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(() -> "Titanium mipmaps", layout.pass);
            builder.withAttachmentDontLoad(buffer.other().level(level));
            try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(builder.build())) {
               pass.setPipeline(pipeline);
               pass.setUniform("Source", texture.level(level - 1), this.linear);
               pass.draw(3, 1, 0, 0);
            }
            texture.copyLevel(buffer.other(), level);
         }
      }
   }

   private void common(RenderPass pass) {
      pass.setUniform("titanium_White", this.images.white(), this.nearest);
      pass.setUniform("titanium_BlockIds", this.ids.view(), this.nearest);
      pass.setUniform(Samplers.ALBEDO, this.images.white(), this.nearest);
      pass.setUniform(Samplers.LIGHTMAP, Minecraft.getInstance().gameRenderer.lightmap(), this.linear);
      if (this.center != null) {
         pass.setUniform("titanium_CenterDepth", this.center[0].view, this.nearest);
      }
   }

   public void bindPlainTexture(RenderPass pass) {
      pass.setUniform(Samplers.ALBEDO, this.images.white(), this.nearest);
      pass.setUniform("titanium_BlockIds", this.ids.view(), this.nearest);
   }

   private void bind(RenderPass pass, Set<String> samplers, String group, List<Integer> attached) {
      for (String name : samplers) {
         if (name.equals(Samplers.ALBEDO) || name.equals(Samplers.LIGHTMAP) && group.equals("gbuffers")) {
            continue;
         }
         boolean compared = name.endsWith(Samplers.COMPARED);
         String plain = compared ? name.substring(0, name.length() - Samplers.COMPARED.length()) : name;
         PackImages.Image image = this.images.custom(group, plain);
         if (image == null && this.volumes.contains(name)) {
            image = this.images.volume();
         }
         if (image == null && !this.isTarget(plain)) {
            image = this.images.named(plain);
         }
         if (image != null) {
            pass.setUniform(name, image.view(), image.sampler());
            continue;
         }
         GpuTextureView view = this.resolve(plain, attached);
         GpuSampler sampler = compared ? this.comparing : this.sampler(plain);
         pass.setUniform(name, view, sampler);
      }
   }

   private boolean isTarget(String name) {
      return name.startsWith(COLOR) || name.startsWith("depthtex") || name.startsWith("shadowtex") || name.startsWith("shadowcolor");
   }

   private GpuTextureView resolve(String name, List<Integer> attached) {
      if (name.startsWith(COLOR)) {
         int index = Integer.parseInt(name.substring(COLOR.length()));
         ColorBuffer buffer = this.buffer(index);
         if (!attached.contains(index)) {
            return buffer.current().view;
         }
         return this.translucent ? buffer.snapshot().view : (buffer.isInteger() ? this.images.unsigned() : this.images.black());
      }
      boolean free = attached.isEmpty();
      switch (name) {
         case "depthtex0":
            return free ? this.depth.view : this.depthOpaque.view;
         case "depthtex1":
            return this.depthOpaque.view;
         case "depthtex2":
            return this.depthNoHand.view;
         case "shadowtex0", "shadowtex1":
            if (this.shadowDepth == null) {
               return this.unshadowed.view;
            }
            return name.equals("shadowtex1") && this.shadowDepthOpaque != null ? this.shadowDepthOpaque.view : this.shadowDepth.view;
         case "shadowcolor0", "shadowcolor1":
            ColorBuffer color = this.shadowColors.get(name.charAt(name.length() - 1) - '0');
            return color == null ? this.images.white() : color.current().view;
         default:
            return this.images.black();
      }
   }

   private GpuSampler sampler(String name) {
      if (name.startsWith(COLOR)) {
         ColorBuffer buffer = this.buffer(Integer.parseInt(name.substring(COLOR.length())));
         return buffer.isInteger() ? this.nearest : buffer.current().mipLevels() > 1 ? this.smooth : this.linear;
      }
      return name.startsWith("shadowcolor") ? this.linear : this.nearest;
   }

   @Override
   public void close() {
      this.pipelines.close();
      PackTexture.closeAll();
      this.uniformRing.close();
      this.comparing.close();
      this.ids.close();
   }

   private record ScreenPass(
      String name, PackPipelines.Layout layout, CompiledRenderPipeline pipeline, List<Integer> targets, List<Integer> flips, Set<String> samplers,
      List<Integer> mipmapped, double[] area
   ) {
   }
}
