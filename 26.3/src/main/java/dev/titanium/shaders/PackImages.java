package dev.titanium.shaders;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import dev.titanium.core.TitaniumCore;
import dev.titanium.shaders.glsl.Samplers;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryUtil;

final class PackImages {
   private static final String VOLUME = "TEXTURE_3D";
   private static final String FLAT = "TEXTURE_2D";
   private final ShaderPack pack;
   private final Map<String, Image> images = new HashMap<>();
   private final Image white = solid("white", GpuFormat.RGBA8_UNORM, 255, 255, 255, 255);
   private final Image black = solid("black", GpuFormat.RGBA8_UNORM, 0, 0, 0, 0);
   private final Image unsigned = solid("unsigned", GpuFormat.RGBA8_UINT, 0, 0, 0, 0);
   private final Image volume = image(PackTexture.volume("volume", GpuFormat.RGBA8_UNORM, 1, 1, 1, new byte[4]), true, false);

   PackImages(ShaderPack pack) {
      this.pack = pack;
      this.images.put("normals", solid("normals", GpuFormat.RGBA8_UNORM, 128, 128, 255, 255));
      Image noise = this.load("noise", pack.properties.get("texture.noise"));
      this.images.put("noisetex", noise != null ? noise : this.noise());
      pack.properties.startingWith("texture.").forEach((key, path) -> {
         int dot = key.indexOf('.');
         Image loaded = dot > 0 ? this.load(key, path) : null;
         if (loaded != null) {
            this.images.put(key(key.substring(0, dot), Samplers.buffer(key.substring(dot + 1))), loaded);
         }
      });
   }

   private static String key(String group, String name) {
      return group + "/" + name;
   }

   void refresh() {
      this.images.values().forEach(Image::view);
   }

   GpuTextureView white() {
      return this.white.view();
   }

   GpuTextureView black() {
      return this.black.view();
   }

   GpuTextureView unsigned() {
      return this.unsigned.view();
   }

   Image volume() {
      return this.volume;
   }

   Image named(String name) {
      return this.images.getOrDefault(name, this.black);
   }

   Image custom(String group, String name) {
      return this.images.get(key(group, name));
   }

   private static Image image(PackTexture texture, boolean blurred, boolean clamped) {
      return new Image(() -> texture.view, sampler(blurred, clamped));
   }

   private static GpuSampler sampler(boolean blurred, boolean clamped) {
      AddressMode address = clamped ? AddressMode.CLAMP_TO_EDGE : AddressMode.REPEAT;
      FilterMode filter = blurred ? FilterMode.LINEAR : FilterMode.NEAREST;
      return RenderSystem.getSamplerCache().getSampler(address, address, filter, filter, false);
   }

   private static Image solid(String name, GpuFormat format, int... texel) {
      byte[] bytes = new byte[texel.length];
      for (int i = 0; i < texel.length; i++) {
         bytes[i] = (byte) texel[i];
      }
      return image(PackTexture.filled(name, format, 1, 1, bytes), false, true);
   }

   private Image noise() {
      int size = Math.clamp((int) this.pack.number("noiseTextureResolution", 256.0), 16, 1024);
      byte[] random = new byte[size * size * 4];
      new Random(0L).nextBytes(random);
      return image(PackTexture.filled("noise", GpuFormat.RGBA8_UNORM, size, size, random), true, false);
   }

   private Image load(String name, String definition) {
      if (definition == null || definition.isBlank()) {
         return null;
      }
      String[] words = definition.trim().split("\\s+");
      try {
         if (words[0].contains(":")) {
            return resource(words[0]);
         }
         String path = words[0].startsWith("/") ? words[0].substring(1) : words[0];
         byte[] data = this.pack.files.bytes(path);
         if (data == null) {
            return null;
         }
         JsonObject meta = this.meta(path + ".mcmeta");
         boolean raw = words.length > 1;
         boolean blurred = flag(meta, "blur", raw), clamped = flag(meta, "clamp", raw);
         return image(raw ? raw(name, data, words) : png(name, data), blurred, clamped);
      } catch (IOException | RuntimeException e) {
         this.pack.problems.add("The image " + words[0] + " cannot be read");
         TitaniumCore.LOGGER.warn("Shader pack {}: the image {} cannot be read", this.pack.name, definition, e);
         return null;
      }
   }

   private static Image resource(String name) {
      Identifier id = Identifier.parse(name);
      return new Image(() -> Minecraft.getInstance().getTextureManager().getTexture(id).getTextureView(), sampler(false, false));
   }

   private JsonObject meta(String path) {
      String text = this.pack.files.text(path);
      try {
         JsonObject whole = text == null ? null : JsonParser.parseString(text).getAsJsonObject();
         return whole == null ? null : whole.getAsJsonObject("texture");
      } catch (JsonParseException | IllegalStateException e) {
         return null;
      }
   }

   private static boolean flag(JsonObject meta, String name, boolean fallback) {
      return meta != null && meta.has(name) ? meta.get(name).getAsBoolean() : fallback;
   }

   private static PackTexture png(String name, byte[] data) throws IOException {
      try (NativeImage image = NativeImage.read(new ByteArrayInputStream(data))) {
         byte[] pixels = new byte[image.getWidth() * image.getHeight() * 4];
         MemoryUtil.memByteBuffer(image.getPointer(), pixels.length).get(pixels);
         return PackTexture.filled(name, GpuFormat.RGBA8_UNORM, image.getWidth(), image.getHeight(), pixels);
      }
   }

   private static PackTexture raw(String name, byte[] data, String[] words) {
      boolean deep = words[1].equals(VOLUME);
      if (!deep && !words[1].equals(FLAT)) {
         throw new IllegalArgumentException(words[1] + " is not supported");
      }
      GpuFormat format = ColorBuffer.format(words[2]);
      int width = Integer.parseInt(words[3]), height = Integer.parseInt(words[4]), depth = deep ? Integer.parseInt(words[5]) : 1;
      String layout = words[deep ? 6 : 5], type = words[deep ? 7 : 6];
      int unit = switch (type) {
         case "UNSIGNED_BYTE", "BYTE" -> 1;
         case "UNSIGNED_SHORT", "SHORT", "HALF_FLOAT" -> 2;
         case "UNSIGNED_INT", "INT", "FLOAT" -> 4;
         default -> throw new IllegalArgumentException(type + " is not supported");
      };
      byte[] texels = layout.startsWith("RGB") && !layout.startsWith("RGBA") ? withAlpha(data, unit, type) : data;
      int expected = width * height * depth * format.blockSize();
      if (texels.length < expected) {
         throw new IllegalArgumentException("The image has " + texels.length + " bytes instead of " + expected);
      }
      return deep ? PackTexture.volume(name, format, width, height, depth, texels) : PackTexture.filled(name, format, width, height, texels);
   }

   private static byte[] withAlpha(byte[] data, int unit, String type) {
      int texels = data.length / (unit * 3);
      byte[] result = new byte[texels * unit * 4];
      ByteBuffer one = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN);
      one.putInt(type.equals("FLOAT") ? Float.floatToIntBits(1.0F) : type.equals("HALF_FLOAT") ? 0x3C00 : -1);
      for (int i = 0; i < texels; i++) {
         System.arraycopy(data, i * unit * 3, result, i * unit * 4, unit * 3);
         System.arraycopy(one.array(), 0, result, i * unit * 4 + unit * 3, unit);
      }
      return result;
   }

   record Image(Supplier<GpuTextureView> texture, GpuSampler sampler) {
      GpuTextureView view() {
         return this.texture.get();
      }
   }
}
