package dev.titanium.shaders;

import dev.titanium.core.TitaniumCore;
import dev.titanium.shaders.glsl.UniformTable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryUtil;

public final class PackUniforms {
   private static final String[][] KNOWN = {
      {"mat4", "gbufferModelView", "gbufferModelViewInverse", "gbufferProjection", "gbufferProjectionInverse", "gbufferPreviousModelView",
         "gbufferPreviousProjection", "shadowModelView", "shadowModelViewInverse", "shadowProjection", "shadowProjectionInverse", "titanium_CameraModelView",
         "titanium_CameraModelViewInverse", "titanium_ShadowModelView", "titanium_GlProjection"},
      {"vec3", "sunPosition", "moonPosition", "shadowLightPosition", "upPosition", "cameraPosition", "previousCameraPosition", "eyePosition",
         "relativeEyePosition", "playerLookVector", "playerBodyVector", "fogColor", "skyColor", "cameraPositionFract", "previousCameraPositionFract",
         "chunkOffset", "endFlashPosition", "titanium_FogColor"},
      {"ivec3", "cameraPositionInt", "previousCameraPositionInt"},
      {"vec4", "entityColor", "lightningBoltPosition", "spriteBounds", "titanium_FogRange"},
      {"ivec4", "blendFunc"},
      {"ivec2", "eyeBrightness", "eyeBrightnessSmooth", "atlasSize"},
      {"vec2", "titanium_DepthFix", "titanium_ViewSize"},
      {"float", "sunAngle", "shadowAngle", "rainStrength", "wetness", "thunderStrength", "aspectRatio", "viewWidth", "viewHeight", "near", "far",
         "frameTime", "frameTimeCounter", "eyeAltitude", "nightVision", "blindness", "darknessFactor", "darknessLightFactor", "screenBrightness",
         "playerMood", "constantMood", "fogStart", "fogEnd", "fogDensity", "alphaTestRef", "cloudHeight", "cloudTime", "ambientLight", "rainfall",
         "temperature", "currentPlayerHealth", "maxPlayerHealth", "currentPlayerHunger", "maxPlayerHunger", "currentPlayerArmor", "maxPlayerArmor",
         "currentPlayerAir", "maxPlayerAir", "pi", "endFlashIntensity", "titanium_CenterFade"},
      {"int", "worldTime", "worldDay", "moonPhase", "frameCounter", "isEyeInWater", "heldItemId", "heldItemId2", "heldBlockLightValue",
         "heldBlockLightValue2", "fogMode", "fogShape", "entityId", "blockEntityId", "currentRenderedItemId", "renderStage", "bedrockLevel", "heightLimit",
         "logicalHeightLimit", "biome", "biome_category", "biome_precipitation", "instanceId"},
      {"bool", "hideGUI", "hasSkylight", "hasCeiling", "firstPersonCamera", "isSpectator", "is_sneaking", "is_sprinting", "is_hurt", "is_invisible",
         "is_burning", "is_on_ground"}
   };
   private static final Pattern CELL = Pattern.compile("(\\w+)\\.([0-3])\\.([0-3])");
   public final UniformTable table = new UniformTable();
   private final Map<String, double[]> values = new HashMap<>();
   private final Map<String, Matrix4f> matrices = new LinkedHashMap<>();
   private final Map<String, double[]> constants;
   private final List<Custom> customs = new ArrayList<>();
   private final List<Cell> cells = new ArrayList<>();

   public PackUniforms(PackProperties properties, Map<String, double[]> constants) {
      this.constants = constants;
      for (String[] group : KNOWN) {
         for (int i = 1; i < group.length; i++) {
            this.register(group[i], group[0]);
         }
      }
      properties.all().forEach((key, text) -> {
         boolean uniform = key.startsWith("uniform.");
         if (uniform || key.startsWith("variable.")) {
            String[] parts = key.split("\\.", 3);
            if (parts.length == 3) {
               this.custom(parts[1], parts[2], text, uniform);
            }
         }
      });
   }

   private void register(String name, String type) {
      this.table.add(name, type);
      if (type.startsWith("mat")) {
         this.matrices.put(name, new Matrix4f());
      } else {
         this.values.put(name, new double[count(type)]);
      }
   }

   private static int count(String type) {
      char last = type.charAt(type.length() - 1);
      return Character.isDigit(last) ? last - '0' : 1;
   }

   private void custom(String type, String name, String text, boolean uniform) {
      try {
         Expression.Node node = Expression.parse(text, this::lookup);
         double[] value = new double[count(type)];
         this.values.put(name, value);
         this.customs.add(new Custom(node, value));
         if (uniform) {
            this.table.add(name, type);
         }
      } catch (RuntimeException e) {
         TitaniumCore.LOGGER.warn("The shader pack value {} could not be read: {}", name, e.getMessage());
      }
   }

   private double[] lookup(String name) {
      double[] value = this.values.get(name);
      if (value != null) {
         return value;
      }
      Matcher cell = CELL.matcher(name);
      if (cell.matches() && this.matrices.containsKey(cell.group(1))) {
         double[] result = new double[1];
         this.cells.add(new Cell(this.matrices.get(cell.group(1)), Integer.parseInt(cell.group(2)), Integer.parseInt(cell.group(3)), result));
         return result;
      }
      return this.constants.get(name);
   }

   public void set(String name, double... value) {
      double[] target = this.values.get(name);
      System.arraycopy(value, 0, target, 0, Math.min(value.length, target.length));
   }

   public void set(String name, boolean value) {
      this.values.get(name)[0] = value ? 1.0 : 0.0;
   }

   public double get(String name) {
      return this.values.get(name)[0];
   }

   public Matrix4f matrix(String name) {
      return this.matrices.get(name);
   }

   public void set(String name, Matrix4fc value) {
      this.matrices.get(name).set(value);
   }

   public void evaluate() {
      this.cells.forEach(cell -> cell.value[0] = cell.matrix.get(cell.column, cell.row));
      for (Custom custom : this.customs) {
         double[] result = custom.node.value();
         for (int i = 0; i < custom.value.length; i++) {
            custom.value[i] = i < result.length ? result[i] : 0.0;
         }
      }
   }

   public void write(long address) {
      this.matrices.forEach((name, matrix) -> matrix.getToAddress(address + this.table.offset(name)));
      this.values.forEach((name, value) -> {
         String type = this.table.type(name);
         if (type == null) {
            return;
         }
         long at = address + this.table.offset(name);
         boolean decimal = type.equals("float") || type.startsWith("vec");
         for (int i = 0; i < value.length; i++) {
            if (decimal) {
               MemoryUtil.memPutFloat(at + i * 4L, (float) value[i]);
            } else {
               MemoryUtil.memPutInt(at + i * 4L, (int) Math.floor(value[i]));
            }
         }
      });
   }

   private record Cell(Matrix4f matrix, int row, int column, double[] value) {
   }

   private record Custom(Expression.Node node, double[] value) {
   }
}
