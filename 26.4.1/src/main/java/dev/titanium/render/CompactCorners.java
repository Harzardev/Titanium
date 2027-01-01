package dev.titanium.render;

import com.mojang.renderpearl.api.pipeline.ShaderType;
import dev.titanium.core.config.Option;
import dev.titanium.core.TitaniumCore;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.lwjgl.system.MemoryUtil;

public final class CompactCorners {
   public static final int CORNER_BYTES = 16;
   public static final int STEPS = 2048;
   public static final int LOWEST = 8;
   private static final int FACE_BYTES = CORNER_BYTES * 4;
   private static final int UV_STEPS = 65536;
   private static final boolean ENABLED = Option.COMPACT_CORNERS.on();
   private static final String START = "VertexData decodeVertex(usamplerBuffer vertexBuffer, ivec2 vertexBufferOffsets, int vertexID) {";
   private static final String END = "return VertexData(position, color, UV0, UV2);";
   private static final String DECODE = START + """

          uvec4 corner = texelFetch(vertexBuffer, vertexBufferOffsets.x + vertexID);
          vec3 position = vec3(corner.x & 0xFFFFu, corner.x >> 16u, corner.y & 0xFFFFu) * (1.0 / STEPS.0) - LOWEST.0;
          vec4 shade = unpackUnorm(corner.z);
          vec4 color = vec4(shade.yzw * shade.x, 1.0);
          vec2 UV0 = vec2(corner.w & 0xFFFFu, corner.w >> 16u) * (1.0 / 65536.0);
          vec2 UV2 = unpackUnorm(corner.y >> 16u).xy;
      """.replace("STEPS", Integer.toString(STEPS)).replace("LOWEST", Integer.toString(LOWEST));
   private static final int[] OFFSETS = new int[256];
   private static final ThreadLocal<int[]> CORNERS = ThreadLocal.withInitial(() -> new int[1024]);
   private static volatile boolean active;

   static {
      for (int i = 0; i < OFFSETS.length; i++) {
         OFFSETS[i] = Math.round((i - 7) / 15.0F * STEPS) + LOWEST * STEPS;
      }
   }

   private CompactCorners() {
   }

   public static boolean isActive() {
      return active;
   }

   public static void reloaded(String source) {
      boolean now = ENABLED && accepts(source);
      if (ENABLED && !now) {
         TitaniumCore.LOGGER.info("Titanium keeps the original corner format because a resource pack changes the terrain shader");
      }
      if (now != active) {
         active = now;
         Minecraft minecraft = Minecraft.getInstance();
         if (minecraft.level != null) {
            minecraft.levelExtractor.allChanged();
         }
      }
   }

   private static boolean accepts(String source) {
      if (source == null) {
         return false;
      }
      int start = source.indexOf(START), end = source.indexOf(END);
      return start > 0 && end > start && source.contains("BufferStartOffsets, gl_VertexIndex)");
   }

   public static String rewrite(ShaderType type, String source) {
      if (type != ShaderType.VERTEX || !ENABLED || !accepts(source)) {
         return source;
      }
      return source.substring(0, source.indexOf(START)) + DECODE + "    " + source.substring(source.indexOf(END));
   }

   static ByteBuffer pack(long address, long length, int faces, ChunkSectionLayer layer) {
      int faceSize = layer.vertexBufferFaceSize(), quadSize = layer.vertexBufferBakedFaceSize(), step = quadSize >> 2;
      long quadStart = address + (long) faces * faceSize;
      int quads = (int) ((length - (long) faces * faceSize) / quadSize);
      int[] corners = CORNERS.get();
      if (corners.length < quads * 16) {
         corners = new int[Math.max(quads * 16, corners.length * 2)];
         CORNERS.set(corners);
      }
      for (int i = 0, at = 0; i < quads * 4; i++, at += 4) {
         long p = quadStart + (long) i * step;
         corners[at] = steps(MemoryUtil.memGetFloat(p));
         corners[at + 1] = steps(MemoryUtil.memGetFloat(p + 4L));
         corners[at + 2] = steps(MemoryUtil.memGetFloat(p + 8L));
         corners[at + 3] = texture(MemoryUtil.memGetFloat(p + 12L)) | texture(MemoryUtil.memGetFloat(p + 16L)) << 16;
      }
      ByteBuffer result = MemoryUtil.memAlloc(faces * FACE_BYTES);
      long out = MemoryUtil.memAddress(result);
      for (int face = 0; face < faces; face++) {
         long p = address + (long) face * faceSize;
         int block = MemoryUtil.memGetInt(p), color = MemoryUtil.memGetInt(p + 4L) & 0xFFFFFF00, bright = MemoryUtil.memGetInt(p + 8L);
         long light = MemoryUtil.memGetLong(p + 12L);
         int x = OFFSETS[block & 255], y = OFFSETS[block >> 8 & 255], z = OFFSETS[block >> 16 & 255];
         int at = MemoryUtil.memGetInt(p + 20L) * 16;
         for (int corner = 0; corner < 4; corner++, at += 4, out += CORNER_BYTES) {
            MemoryUtil.memPutInt(out, limit(corners[at] + x) | limit(corners[at + 1] + y) << 16);
            MemoryUtil.memPutInt(out + 4L, limit(corners[at + 2] + z) | (int) (light >>> (corner << 4) & 0xFFFFL) << 16);
            MemoryUtil.memPutInt(out + 8L, color | bright >>> (corner << 3) & 255);
            MemoryUtil.memPutInt(out + 12L, corners[at + 3]);
         }
      }
      return result;
   }

   private static int steps(float value) {
      return Math.round(value * STEPS);
   }

   private static int texture(float value) {
      return Math.clamp(Math.round(value * UV_STEPS), 0, UV_STEPS - 1);
   }

   private static int limit(int value) {
      return value < 0 ? 0 : Math.min(value, 65535);
   }
}
