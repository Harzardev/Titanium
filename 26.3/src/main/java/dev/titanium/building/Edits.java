package dev.titanium.building;

import com.mojang.logging.LogUtils;
import dev.titanium.worlds.Backups;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import org.slf4j.Logger;

final class Edits {
   static final long MOST_BLOCKS = 4_000_000L;
   private static final Logger LOGGER = LogUtils.getLogger();
   private static final long BIG = 32_768L;
   private static final long BACKUP_PAUSE = 600_000L;
   private static final long TICK_NANOS = 25_000_000L;
   private static final int STEPS = 256;
   private static final int LONGEST_HISTORY = 20;
   private static final long MOST_REMEMBERED = 8_000_000L;
   private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS
      | Block.UPDATE_SKIP_ON_PLACE;
   private static final Deque<Change> DONE = new ArrayDeque<>();
   private static final Deque<Change> UNDONE = new ArrayDeque<>();
   private static Job job;
   private static volatile long backedUpAt;
   private static volatile int percent = -1;
   private static volatile int undoable;
   private static volatile int redoable;

   private Edits() {
   }

   enum Shape {
      ALL,
      WALLS,
      SHELL
   }

   private static final class Change {
      final ResourceKey<Level> dimension;
      final LongList places = new LongArrayList();
      final List<BlockState> states = new ArrayList<>();
      final Long2ObjectMap<CompoundTag> contents = new Long2ObjectOpenHashMap<>();

      Change(ResourceKey<Level> dimension) {
         this.dimension = dimension;
      }
   }

   private abstract static class Job {
      final ServerLevel level;
      final long total;
      final Change before;
      long at;

      Job(ServerLevel level, long total) {
         this.level = level;
         this.total = total;
         this.before = new Change(level.dimension());
      }

      abstract void step(long index);

      void finish() {
         if (!this.before.places.isEmpty()) {
            UNDONE.clear();
            remember(DONE, this.before);
            tell(Component.translatable("titanium.building.changed", String.format("%,d", this.before.places.size())));
         } else {
            tell(Component.translatable("titanium.building.nothing"));
         }
      }

