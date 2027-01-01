package dev.titanium.shaders;

import com.mojang.renderpearl.api.GpuFormat;
import java.util.Map;
import org.joml.Vector4f;

public final class ColorBuffer {
   private static final Map<String, GpuFormat> FORMATS = Map.ofEntries(
      Map.entry("R8", GpuFormat.R8_UNORM), Map.entry("RG8", GpuFormat.RG8_UNORM), Map.entry("RGB8", GpuFormat.RGBA8_UNORM), Map.entry("RGBA8", GpuFormat.RGBA8_UNORM),
      Map.entry("R8_SNORM", GpuFormat.R8_SNORM), Map.entry("RG8_SNORM", GpuFormat.RG8_SNORM), Map.entry("RGB8_SNORM", GpuFormat.RGBA8_SNORM),
      Map.entry("RGBA8_SNORM", GpuFormat.RGBA8_SNORM), Map.entry("R16", GpuFormat.R16_UNORM), Map.entry("RG16", GpuFormat.RG16_UNORM),
      Map.entry("RGB16", GpuFormat.RGBA16_UNORM), Map.entry("RGBA16", GpuFormat.RGBA16_UNORM), Map.entry("R16_SNORM", GpuFormat.R16_SNORM),
      Map.entry("RG16_SNORM", GpuFormat.RG16_SNORM), Map.entry("RGB16_SNORM", GpuFormat.RGBA16_SNORM), Map.entry("RGBA16_SNORM", GpuFormat.RGBA16_SNORM),
      Map.entry("R16F", GpuFormat.R16_FLOAT), Map.entry("RG16F", GpuFormat.RG16_FLOAT), Map.entry("RGB16F", GpuFormat.RGBA16_FLOAT),
      Map.entry("RGBA16F", GpuFormat.RGBA16_FLOAT), Map.entry("R32F", GpuFormat.R32_FLOAT), Map.entry("RG32F", GpuFormat.RG32_FLOAT),
      Map.entry("RGB32F", GpuFormat.RGBA32_FLOAT), Map.entry("RGBA32F", GpuFormat.RGBA32_FLOAT), Map.entry("R8UI", GpuFormat.R8_UINT),
      Map.entry("RG8UI", GpuFormat.RG8_UINT), Map.entry("RGB8UI", GpuFormat.RGBA8_UINT), Map.entry("RGBA8UI", GpuFormat.RGBA8_UINT),
      Map.entry("R16UI", GpuFormat.R16_UINT), Map.entry("RG16UI", GpuFormat.RG16_UINT), Map.entry("RGB16UI", GpuFormat.RGBA16_UINT),
      Map.entry("RGBA16UI", GpuFormat.RGBA16_UINT), Map.entry("R32UI", GpuFormat.R32_UINT), Map.entry("RG32UI", GpuFormat.RG32_UINT),
      Map.entry("RGB32UI", GpuFormat.RGBA32_UINT), Map.entry("RGBA32UI", GpuFormat.RGBA32_UINT), Map.entry("R8I", GpuFormat.R8_SINT),
      Map.entry("RGBA8I", GpuFormat.RGBA8_SINT), Map.entry("R16I", GpuFormat.R16_SINT), Map.entry("RGBA16I", GpuFormat.RGBA16_SINT),
      Map.entry("R32I", GpuFormat.R32_SINT), Map.entry("RGBA32I", GpuFormat.RGBA32_SINT), Map.entry("RGB10_A2", GpuFormat.RGB10A2_UNORM),
      Map.entry("RGB5_A1", GpuFormat.RGBA8_UNORM), Map.entry("RGB565", GpuFormat.RGBA8_UNORM), Map.entry("R3_G3_B2", GpuFormat.RGBA8_UNORM),
      Map.entry("R11F_G11F_B10F", GpuFormat.RG11B10_FLOAT), Map.entry("RGB9_E5", GpuFormat.RGBA16_FLOAT)
   );
   public final String name;
   public final GpuFormat format;
   public final boolean cleared;
   public final Vector4f clearColor;
   private final PackTexture[] sides = new PackTexture[2];
   private final int width;
   private final int height;
   private final int mipLevels;
   private int current;
   private PackTexture snapshot;

   public ColorBuffer(String name, GpuFormat format, int width, int height, boolean mipmapped, boolean cleared, Vector4f clearColor) {
      this.name = name;
      this.format = format;
      this.width = width;
      this.height = height;
      this.mipLevels = mipmapped ? 32 - Integer.numberOfLeadingZeros(Math.min(width, height)) : 1;
      this.cleared = cleared;
      this.clearColor = clearColor;
   }

   public static GpuFormat format(String name) {
      return FORMATS.getOrDefault(name, GpuFormat.RGBA8_UNORM);
   }

   private PackTexture side(int index) {
      if (this.sides[index] == null) {
         this.sides[index] = new PackTexture(this.name, this.format, this.width, this.height, this.mipLevels);
      }
      return this.sides[index];
   }

   public PackTexture current() {
      return this.side(this.current);
   }

   public PackTexture other() {
      return this.side(1 - this.current);
   }

   public void flip() {
      this.current = 1 - this.current;
   }

   public PackTexture snapshot() {
      if (this.snapshot == null) {
         this.snapshot = new PackTexture(this.name + " copy", this.format, this.width, this.height, 1);
      }
      return this.snapshot;
   }

   public int width() {
      return this.width;
   }

   public int height() {
      return this.height;
   }

   public boolean isInteger() {
      return this.format.name().endsWith("INT");
   }
}
