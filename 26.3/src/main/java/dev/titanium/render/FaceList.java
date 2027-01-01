package dev.titanium.render;

import com.mojang.blaze3d.vertex.TlsfAllocator;
import dev.titanium.core.geometry.FaceBins;

public final class FaceList {
   final FaceBins bins;
   FaceList seen;
   FaceList unseen;
   TlsfAllocator.Allocation allocation;
   boolean built;
   int mask;
   int pieces;
   int count;
   int generation;
   int lastUsed;
   int slot = -1;

   public FaceList(FaceBins bins) {
      this.bins = bins;
   }

   void split() {
      if (this.seen == null) {
         this.seen = new FaceList(this.bins);
         this.unseen = new FaceList(this.bins);
      }
   }
}
