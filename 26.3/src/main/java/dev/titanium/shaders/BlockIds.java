package dev.titanium.shaders;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import org.lwjgl.system.MemoryUtil;

public final class BlockIds implements AutoCloseable {
   private static final Map<Integer, String> CLASSIC = Map.ofEntries(
      Map.entry(1, "stone"), Map.entry(2, "grass_block"), Map.entry(3, "dirt"), Map.entry(9, "water"), Map.entry(11, "lava"), Map.entry(12, "sand"),
      Map.entry(17, "oak_log spruce_log birch_log jungle_log"), Map.entry(18, "oak_leaves spruce_leaves birch_leaves jungle_leaves mangrove_leaves cherry_leaves"),
      Map.entry(161, "acacia_leaves dark_oak_leaves pale_oak_leaves"), Map.entry(20, "glass"), Map.entry(31, "short_grass fern"), Map.entry(32, "dead_bush"),
      Map.entry(37, "dandelion"), Map.entry(38, "poppy blue_orchid allium azure_bluet red_tulip orange_tulip white_tulip pink_tulip oxeye_daisy"),
      Map.entry(41, "gold_block"), Map.entry(42, "iron_block"), Map.entry(50, "torch wall_torch"), Map.entry(51, "fire"), Map.entry(57, "diamond_block"),
      Map.entry(59, "wheat"), Map.entry(76, "redstone_torch redstone_wall_torch"), Map.entry(79, "ice"), Map.entry(80, "snow_block"), Map.entry(83, "sugar_cane"),
      Map.entry(89, "glowstone"), Map.entry(90, "nether_portal"), Map.entry(91, "jack_o_lantern"), Map.entry(106, "vine"), Map.entry(111, "lily_pad"),
      Map.entry(124, "redstone_lamp"), Map.entry(133, "emerald_block"), Map.entry(138, "beacon"), Map.entry(141, "carrots"), Map.entry(142, "potatoes"),
      Map.entry(169, "sea_lantern"), Map.entry(175, "tall_grass large_fern sunflower lilac rose_bush peony"), Map.entry(207, "beetroots")
   );
   private static final int SMALLEST_CELL = 4;
   private final Map<Identifier, Integer> items = new HashMap<>();
   private GpuTexture texture;
   private GpuTextureView view;

   public BlockIds(PackProperties blocks, PackProperties items) {
      Map<BlockState, Integer> states = new LinkedHashMap<>();
      Map<String, String> entries = blocks.startingWith("block.");
      if (entries.isEmpty()) {
         CLASSIC.forEach((id, names) -> assign(states, names, id));
      } else {
         entries.forEach((id, names) -> assign(states, names, number(id)));
      }
      items.startingWith("item.").forEach((id, names) -> {
         for (String name : names.split("\\s+")) {
            Identifier item = Identifier.tryParse(name);
            if (item != null) {
               this.items.putIfAbsent(item, number(id));
            }
         }
      });
      this.upload(states);
   }

   private static int number(String text) {
      try {
         return Integer.parseInt(text.trim());
      } catch (NumberFormatException e) {
         return -1;
      }
   }

   private static void assign(Map<BlockState, Integer> states, String names, int id) {
      for (String entry : names.split("\\s+")) {
         String[] parts = entry.split(":");
         int filters = 1;
         String name = parts[0];
         if (parts.length > 1 && !parts[1].contains("=")) {
            name = parts[0] + ":" + parts[1];
            filters = 2;
         }
         Identifier block = Identifier.tryParse(name);
         if (block == null || !BuiltInRegistries.BLOCK.containsKey(block)) {
            continue;
         }
         String[] wanted = Arrays.copyOfRange(parts, Math.min(filters, parts.length), parts.length);
         for (BlockState state : BuiltInRegistries.BLOCK.getValue(block).getStateDefinition().getPossibleStates()) {
            if (matches(state, wanted)) {
               states.putIfAbsent(state, id);
            }
         }
      }
   }

