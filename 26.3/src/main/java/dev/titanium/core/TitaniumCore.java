package dev.titanium.core;

import dev.titanium.core.config.TitaniumConfig;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TitaniumCore implements ModInitializer {
   public static final String ID = "titanium";
   public static final Logger LOGGER = LoggerFactory.getLogger("Titanium");
   public static final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium");
   public static final boolean KRYPTON = FabricLoader.getInstance().isModLoaded("krypton");

   @Override
   public void onInitialize() {
      TitaniumConfig.get();
   }
}
