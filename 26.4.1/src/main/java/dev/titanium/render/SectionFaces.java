package dev.titanium.render;

import com.mojang.blaze3d.vertex.MeshData;
import dev.titanium.core.config.Option;
import dev.titanium.core.geometry.FaceClassifier;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.lwjgl.system.MemoryUtil;

public final class SectionFaces {
   private static final int QUAD_INDEX_OFFSET = 20;
   private static final boolean FACING = Option.FACING_CULL.on();
   private static final boolean PIECES = Option.HIDDEN_TERRAIN.on() && Option.SMALL_PIECES.on();

   private SectionFaces() {
   }

   public static void process(MeshData mesh, ChunkSectionLayer layer) {
      ByteBuffer buffer = mesh.vertexBuffer();
      int faces = mesh.drawState().vertexCount() >> 2;
      ((BinnedMesh) mesh).titanium$setBins(
         FaceClassifier.get().process(
            MemoryUtil.memAddress(buffer), buffer.remaining(), faces,
            layer.vertexBufferFaceSize(), layer.vertexBufferBakedFaceSize(), QUAD_INDEX_OFFSET, FACING && !layer.translucent(), PIECES && !layer.translucent()
         )
      );
      if (CompactCorners.isActive()) {
         ((BinnedMesh) mesh).titanium$setCorners(CompactCorners.pack(MemoryUtil.memAddress(buffer), buffer.remaining(), faces, layer));
      }
   }
}