   private static boolean matches(BlockState state, String[] filters) {
      for (String filter : filters) {
         int split = filter.indexOf('=');
         Property<?> property = split < 0 ? null : state.getBlock().getStateDefinition().getProperty(filter.substring(0, split));
         if (property == null || !List.of(filter.substring(split + 1).split(",")).contains(text(state, property))) {
            return false;
         }
      }
      return true;
   }

   private static <T extends Comparable<T>> String text(BlockState state, Property<T> property) {
      return property.getName(state.getValue(property));
   }

   private void upload(Map<BlockState, Integer> states) {
      ModelManager models = Minecraft.getInstance().getModelManager();
      Map<TextureAtlasSprite, Integer> sprites = new LinkedHashMap<>();
      List<BlockStateModelPart> parts = new ArrayList<>();
      states.forEach((state, id) -> {
         if (state.is(Blocks.WATER) || state.is(Blocks.LAVA)) {
            FluidModel fluid = models.getFluidStateModelSet().get(state.getFluidState());
            sprites.putIfAbsent(fluid.stillMaterial().sprite(), id);
            sprites.putIfAbsent(fluid.flowingMaterial().sprite(), id);
            if (fluid.overlayMaterial() != null) {
               sprites.putIfAbsent(fluid.overlayMaterial().sprite(), id);
            }
            return;
         }
         parts.clear();
         models.getBlockStateModelSet().get(state).collectParts(RandomSource.create(42L), parts);
         for (BlockStateModelPart part : parts) {
            for (int side = 0; side <= Direction.values().length; side++) {
               for (BakedQuad quad : part.getQuads(side == 0 ? null : Direction.values()[side - 1])) {
                  sprites.putIfAbsent(quad.materialInfo().sprite(), id);
               }
            }
         }
      });
      GpuTexture atlas = Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_BLOCKS).getTextureView().texture();
      int atlasWidth = atlas.getWidth(0), atlasHeight = atlas.getHeight(0);
      int cell = 16;
      for (TextureAtlasSprite sprite : sprites.keySet()) {
         cell = Math.max(SMALLEST_CELL, Math.min(cell, Integer.highestOneBit(Math.min(sprite.contents().width(), sprite.contents().height()))));
      }
      int width = Math.max(2, atlasWidth / cell), height = Math.max(1, atlasHeight / cell);
      ByteBuffer data = MemoryUtil.memAlloc(width * height * 2);
      try {
         MemoryUtil.memSet(data, -1);
         int size = cell;
         sprites.forEach((sprite, id) -> {
            int right = Math.min(width, Math.round(sprite.getU1() * atlasWidth) / size + 1), bottom = Math.min(height, Math.round(sprite.getV1() * atlasHeight) / size + 1);
            for (int y = Math.round(sprite.getV0() * atlasHeight) / size; y < bottom; y++) {
               for (int x = Math.round(sprite.getU0() * atlasWidth) / size; x < right; x++) {
                  if ((x + 0.5F) * size < sprite.getU1() * atlasWidth && (y + 0.5F) * size < sprite.getV1() * atlasHeight) {
                     data.putShort((y * width + x) * 2, id.shortValue());
                  }
               }
            }
         });
         int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
         this.texture = RenderSystem.getDevice().createTexture("Titanium block ids", usage, GpuFormat.R16_SINT, width, height, 1, 1);
         this.view = RenderSystem.getDevice().createTextureView(this.texture);
         RenderSystem.getDevice().createCommandEncoder().writeToTexture(this.texture, data, 0, 0, 0, 0, width, height);
      } finally {
         MemoryUtil.memFree(data);
      }
   }

   public int item(ItemStack stack) {
      return stack.isEmpty() ? -1 : this.items.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()), -1);
   }

   public static int light(ItemStack stack) {
      Block block = Block.byItem(stack.getItem());
      return block.defaultBlockState().getLightEmission();
   }

   public GpuTextureView view() {
      return this.view;
   }

   @Override
   public void close() {
      this.view.close();
      this.texture.close();
   }
}
