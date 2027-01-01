package dev.titanium.building;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

record Clip(int width, int height, int depth, BlockState[] states, Int2ObjectMap<CompoundTag> contents) {
   Clip(int width, int height, int depth) {
      this(width, height, depth, new BlockState[width * height * depth], new Int2ObjectOpenHashMap<>());
   }

   int index(int x, int y, int z) {
      return (y * this.depth + z) * this.width + x;
   }

   private interface Move {
      int index(Clip target, int x, int y, int z);
   }

   private Clip moved(Clip target, Move move, UnaryOperator<BlockState> change) {
      for (int y = 0, from = 0; y < this.height; y++) {
         for (int z = 0; z < this.depth; z++) {
            for (int x = 0; x < this.width; x++, from++) {
               int to = move.index(target, x, y, z);
               BlockState state = this.states[from];
               target.states[to] = state == null ? null : change.apply(state);
               CompoundTag content = this.contents.get(from);
               if (content != null) {
                  target.contents.put(to, content);
               }
            }
         }
      }
      return target;
   }

   Clip turned() {
      return this.moved(new Clip(this.depth, this.height, this.width), (target, x, y, z) -> target.index(this.depth - 1 - z, y, x), state -> state.rotate(Rotation.CLOCKWISE_90));
   }

   Clip flipped() {
      return this.moved(new Clip(this.width, this.height, this.depth), (target, x, y, z) -> target.index(this.width - 1 - x, y, z), state -> state.mirror(Mirror.FRONT_BACK));
   }

   Region at(BlockPos middle) {
      BlockPos from = middle.offset(-this.width / 2, 0, -this.depth / 2);
      return new Region(from, from.offset(this.width - 1, this.height - 1, this.depth - 1));
   }
}
