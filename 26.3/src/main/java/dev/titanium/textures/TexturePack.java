package dev.titanium.textures;

import dev.titanium.far.FarTerrain;
import dev.titanium.menus.MenuLook;
import dev.titanium.qol.QualityOfLife;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelModifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.TintedGlassBlock;

public final class TexturePack {
   private static volatile boolean active;

   private TexturePack() {
   }

   public static void register() {
      for (BuiltInPack pack : BuiltInPack.values()) {
         pack.register();
      }
      ModelLoadingPlugin.register(plugin -> plugin.modifyBlockModelAfterBake().register(ModelModifier.WRAP_PHASE, (model, context) -> wrap(model, context.state())));
   }

   private static BlockStateModel wrap(BlockStateModel model, BlockState state) {
      Block block = state.getBlock();
      if (block == Blocks.GLASS || block instanceof StainedGlassBlock || block instanceof TintedGlassBlock) {
         return new ConnectedGlass(model, false);
      }
      if (block == Blocks.GLASS_PANE || block instanceof StainedGlassPaneBlock) {
         return new ConnectedGlass(model, true);
      }
      if ((block == Blocks.GRASS_BLOCK || block == Blocks.MYCELIUM || block == Blocks.PODZOL) && !state.getValue(BlockStateProperties.SNOWY)) {
         return new JoinedGrass(model);
      }
      return block instanceof LeavesBlock ? new ThinLeaves(model) : model;
   }

   public static boolean isActive() {
      return active;
   }

   public static void reloaded() {
      active = BuiltInPack.TEXTURES.isSelected();
      MenuLook.reloaded();
      Vivid.setStrength(active ? QualityOfLife.COLOR_STRENGTH.fraction() : 0.0F);
   }

   public static void redraw() {
      reloaded();
      FarTerrain.reloaded();
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft.level != null) {
         minecraft.levelExtractor.allChanged();
      }
   }
}
