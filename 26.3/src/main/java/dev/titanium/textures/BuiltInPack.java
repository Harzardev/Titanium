package dev.titanium.textures;

import dev.titanium.core.TitaniumCore;
import java.util.Locale;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.repository.PackRepository;

public enum BuiltInPack {
   TEXTURES,
   MENUS;

   public String id() {
      return this.name().toLowerCase(Locale.ROOT);
   }

   public Identifier location() {
      return Identifier.fromNamespaceAndPath("titanium", this.id());
   }

   void register() {
      boolean added = ResourceLoader.registerBuiltinPack(
         this.location(), FabricLoader.getInstance().getModContainer("titanium").orElseThrow(), Component.translatable("titanium." + this.id() + ".pack"),
         PackActivationType.DEFAULT_ENABLED
      );
      if (!added) {
         TitaniumCore.LOGGER.warn("The built-in pack {} could not be added", this.id());
      }
   }

   public boolean isSelected() {
      return Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(this.location().toString());
   }

   public void select(boolean on) {
      Minecraft minecraft = Minecraft.getInstance();
      PackRepository packs = minecraft.getResourcePackRepository();
      if (on ? packs.addPack(this.location().toString()) : packs.removePack(this.location().toString())) {
         minecraft.options.updateResourcePacks(packs);
      }
   }
}
