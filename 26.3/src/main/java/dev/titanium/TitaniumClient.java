package dev.titanium;

import dev.titanium.bench.Benchmark;
import dev.titanium.core.config.Switches;
import dev.titanium.core.config.TitaniumConfig;
import dev.titanium.core.TitaniumCore;
import dev.titanium.far.FarTerrain;
import dev.titanium.qol.Comfort;
import dev.titanium.render.EntityCuller;
import dev.titanium.render.TerrainDrawList;
import dev.titanium.render.Tuner;
import dev.titanium.textures.TexturePack;
import dev.titanium.vulkan.TitaniumVulkan;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.minecraft.network.chat.Component;

public final class TitaniumClient implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      Comfort.register();
      TexturePack.register();
      Runtime.getRuntime().addShutdownHook(new Thread(FarTerrain::finish, "Titanium far terrain saver"));
      ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(ClientCommands.literal("titanium").then(ClientCommands.literal("bench").executes(command -> Benchmark.start())).executes(command -> {
         command.getSource().sendFeedback(Component.literal("Titanium: " + status()));
         if (!TitaniumCore.SODIUM) {
            command.getSource().sendFeedback(Component.literal(EntityCuller.get().describe()));
            command.getSource().sendFeedback(Component.literal(FarTerrain.describe()));
            command.getSource().sendFeedback(Component.literal(Tuner.describe()));
         }
         command.getSource().sendFeedback(Component.literal(vulkan()));
         TitaniumConfig.get().snapshot().forEach((key, value) -> command.getSource().sendFeedback(Component.literal(key + " = " + value)));
         return 1;
      })));
   }

   private static String status() {
      if (TitaniumCore.SODIUM) {
         return "terrain renderer off because Sodium is installed";
      }
      return Switches.fastList ? TerrainDrawList.get().describe() : "terrain renderer off in the config";
   }

   private static String vulkan() {
      return "Vulkan: push descriptors " + (TitaniumVulkan.pushDescriptors() ? "on" : "off")
         + ", barriers " + TitaniumVulkan.barriersEmitted() + " issued of " + TitaniumVulkan.barriersRequested() + " requested";
   }
}
