package dev.titanium.building;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

record Region(BlockPos from, BlockPos to) {
   static Region of(BlockPos first, BlockPos second) {
      return new Region(
         new BlockPos(Math.min(first.getX(), second.getX()), Math.min(first.getY(), second.getY()), Math.min(first.getZ(), second.getZ())),
         new BlockPos(Math.max(first.getX(), second.getX()), Math.max(first.getY(), second.getY()), Math.max(first.getZ(), second.getZ()))
      );
   }

   int width() {
      return this.to.getX() - this.from.getX() + 1;
   }

   int height() {
      return this.to.getY() - this.from.getY() + 1;
   }

   int depth() {
      return this.to.getZ() - this.from.getZ() + 1;
   }

   long blocks() {
      return (long) this.width() * this.height() * this.depth();
   }

   AABB box() {
      return new AABB(this.from.getX(), this.from.getY(), this.from.getZ(), this.to.getX() + 1.0, this.to.getY() + 1.0, this.to.getZ() + 1.0);
   }
}
