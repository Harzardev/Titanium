package dev.titanium.far;

import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.GenerationChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.ticks.ProtoChunkTicks;

final class Draft extends ProtoChunk {
   private final ServerLevel level;
   private final boolean writable;
   private final LevelHeightAccessor range;

   Draft(ChunkPos pos, ServerLevel level, LevelHeightAccessor range, PalettedContainerFactory containers, LevelChunkSection[] sections, boolean writable) {
      super(pos, UpgradeData.EMPTY, sections, new ProtoChunkTicks<>(), new ProtoChunkTicks<>(), level, containers, null);
      this.level = level;
      this.writable = writable;
      this.range = range;
      this.setPersistedStatus(ChunkStatus.STRUCTURE_REFERENCES);
   }

   @Override
   public LevelHeightAccessor getHeightAccessorForGeneration() {
      return this.range == null ? this : this.range;
   }

   @Override
   public BlockState setBlockState(BlockPos pos, BlockState state, int flags) {
      return this.writable ? super.setBlockState(pos, state, flags) : Blocks.AIR.defaultBlockState();
   }

   @Override
   public Holder<Biome> getBiome(int x, int y, int z) {
      return this.getPersistedStatus().isOrAfter(ChunkStatus.BIOMES) ? super.getBiome(x, y, z) : this.level.getUncachedBiome(x, y, z);
   }

   static final class Slot extends GenerationChunkHolder {
      private final Draft draft;

      Slot(ChunkPos pos, Draft draft) {
         super(pos);
         this.draft = draft;
      }

      @Override
      public ChunkAccess getChunkIfPresentUnchecked(ChunkStatus status) {
         return this.draft;
      }

      @Override
      public ChunkAccess getLatestChunk() {
         return this.draft;
      }

      @Override
      protected void addSaveDependency(CompletableFuture<?> sync) {
      }

      @Override
      public int getTicketLevel() {
         return 0;
      }

      @Override
      public int getQueueLevel() {
         return 0;
      }
   }
}
