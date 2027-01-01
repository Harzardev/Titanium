package dev.titanium.render;

import com.mojang.blaze3d.vertex.TlsfAllocator;
import net.minecraft.client.renderer.chunk.SectionMesh;

public interface TitaniumMesh {
   SectionMesh.SectionDraw titanium$draw(int layer);

   FaceList titanium$faces(int layer);

   TlsfAllocator.Allocation titanium$allocation(int slot);

   float[] titanium$bounds();

   Pieces titanium$pieces();

   int titanium$phase();

   boolean titanium$hidden();

   void titanium$setHidden(boolean hidden);

   void titanium$setAllocation(int slot, TlsfAllocator.Allocation allocation);
}
