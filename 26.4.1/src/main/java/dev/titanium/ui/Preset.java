package dev.titanium.ui;

import dev.titanium.qol.QualityOfLife;
import dev.titanium.shaders.Shaders;
import java.util.Locale;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsPreset;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.TextureFilteringMethod;
import net.minecraft.server.level.ParticleStatus;

enum Preset {
   FASTEST {
      @Override
      void apply(Options options) {
         common(options);
         QualityOfLife.FAR_DISTANCE.set(0);
         QualityOfLife.RESOLUTION.set(75);
         set(options.renderDistance(), 10);
         set(options.simulationDistance(), 5);
         set(options.cloudStatus(), CloudStatus.OFF);
         set(options.particles(), ParticleStatus.MINIMAL);
         set(options.cutoutLeaves(), false);
         set(options.entityDistanceScaling(), 0.75);
         set(options.biomeBlendRadius(), 1);
         set(options.mipmapLevels(), 4);
         set(options.weatherRadius(), 5);
         set(options.menuBackgroundBlurriness(), 0);
      }
   },
   BALANCED {
      @Override
      void apply(Options options) {
         common(options);
         farTerrain();
         QualityOfLife.RESOLUTION.set(100);
         set(options.renderDistance(), 14);
         set(options.simulationDistance(), 8);
         set(options.cloudStatus(), CloudStatus.FAST);
         set(options.particles(), ParticleStatus.DECREASED);
         set(options.cutoutLeaves(), true);
         set(options.entityDistanceScaling(), 1.0);
         set(options.biomeBlendRadius(), 2);
         set(options.mipmapLevels(), 4);
         set(options.weatherRadius(), 8);
         set(options.menuBackgroundBlurriness(), 2);
      }
   },
   BEAUTIFUL {
      @Override
      void apply(Options options) {
         farTerrain();
         QualityOfLife.RESOLUTION.set(100);
         set(options.graphicsPreset(), GraphicsPreset.CUSTOM);
         set(options.graphicsPreset(), GraphicsPreset.FANCY);
      }
   };

   abstract void apply(Options options);

   String key() {
      return "titanium.preset." + this.name().toLowerCase(Locale.ROOT);
   }

   private static void farTerrain() {
      if (QualityOfLife.FAR_DISTANCE.get() == 0) {
         QualityOfLife.FAR_DISTANCE.reset();
      }
   }

   private static void common(Options options) {
      Shaders.select("");
      set(options.enableVsync(), false);
      set(options.framerateLimit(), 260);
      set(options.textureFiltering(), TextureFilteringMethod.NONE);
      set(options.improvedFog(), false);
      set(options.improvedTransparency(), false);
      set(options.entityShadows(), false);
      set(options.ambientOcclusion(), true);
      set(options.prioritizeChunkUpdates(), PrioritizeChunkUpdates.NONE);
   }

   private static <T> void set(OptionInstance<T> option, T value) {
      if (!option.get().equals(value)) {
         option.set(value);
      }
   }
}
