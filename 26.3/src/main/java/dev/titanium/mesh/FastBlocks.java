package dev.titanium.mesh;

import com.mojang.blaze3d.vertex.QuadInstance;
import dev.titanium.core.TitaniumCore;
import dev.titanium.shaders.ColorSplit;
import dev.titanium.textures.JoinedGrass;
import dev.titanium.textures.ThinLeaves;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

final class FastBlocks {
   private static final String FABRIC = "net.fabricmc.fabric.impl.client.indigo.";
   private static final Direction[] SIDES = Direction.values();
   private static final int[][] AROUND = {
      {BlockBox.WEST, BlockBox.EAST, BlockBox.NORTH, BlockBox.SOUTH},
      {BlockBox.EAST, BlockBox.WEST, BlockBox.NORTH, BlockBox.SOUTH},
      {BlockBox.UP, BlockBox.DOWN, BlockBox.EAST, BlockBox.WEST},
      {BlockBox.WEST, BlockBox.EAST, BlockBox.DOWN, BlockBox.UP},
      {BlockBox.UP, BlockBox.DOWN, BlockBox.NORTH, BlockBox.SOUTH},
      {BlockBox.DOWN, BlockBox.UP, BlockBox.NORTH, BlockBox.SOUTH}
   };
   private static final int[] STEP = {BlockBox.DOWN, BlockBox.UP, BlockBox.NORTH, BlockBox.SOUTH, BlockBox.WEST, BlockBox.EAST};
   private static final int NO_TINT = -1;
   private static final int BOTH = 0xFF00FF;
   private static final int LOW = 0xFFFF;
   private static volatile Boolean usable;
   private final BlockBox box;
   private final QuadInstance instance = new QuadInstance();
   private final RandomSource random = RandomSource.createThreadLocalInstance(0L);
   private int tintIndex;
   private int tintColor;
   private int firstShade;
   private int secondShade;
   private int thirdShade;
   private int fourthShade;
   private int firstLight;
   private int secondLight;
   private int thirdLight;
   private int fourthLight;

   FastBlocks(BlockBox box) {
      this.box = box;
   }

   private static boolean usable() {
      Boolean known = usable;
      if (known == null) {
         known = matches();
         usable = known;
         if (!known) {
            TitaniumCore.LOGGER.info("Titanium leaves full blocks to the installed block renderer");
         }
      }
      return known;
   }

