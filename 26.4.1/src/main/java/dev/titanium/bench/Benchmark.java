package dev.titanium.bench;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.GpuSurface;
import dev.titanium.apps.obs.Obs;
import dev.titanium.apps.web.Web;
import dev.titanium.core.TitaniumCore;
import dev.titanium.core.config.Option;
import dev.titanium.core.config.Switches;
import dev.titanium.render.CompactCorners;
import dev.titanium.render.TerrainDrawList;
import dev.titanium.render.Tuner;
import dev.titanium.ui.BenchmarkScreen;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_DisplayMode;

public final class Benchmark {
   private static final long WARMUP = 250_000_000L;
   private static final long MEASURE = 1_400_000_000L;
   private static final int[] COMPARISON = {0, 1, 1, 0, 0, 1, 1, 0};
   private static final long LOAD_TIMEOUT = 180_000_000_000L;
   private static final int UNLIMITED = 260;
   private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();
   private static final long CLOSE_TIMEOUT = 15_000_000_000L;
   private static Benchmark active;
   private static boolean asking;

   private final List<Variant> variants = List.of(
      new Variant("Titanium", null, Switches::reset),
      new Variant("Original", null, Switches::vanilla),
      new Variant("No face skipping", Option.FACING_CULL, () -> Switches.facing = false),
      new Variant("No tight frustum", Option.TIGHT_FRUSTUM, () -> Switches.tight = false),
      new Variant("Hidden terrain drawn", Option.HIDDEN_TERRAIN, () -> Switches.hidden = false),
      new Variant("Small hidden pieces drawn", Option.SMALL_PIECES, () -> Switches.pieces = false),
      new Variant("Hidden mobs drawn", Option.HIDDEN_ENTITIES, () -> Switches.entities = false),
      new Variant("Original shaders", Option.FAST_SHADERS, () -> Switches.shaders = false),
      new Variant("Indirect draws", Option.DIRECT_DRAWS, () -> Switches.direct = false),
      new Variant("Full flushes", Option.BARRIER_COALESCING, () -> {
         Switches.coalesce = false;
         Switches.markers = true;
      }),
      new Variant("Terrain vertices only", null, () -> Switches.geometryOnly = true),
      new Variant("Empty world", null, () -> Switches.skipTerrain = true)
   );
   private final int[] schedule = this.plan();
   private final boolean verticalSync;
   private final long created = System.nanoTime();
   private final float yaw;
   private final float pitch;
   private final double x;
   private final double y;
   private final double z;
   private GpuSurface surface;
   private GpuTimers timers;
   private int step = -1;
   private int stable;
   private int lastSections = -1;
   private long stageStart;
   private long lastFrame;
   private long lastCpu;
   private boolean firstPass;

   private static final class Variant {
      final String name;
      final Option option;
      final Runnable setup;
      final GpuTimers.Stage gpu = new GpuTimers.Stage();
      final GpuTimers.Stage discard = new GpuTimers.Stage();
      long[] frames = new long[4096];
      int count;
      long time;
      long cpu;
      long acquire;
      long submit;
      long present;
      String terrain = "";

      Variant(String name, Option option, Runnable setup) {
         this.name = name;
         this.option = option;
         this.setup = setup;
      }

      void add(long nanos, long cpuNanos) {
         if (this.count == this.frames.length) {
            this.frames = Arrays.copyOf(this.frames, this.count * 2);
         }
         this.frames[this.count++] = nanos;
         this.time += nanos;
         this.cpu += cpuNanos;
         this.acquire += Waits.acquire();
         this.submit += Waits.submit();
         this.present += Waits.present();
      }

      double average(long nanos) {
         return this.count == 0 ? 0.0 : nanos / 1.0E6 / this.count;
      }

      double milliseconds() {
         return this.average(this.time);
      }

      double framesPerSecond() {
         return this.time == 0L ? 0.0 : this.count * 1.0E9 / this.time;
      }

      double percentile(double p) {
         if (this.count == 0) {
            return 0.0;
         }
         long[] sorted = Arrays.copyOf(this.frames, this.count);
         Arrays.sort(sorted);
         return sorted[Math.min(this.count - 1, (int) (this.count * p))] / 1.0E6;
      }
   }