      void put(BlockPos place, BlockState state, CompoundTag content) {
         if (this.level.isOutsideBuildHeight(place)) {
            return;
         }
         BlockState old = this.level.getBlockState(place);
         if (old == state && content == null && !old.hasBlockEntity()) {
            return;
         }
         BlockPos fixed = place.immutable();
         BlockEntity entity = old.hasBlockEntity() ? this.level.getBlockEntity(fixed) : null;
         if (entity != null) {
            this.before.contents.put(fixed.asLong(), save(this.level, entity));
         }
         this.before.places.add(fixed.asLong());
         this.before.states.add(old);
         if (entity != null && old == state) {
            this.level.removeBlockEntity(fixed);
         }
         this.level.setBlock(fixed, state, QUIET);
         if (content != null) {
            BlockEntity fresh = this.level.getBlockEntity(fixed);
            if (fresh != null) {
               try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(LOGGER)) {
                  fresh.loadWithComponents(TagValueInput.create(problems.forChild(fresh.problemPath()), this.level.registryAccess(), content));
               }
               fresh.setChanged();
               this.level.sendBlockUpdated(fixed, state, state, Block.UPDATE_CLIENTS);
            }
         }
      }
   }

   static void register() {
      ServerTickEvents.END_SERVER_TICK.register(Edits::tick);
      ServerLifecycleEvents.SERVER_STOPPED.register(server -> clear());
   }

   private static void clear() {
      job = null;
      percent = -1;
      backedUpAt = 0L;
      DONE.clear();
      UNDONE.clear();
      undoable = 0;
      redoable = 0;
   }

   private static void tick(MinecraftServer server) {
      Job current = job;
      if (current == null) {
         return;
      }
      long end = System.nanoTime() + TICK_NANOS;
      try {
         while (current.at < current.total && System.nanoTime() < end) {
            for (int i = 0; i < STEPS && current.at < current.total; i++) {
               current.step(current.at++);
            }
         }
         if (current.at >= current.total) {
            job = null;
            percent = -1;
            current.finish();
         } else {
            percent = (int) (current.at * 100L / current.total);
         }
      } catch (RuntimeException e) {
         LOGGER.warn("Titanium stopped a world edit", e);
         job = null;
         percent = -1;
         current.finish();
      }
      undoable = DONE.size();
      redoable = UNDONE.size();
   }

   static int percent() {
      return percent;
   }

   static int undoable() {
      return undoable;
   }

   static int redoable() {
      return redoable;
   }

   static boolean isAllowed(MinecraftServer server, ServerPlayer player) {
      return server.isSingleplayer() && !server.isPublished() && player != null && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
   }

   private static void remember(Deque<Change> history, Change change) {
      history.push(change);
      long blocks = 0L;
      int kept = 0;
      for (Change old : history) {
         blocks += old.places.size();
         if (kept > 0 && (blocks > MOST_REMEMBERED || kept >= LONGEST_HISTORY)) {
            break;
         }
         kept++;
      }
      while (history.size() > kept) {
         history.removeLast();
      }
   }

   private static void tell(Component text) {
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.execute(() -> {
         if (minecraft.player != null) {
            minecraft.player.sendOverlayMessage(text);
         }
      });
   }

   private interface Start {
      Job of(ServerLevel level);
   }

   private static void begin(long blocks, Start start) {
      Minecraft minecraft = Minecraft.getInstance();
      MinecraftServer server = minecraft.getSingleplayerServer();
      if (server == null || minecraft.player == null) {
         return;
      }
      if (blocks > MOST_BLOCKS) {
         tell(Component.translatable("titanium.building.too_big", String.format("%,d", MOST_BLOCKS)));
         return;
      }
      UUID id = minecraft.player.getUUID();
      Runnable work = () -> {
         ServerPlayer player = server.getPlayerList().getPlayer(id);
         if (!isAllowed(server, player)) {
            tell(Component.translatable("titanium.building.not_allowed"));
         } else if (job != null) {
            tell(Component.translatable("titanium.building.busy"));
         } else {
            job = start.of(player.level());
         }
      };
      long now = System.currentTimeMillis();
      if (blocks >= BIG && now - backedUpAt >= BACKUP_PAUSE) {
         backedUpAt = now;
         tell(Component.translatable("titanium.building.backup"));
         Backups.now(server, Backups.Reason.EDITING).thenAccept(saved -> {
            if (saved) {
               server.execute(work);
            } else {
               tell(Component.translatable("titanium.building.no_backup"));
            }
         });
      } else {
         server.execute(work);
      }
   }

   private static CompoundTag save(ServerLevel level, BlockEntity entity) {
      CompoundTag content = entity.saveWithFullMetadata(level.registryAccess());
      content.remove("x");
      content.remove("y");
      content.remove("z");
      return content;
   }

   private static BlockPos place(Region region, long index) {
      int width = region.width(), depth = region.depth();
      long layer = (long) width * depth;
      int y = (int) (index / layer), rest = (int) (index % layer);
      return region.from().offset(rest % width, y, rest / width);
   }

   static void fill(Region region, BlockState state, Shape shape) {
      begin(region.blocks(), level -> new Job(level, region.blocks()) {
         @Override
         void step(long index) {
            BlockPos place = place(region, index);
            boolean side = place.getX() == region.from().getX() || place.getX() == region.to().getX() || place.getZ() == region.from().getZ() || place.getZ() == region.to().getZ();
            boolean end = place.getY() == region.from().getY() || place.getY() == region.to().getY();
            if (shape == Shape.ALL || side || shape == Shape.SHELL && end) {
               this.put(place, state, null);
            }
         }
      });
   }

   static void replace(Region region, Block wanted, BlockState state) {
      begin(region.blocks(), level -> new Job(level, region.blocks()) {
         @Override
         void step(long index) {
            BlockPos place = place(region, index);
            BlockState old = this.level.getBlockState(place);
            if (wanted == null ? !old.isAir() : old.is(wanted)) {
               this.put(place, state, null);
            }
         }
      });
   }

   static void copy(Region region, boolean cut, Consumer<Clip> result) {
      begin(region.blocks(), level -> new Job(level, region.blocks()) {
         private final Clip clip = new Clip(region.width(), region.height(), region.depth());

         @Override
         void step(long index) {
            BlockPos place = place(region, index);
            BlockState state = this.level.isOutsideBuildHeight(place) ? Blocks.AIR.defaultBlockState() : this.level.getBlockState(place);
            this.clip.states()[(int) index] = state;
            BlockEntity entity = state.hasBlockEntity() ? this.level.getBlockEntity(place) : null;
            if (entity != null) {
               this.clip.contents().put((int) index, save(this.level, entity));
            }
            if (cut) {
               this.put(place, Blocks.AIR.defaultBlockState(), null);
            }
         }

         @Override
         void finish() {
            if (cut) {
               super.finish();
            } else {
               tell(Component.translatable("titanium.building.copied", String.format("%,d", region.blocks())));
            }
            Minecraft.getInstance().execute(() -> result.accept(this.clip));
         }
      });
   }

   static void paste(Clip clip, BlockPos middle, boolean air) {
      Region region = clip.at(middle);
      begin(region.blocks(), level -> new Job(level, region.blocks()) {
         @Override
         void step(long index) {
            BlockState state = clip.states()[(int) index];
            if (state != null && (air || !state.isAir())) {
               this.put(place(region, index), state, clip.contents().get((int) index));
            }
         }
      });
   }

   static void undo(boolean redo) {
      begin(0L, level -> {
         Deque<Change> from = redo ? UNDONE : DONE, to = redo ? DONE : UNDONE;
         Change change = from.poll();
         if (change == null) {
            tell(Component.translatable(redo ? "titanium.building.no_redo" : "titanium.building.no_undo"));
            return null;
         }
         ServerLevel place = level.getServer().getLevel(change.dimension);
         return new Job(place == null ? level : place, change.places.size()) {
            @Override
            void step(long index) {
               int last = (int) (this.total - 1L - index);
               long at = change.places.getLong(last);
               this.put(BlockPos.of(at), change.states.get(last), change.contents.get(at));
            }

            @Override
            void finish() {
               remember(to, this.before);
               tell(Component.translatable(redo ? "titanium.building.redone" : "titanium.building.undone", String.format("%,d", change.places.size())));
            }
         };
      });
   }
}