   private static boolean matches() {
      try {
         if (!Renderer.get().getClass().getName().startsWith(FABRIC)) {
            return false;
         }
         Class<?> settings = Class.forName(FABRIC + "Indigo");
         String mode = String.valueOf(settings.getField("AMBIENT_OCCLUSION_MODE").get(null));
         return (mode.equals("HYBRID") || mode.equals("EMULATE")) && settings.getField("FIX_SMOOTH_LIGHTING_OFFSET").getBoolean(null)
            && settings.getField("FIX_MEAN_LIGHT_CALCULATION").getBoolean(null);
      } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
         return false;
      }
   }

   boolean draw(BlockAndTintGetter level, BlockPos pos, BlockState state, BlockQuadOutput output, BlockQuadOutput opaque) {
      if (ColorSplit.isActive() || !usable()) {
         return false;
      }
      FastModel model = BlockTraits.fast(state);
      if (model == FastModel.NONE) {
         return false;
      }
      BlockBox box = this.box;
      BlockState[] states = box.states;
      int at = box.inside(pos), visible = 0;
      for (int side = 0; side < STEP.length; side++) {
         BlockState other = states[at + STEP[side]];
         if (!BlockTraits.isSolid(other) && Block.shouldRenderFace(state, other, SIDES[side])) {
            visible |= 1 << side;
         }
      }
      int solid = 0;
      if (model.wrapper instanceof JoinedGrass grass) {
         if (grass.isJoined(level, pos, state, visible)) {
            return false;
         }
      } else if (model.wrapper instanceof ThinLeaves && ThinLeaves.isThin()) {
         for (int side = 0; side < STEP.length; side++) {
            if ((visible >> side & 1) != 0 && ThinLeaves.isLeaves(states[at + STEP[side]])) {
               BlockState next = level.getBlockState(pos.relative(SIDES[side], 2));
               if (ThinLeaves.isLeaves(next) || next.isSolidRender()) {
                  visible &= ~(1 << side);
               } else {
                  solid |= 1 << side;
               }
            }
         }
      }
      if (visible == 0) {
         return true;
      }
      FastModel.Face[][] faces = model.choose(this.random, state.getSeed(pos));
      float x = pos.getX() & 15, y = pos.getY() & 15, z = pos.getZ() & 15;
      this.tintIndex = NO_TINT;
      for (int side = 0; side < STEP.length; side++) {
         FastModel.Face[] list = faces[side];
         if ((visible >> side & 1) == 0 || list.length == 0) {
            continue;
         }
         BlockQuadOutput target = (solid >> side & 1) != 0 ? opaque : output;
         this.shade(level, state, at, side);
         for (FastModel.Face face : list) {
            this.assign(face);
            if (face.tint() != NO_TINT) {
               this.instance.multiplyColor(this.tint(level, pos, state, model, face.tint()));
            }
            target.put(x, y, z, face.quad(), this.instance);
         }
      }
      return true;
   }

   private int tint(BlockAndTintGetter level, BlockPos pos, BlockState state, FastModel model, int index) {
      if (this.tintIndex != index) {
         BlockTintSource source = model.tints.get(index);
         this.tintIndex = index;
         this.tintColor = source.colorInWorld(state, level, pos);
      }
      return this.tintColor;
   }

   private void assign(FastModel.Face face) {
      QuadInstance instance = this.instance;
      instance.setColor(face.first(), this.firstShade);
      instance.setColor(face.second(), this.secondShade);
      instance.setColor(face.third(), this.thirdShade);
      instance.setColor(face.fourth(), this.fourthShade);
      instance.setLightCoords(face.first(), this.firstLight);
      instance.setLightCoords(face.second(), this.secondLight);
      instance.setLightCoords(face.third(), this.thirdLight);
      instance.setLightCoords(face.fourth(), this.fourthLight);
   }

   private void shade(BlockAndTintGetter level, BlockState state, int at, int side) {
      BlockBox box = this.box;
      BlockState[] states = box.states;
      int front = at + STEP[side], n0 = AROUND[side][0], n1 = AROUND[side][1], n2 = AROUND[side][2], n3 = AROUND[side][3];
      BlockState s0 = states[front + n0], s1 = states[front + n1], s2 = states[front + n2], s3 = states[front + n3];
      int l0 = box.light(level, s0, front + n0), l1 = box.light(level, s1, front + n1), l2 = box.light(level, s2, front + n2), l3 = box.light(level, s3, front + n3);
      float a0 = box.shade(level, s0, front + n0), a1 = box.shade(level, s1, front + n1), a2 = box.shade(level, s2, front + n2), a3 = box.shade(level, s3, front + n3);
      boolean c0 = s0.isLightPermeable(), c1 = s1.isLightPermeable(), c2 = s2.isLightPermeable(), c3 = s3.isLightPermeable();
      float a02 = a0, a03 = a0, a12 = a1, a13 = a1;
      int l02 = l0, l03 = l0, l12 = l1, l13 = l1;
      boolean c02 = false, c03 = false, c12 = false, c13 = false;
      if (c2 || c0) {
         int corner = front + n0 + n2;
         BlockState other = states[corner];
         a02 = box.shade(level, other, corner);
         l02 = box.light(level, other, corner);
         c02 = other.isLightPermeable();
      }
      if (c3 || c0) {
         int corner = front + n0 + n3;
         BlockState other = states[corner];
         a03 = box.shade(level, other, corner);
         l03 = box.light(level, other, corner);
         c03 = other.isLightPermeable();
      }
      if (c2 || c1) {
         int corner = front + n1 + n2;
         BlockState other = states[corner];
         a12 = box.shade(level, other, corner);
         l12 = box.light(level, other, corner);
         c12 = other.isLightPermeable();
      }
      if (c3 || c1) {
         int corner = front + n1 + n3;
         BlockState other = states[corner];
         a13 = box.shade(level, other, corner);
         l13 = box.light(level, other, corner);
         c13 = other.isLightPermeable();
      }
      BlockState facing = states[front];
      boolean open = !facing.isSolidRender(), clear = open ? facing.isLightPermeable() : state.isLightPermeable();
      int light = open ? box.light(level, facing, front) : box.light(level, state, at);
      float middle = box.shade(level, facing, front), bright = level.cardinalLighting().byFace(SIDES[side]);
      this.firstShade = ARGB.scaleRGB(-1, (a3 + a0 + a03 + middle) * 0.25F * bright);
      this.secondShade = ARGB.scaleRGB(-1, (a2 + a0 + a02 + middle) * 0.25F * bright);
      this.thirdShade = ARGB.scaleRGB(-1, (a2 + a1 + a12 + middle) * 0.25F * bright);
      this.fourthShade = ARGB.scaleRGB(-1, (a3 + a1 + a13 + middle) * 0.25F * bright);
      this.firstLight = mean(l3, l0, l03, light, c3, c0, c03, clear);
      this.secondLight = mean(l2, l0, l02, light, c2, c0, c02, clear);
      this.thirdLight = mean(l2, l1, l12, light, c2, c1, c12, clear);
      this.fourthLight = mean(l3, l1, l13, light, c3, c1, c13, clear);
   }

   private static int mean(int a, int b, int c, int d, boolean clearA, boolean clearB, boolean clearC, boolean clearD) {
      int block = LOW + 1, sky = LOW + 1;
      if (clearA) {
         block = a & LOW;
         sky = a >>> 16;
      }
      if (clearB) {
         block = Math.min(block, b & LOW);
         sky = Math.min(sky, b >>> 16);
      }
      if (clearC) {
         block = Math.min(block, c & LOW);
         sky = Math.min(sky, c >>> 16);
      }
      if (clearD) {
         block = Math.min(block, d & LOW);
         sky = Math.min(sky, d >>> 16);
      }
      block &= LOW;
      sky &= LOW;
      return raise(a, block, sky) + raise(b, block, sky) + raise(c, block, sky) + raise(d, block, sky) >> 2 & BOTH;
   }

   private static int raise(int light, int block, int sky) {
      return Math.max(light >>> 16, sky) << 16 | Math.max(light & LOW, block);
   }
}