   private Benchmark(LocalPlayer player) {
      this.yaw = player.getYRot();
      this.pitch = player.getXRot();
      this.x = player.getX();
      this.y = player.getY();
      this.z = player.getZ();
      this.verticalSync = Minecraft.getInstance().options.enableVsync().get();
   }

   private int[] plan() {
      int tricks = this.variants.size() - 2;
      int[] result = new int[COMPARISON.length * 2 + tricks * 2];
      int index = 0;
      for (int variant : COMPARISON) {
         result[index++] = variant;
      }
      for (int i = 0; i < tricks; i++) {
         result[index++] = i + 2;
      }
      for (int i = tricks - 1; i >= 0; i--) {
         result[index++] = i + 2;
      }
      for (int variant : COMPARISON) {
         result[index++] = variant;
      }
      return result;
   }

   private Variant current() {
      return this.variants.get(this.schedule[this.step]);
   }

   public static int start() {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null) {
         return 0;
      }
      if (active != null) {
         player.sendSystemMessage(Component.translatable("titanium.benchmark.running"));
         return 0;
      }
      if (Web.isListening()) {
         asking = true;
         return 1;
      }
      begin(player);
      return 1;
   }

   private static void begin(LocalPlayer player) {
      Web.block();
      active = new Benchmark(player);
      Minecraft.getInstance().options.enableVsync().set(false);
      player.sendSystemMessage(Component.translatable("titanium.benchmark.started"));
      if (Obs.isRecording()) {
         player.sendSystemMessage(Component.translatable("titanium.benchmark.recording"));
      }
   }

   public static void tick(Minecraft minecraft) {
      if (asking && minecraft.gui.screen() == null) {
         asking = false;
         minecraft.gui.setScreen(new ConfirmScreen(yes -> {
            minecraft.gui.setScreen(null);
            if (yes && minecraft.player != null && active == null) {
               begin(minecraft.player);
            }
         }, Component.translatable("titanium.benchmark.call"), Component.translatable("titanium.benchmark.call.about")));
      }
   }

   public static boolean isActive() {
      return active != null;
   }

   public static void beginFrame(GpuSurface surface) {
      if (active != null) {
         active.surface = surface;
         active.begin(Minecraft.getInstance());
      }
   }

   public static void endFrame() {
      if (active != null && active.timers != null) {
         active.timers.end("hand, interface and final copy");
      }
   }

   public static FrameGraphBuilder.Inspector inspect(FrameGraphBuilder.Inspector original) {
      Benchmark benchmark = active;
      if (benchmark == null || benchmark.timers == null) {
         return original;
      }
      benchmark.firstPass = true;
      return new FrameGraphBuilder.Inspector() {
         @Override
         public void acquireResource(String name) {
            original.acquireResource(name);
         }

         @Override
         public void releaseResource(String name) {
            original.releaseResource(name);
         }

         @Override
         public void beforeExecutePass(String name) {
            if (benchmark.firstPass) {
               benchmark.firstPass = false;
               benchmark.timers.mark("setup and uploads");
            }
            original.beforeExecutePass(name);
         }

         @Override
         public void afterExecutePass(String name) {
            original.afterExecutePass(name);
            benchmark.timers.mark("pass " + name);
         }
      };
   }

   private void begin(Minecraft minecraft) {
      LocalPlayer player = minecraft.player;
      if (player == null || minecraft.level == null) {
         this.finish();
         return;
      }
      if (minecraft.gui.screen() != null) {
         this.cancel(player, "titanium.benchmark.cancelled.menu");
         return;
      }
      if (player.distanceToSqr(this.x, this.y, this.z) > 1.0) {
         this.cancel(player, "titanium.benchmark.cancelled.moved");
         return;
      }
      minecraft.getFramerateLimitTracker().onInputReceived();
      minecraft.getFramerateLimitTracker().setFramerateLimit(UNLIMITED);
      player.setYRot(this.yaw);
      player.setXRot(this.pitch);
      long now = System.nanoTime();
      if (this.step < 0) {
         this.waitForTerrain(minecraft, player, now);
         return;
      }
      long cpu = THREADS.getCurrentThreadCpuTime();
      Variant variant = this.current();
      long elapsed = now - this.stageStart;
      boolean measuring = elapsed >= WARMUP;
      if (measuring && this.lastFrame - this.stageStart >= WARMUP) {
         variant.add(now - this.lastFrame, cpu - this.lastCpu);
      }
      this.lastFrame = now;
      this.lastCpu = cpu;
      if (elapsed >= WARMUP + MEASURE) {
         variant.terrain = Switches.fastList ? TerrainDrawList.get().describe() : "";
         if (++this.step >= this.schedule.length) {
            this.complete(minecraft, player);
            return;
         }
         this.enter(player, now);
         variant = this.current();
         measuring = false;
      }
      this.timers.begin(measuring ? variant.gpu : variant.discard);
   }

   private void waitForTerrain(Minecraft minecraft, LocalPlayer player, long now) {
      if (!Web.isGone() && now - this.created < CLOSE_TIMEOUT) {
         this.stable = 0;
         this.stageStart = now;
         player.sendOverlayMessage(Component.translatable("titanium.benchmark.closing"));
         return;
      }
      int sections = minecraft.levelRenderer.visibleSections().size();
      boolean ready = minecraft.levelRenderer.hasRenderedAllSections() && sections > 0 && sections == this.lastSections;
      this.lastSections = sections;
      if (!ready) {
         this.stable = 0;
         this.stageStart = now;
      } else {
         this.stable++;
      }
      if (this.stable > 60 && now - this.stageStart > 3_000_000_000L || now - this.created > LOAD_TIMEOUT) {
         this.timers = new GpuTimers();
         this.step = 0;
         this.enter(player, now);
         this.timers.begin(this.current().discard);
      } else if (this.stable % 20 == 0) {
         player.sendOverlayMessage(Component.translatable("titanium.benchmark.loading", sections));
      }
   }

   private void enter(LocalPlayer player, long now) {
      Switches.reset();
      this.current().setup.run();
      this.stageStart = now;
      this.lastFrame = now;
      player.sendOverlayMessage(Component.translatable("titanium.benchmark.progress", (this.step + 1) * 100 / this.schedule.length));
   }

   private void cancel(LocalPlayer player, String reason) {
      this.finish();
      player.sendSystemMessage(Component.translatable(reason));
   }

   private void finish() {
      Switches.reset();
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.getFramerateLimitTracker().setFramerateLimit(minecraft.options.framerateLimit().get());
      minecraft.options.enableVsync().set(this.verticalSync);
      if (this.timers != null) {
         this.timers.close();
         this.timers = null;
      }
      active = null;
      Web.unblock();
   }

   private void complete(Minecraft minecraft, LocalPlayer player) {
      List<String> lines = this.report(minecraft);
      this.finish();
      Path path = FabricLoader.getInstance().getGameDir().resolve("titanium-benchmark.txt");
      try {
         Files.write(path, lines);
      } catch (IOException e) {
         TitaniumCore.LOGGER.warn("Could not write {}", path, e);
      }
      lines.forEach(TitaniumCore.LOGGER::info);
      minecraft.gui.setScreen(new BenchmarkScreen(this.score(0), this.score(1), this.losses()));
   }

   private BenchmarkScreen.Score score(int index) {
      Variant variant = this.variants.get(index);
      return new BenchmarkScreen.Score(variant.framesPerSecond(), 1000.0 / Math.max(1.0E-6, variant.percentile(0.99)));
   }

   private List<BenchmarkScreen.Loss> losses() {
      List<BenchmarkScreen.Loss> result = new ArrayList<>();
      double best = this.variants.getFirst().framesPerSecond();
      for (Variant variant : this.variants) {
         if (variant.option != null) {
            result.add(new BenchmarkScreen.Loss(variant.option, best - variant.framesPerSecond()));
         }
      }
      return result;
   }

   private static String refreshRate(Minecraft minecraft) {
      SDL_DisplayMode mode = SDLVideo.SDL_GetCurrentDisplayMode(SDLVideo.SDL_GetDisplayForWindow(minecraft.getWindow().handle()));
      return mode == null ? "unknown" : String.format(Locale.ROOT, "%.1f Hz", mode.refresh_rate());
   }

   private List<String> report(Minecraft minecraft) {
      List<String> lines = new ArrayList<>();
      DeviceInfo device = RenderSystem.getDevice().getDeviceInfo();
      lines.add("Titanium " + FabricLoader.getInstance().getModContainer("titanium").orElseThrow().getMetadata().getVersion().getFriendlyString());
      lines.add("GPU " + device.name() + " | " + device.backendName() + " | " + device.driverInfo());
      lines.add(
         "Resolution " + minecraft.gameRenderer.mainRenderTarget().width + "x" + minecraft.gameRenderer.mainRenderTarget().height
            + " | render distance " + minecraft.options.getEffectiveRenderDistance() + " | simulation distance " + minecraft.options.simulationDistance().get()
            + " | fullscreen " + minecraft.options.fullscreen().get() + " | vsync normally " + this.verticalSync + ", off for this test"
      );
      lines.add(
         "Filtering " + minecraft.options.textureFiltering().get() + " | improved fog " + minecraft.options.improvedFog().get()
            + " | improved transparency " + minecraft.options.improvedTransparency().get() + " | clouds " + minecraft.options.cloudStatus().get()
            + " | particles " + minecraft.options.particles().get() + " | clear leaves " + minecraft.options.cutoutLeaves().get()
            + " | mipmaps " + minecraft.options.mipmapLevels().get() + " | entities " + minecraft.level.getEntityCount()
      );
      lines.add(
         "Presentation " + this.surface.currentConfiguration().map(GpuSurface.Configuration::presentMode).map(Object::toString).orElse("unknown")
            + " of " + this.surface.supportedPresentModes() + " | DXGI " + minecraft.options.preferDXGIPresent().get() + " | video driver " + SDLVideo.SDL_GetCurrentVideoDriver()
            + " | refresh rate " + refreshRate(minecraft)
      );
      lines.add(String.format(Locale.ROOT, "Position %.1f %.1f %.1f facing %.1f %.1f in %s", this.x, this.y, this.z, this.yaw, this.pitch, minecraft.level.dimension().identifier()));
      lines.add("Visible sections " + this.lastSections + " | processors " + Runtime.getRuntime().availableProcessors() + " | heap " + (Runtime.getRuntime().maxMemory() >> 20) + " MB");
      lines.add("Compact block corners " + (CompactCorners.isActive() ? "on" : "off"));
      if (TitaniumCore.SODIUM) {
         lines.add("Sodium is installed, so Titanium's terrain renderer is off and the terrain variants are not meaningful");
      }
      lines.add("");
      lines.add(String.format(Locale.ROOT, "%-24s %8s %10s %10s %11s %9s %10s %10s %10s", "variant", "fps", "frame ms", "99% ms", "thread ms", "gpu ms", "acquire ms", "submit ms", "present ms"));
      for (Variant variant : this.variants) {
         lines.add(
            String.format(
               Locale.ROOT, "%-24s %8.1f %10.3f %10.3f %11.3f %9.3f %10.3f %10.3f %10.3f", variant.name, variant.framesPerSecond(), variant.milliseconds(),
               variant.percentile(0.99), variant.average(variant.cpu), variant.gpu.average(), variant.average(variant.acquire), variant.average(variant.submit),
               variant.average(variant.present)
            )
         );
      }
      lines.add("");
      lines.add(Tuner.describe());
      for (Variant variant : this.variants) {
         lines.add(variant.name + (variant.terrain.isEmpty() ? "" : ": " + variant.terrain));
         for (Map.Entry<String, Double> pass : variant.gpu.passes.entrySet()) {
            lines.add(String.format(Locale.ROOT, "   %-36s %8.3f ms", pass.getKey(), pass.getValue() / Math.max(1, variant.gpu.frames)));
         }
      }
      return lines;
   }
}
