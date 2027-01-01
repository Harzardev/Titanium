package dev.titanium.shaders.glsl;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Stage {
   private static final Set<String> INTERPOLATION = Set.of("flat", "smooth", "noperspective", "centroid", "sample");
   private static final Set<String> REPLACEABLE = Set.of(
      "fma", "inverse", "transpose", "determinant", "outerProduct", "round", "roundEven", "trunc", "acosh", "asinh", "atanh", "isnan", "isinf", "bitCount"
   );
   private static final Set<String> PRECISION = Set.of("highp", "mediump", "lowp");
   private static final Set<String> IGNORED = Set.of("invariant", "precise", "readonly", "writeonly", "coherent", "volatile", "restrict");
   private static final Set<String> STORAGE = Set.of("uniform", "in", "out", "varying", "attribute", "buffer", "shared");
   private static final Set<String> RESERVED = Set.of(
      "sample", "sampler", "common", "partition", "active", "filter", "input", "output", "patch", "resource", "superp", "using", "template", "this",
      "namespace", "union", "enum", "typedef", "class", "goto", "inline", "noinline", "public", "static", "extern", "external", "interface", "long", "short",
      "half", "fixed", "unsigned", "sizeof", "cast", "subroutine", "buffer", "shared", "restrict", "readonly", "writeonly", "coherent", "volatile", "precise",
      "samplerShadow", "atomic_uint", "main", "Position", "Color", "Normal", "UV0", "UV1", "UV2", "UV3", "LineWidth", "Globals", "Projection", "Lighting",
      "ChunkPosition", "ChunkVisibility", "BufferStartOffsets", "CloudFaces", "CloudInfo"
   );
   private static final Map<String, String> CALLS = Map.ofEntries(
      Map.entry("texture2D", "texture"), Map.entry("texture3D", "texture"), Map.entry("texture1D", "texture"), Map.entry("textureCube", "texture"),
      Map.entry("texture2DLod", "textureLod"), Map.entry("texture2DLodEXT", "textureLod"), Map.entry("texture3DLod", "textureLod"),
      Map.entry("texture2DGrad", "textureGrad"), Map.entry("texture2DGradARB", "textureGrad"), Map.entry("texture2DProj", "textureProj"),
      Map.entry("texture2DProjLod", "textureProjLod"), Map.entry("texture2DOffset", "textureOffset"), Map.entry("texture2DLodOffset", "textureLodOffset"),
      Map.entry("texelFetch2D", "texelFetch"), Map.entry("texelFetch3D", "texelFetch"), Map.entry("textureSize2D", "textureSize"),
      Map.entry("shadow2D", "titanium_shadow2D"), Map.entry("shadow2DLod", "titanium_shadow2DLod"), Map.entry("shadow2DProj", "titanium_shadow2DProj"),
      Map.entry("shadow2DLodEXT", "titanium_shadow2DLod"), Map.entry("shadow2DGradARB", "titanium_shadow2DGrad"), Map.entry("main", "titanium_main")
   );
   private static final Map<String, String> LEGACY = Map.ofEntries(
      Map.entry("gl_Vertex", "titanium_Vertex"), Map.entry("gl_Normal", "titanium_Normal"), Map.entry("gl_SecondaryColor", "titanium_Zero"),
      Map.entry("gl_MultiTexCoord0", "titanium_Coord0"), Map.entry("gl_MultiTexCoord1", "titanium_Coord1"), Map.entry("gl_MultiTexCoord2", "titanium_Coord1"),
      Map.entry("gl_MultiTexCoord3", "titanium_Zero"), Map.entry("gl_MultiTexCoord4", "titanium_Zero"), Map.entry("gl_MultiTexCoord5", "titanium_Zero"),
      Map.entry("gl_MultiTexCoord6", "titanium_Zero"), Map.entry("gl_MultiTexCoord7", "titanium_Zero"), Map.entry("gl_FrontColor", "titanium_Color"),
      Map.entry("gl_BackColor", "titanium_BackColor"), Map.entry("gl_FrontSecondaryColor", "titanium_BackColor"), Map.entry("gl_TexCoord", "titanium_TexCoord"),
      Map.entry("gl_FogFragCoord", "titanium_FogCoord"), Map.entry("gl_ClipVertex", "titanium_BackColor"), Map.entry("gl_ModelViewMatrix", "titanium_ModelView"),
      Map.entry("gl_ProjectionMatrix", "titanium_Projection"), Map.entry("gl_ModelViewProjectionMatrix", "(titanium_Projection*titanium_ModelView)"),
      Map.entry("gl_ModelViewMatrixInverse", "inverse(titanium_ModelView)"), Map.entry("gl_ProjectionMatrixInverse", "inverse(titanium_Projection)"),
      Map.entry("gl_ModelViewProjectionMatrixInverse", "inverse(titanium_Projection*titanium_ModelView)"),
      Map.entry("gl_NormalMatrix", "mat3(titanium_ModelView)"), Map.entry("gl_TextureMatrix", "titanium_TextureMatrix"), Map.entry("gl_Fog", "titanium_Fog"),
      Map.entry("gl_VertexID", "gl_VertexIndex"), Map.entry("gl_InstanceID", "0"), Map.entry("ftransform", "titanium_transform"),
      Map.entry("gl_FragData", "titanium_Data"), Map.entry("gl_FragColor", "titanium_Data[0]")
   );
   public final boolean vertex;
   public final String path;
   public final Map<String, String> uniforms = new LinkedHashMap<>();
   public final Map<String, String> samplers = new LinkedHashMap<>();
   public final Map<String, Variable> attributes = new LinkedHashMap<>();
   public final Map<String, Variable> inputs = new LinkedHashMap<>();
   public final Map<String, Variable> outputs = new LinkedHashMap<>();
   public final Map<String, String> directives = new HashMap<>();
   public final Set<String> used = new HashSet<>();
   public final int[] targets;
   public final int legacyOutputs;
   private final String body;
   private final Map<String, String> aliases = new HashMap<>();
   private final Map<String, Map<String, String>> blocks = new HashMap<>();
   private final Set<String> replaced = new HashSet<>();
   private boolean storesImages;
   private final boolean world;
   private final boolean waterShadow;
   private List<String> tokens;
   private int at;

   public Stage(SourceReader.Source source, boolean vertex, boolean world) throws GlslException {
      this.vertex = vertex;
      this.world = world;
      this.waterShadow = source.text().contains("watershadow");
      this.path = source.path();
      int[][] found = new int[1][];
      this.tokens = this.withoutMarkers(Lexer.split(source.text()), found);
      this.targets = found[0];
      List<String> kept = new ArrayList<>(this.tokens.size());
      while (this.at < this.tokens.size()) {
         this.statement(kept);
      }
      if (this.storesImages) {
         this.withoutImages(kept);
      }
      this.legacyOutputs = vertex ? 0 : legacyOutputs(kept, this.targets == null ? 1 : this.targets.length);
      if (!this.blocks.isEmpty()) {
         this.flattenBlocks(kept);
      }
      this.rename(kept, source.version());
      this.used.addAll(kept);
      this.body = Lexer.join(kept);
      this.tokens = null;
   }

   public boolean storesImages() {
      return this.storesImages;
   }

   public String body() {
      return this.body;
   }

   private List<String> withoutMarkers(List<String> all, int[][] targets) {
      List<String> result = new ArrayList<>(all.size());
      for (int i = 0; i < all.size(); i++) {
         String token = all.get(i);
         if (PRECISION.contains(token)) {
            continue;
         }
         if (!token.equals(SourceReader.TARGETS) && !token.equals(SourceReader.DIRECTIVE)) {
            result.add(token);
            continue;
         }
         int end = i + 2;
         StringBuilder inside = new StringBuilder();
         for (int depth = 1; end < all.size(); end++) {
            String part = all.get(end);
            depth += part.equals("(") ? 1 : part.equals(")") ? -1 : 0;
            if (depth == 0) {
               break;
            }
            inside.append(part);
         }
         String[] parts = inside.toString().split(",", token.equals(SourceReader.DIRECTIVE) ? 2 : 0);
         if (token.equals(SourceReader.DIRECTIVE)) {
            this.directives.put(parts[0], parts.length > 1 ? parts[1] : "");
         } else if (!parts[0].isEmpty()) {
            targets[0] = Arrays.stream(parts).mapToInt(Integer::parseInt).toArray();
         }
         i = end;
      }
      return result;
   }

   private String token() throws GlslException {
      if (this.at >= this.tokens.size()) {
         throw new GlslException(this.path + " ends too early");
      }
      return this.tokens.get(this.at);
   }

   private void statement(List<String> kept) throws GlslException {
      if (this.token().equals(";")) {
         this.at++;
         return;
      }
      int start = this.at;
      String storage = null;
      String qualifier = "";
      int location = -1;
      while (true) {
         String token = this.token();
         if (token.equals("layout")) {
            int close = this.closing(this.at + 1, "(", ")");
            for (int i = this.at; i < close; i++) {
               if (this.tokens.get(i).equals("location") && this.tokens.get(i + 1).equals("=")) {
                  location = Integer.parseInt(this.tokens.get(i + 2));
               }
            }
            this.at = close + 1;
         } else if (INTERPOLATION.contains(token)) {
            qualifier = token.equals("flat") || token.equals("noperspective") ? token : qualifier;
            this.at++;
         } else if (STORAGE.contains(token)) {
            storage = token;
            this.at++;
         } else if (IGNORED.contains(token)) {
            this.at++;
         } else {
            break;
         }
      }
      if (this.token().equals("precision")) {
         this.skipTo(";");
         return;
      }
      if (storage == null) {
         this.at = start;
         this.copy(kept);
         return;
      }
      if (this.token().equals(";")) {
         this.at++;
         return;
      }
      if (storage.equals("buffer") || storage.equals("shared")) {
         throw new GlslException(this.path + " needs storage buffers");
      }
      String type = this.token();
      this.at++;
      while (IGNORED.contains(type)) {
         type = this.token();
         this.at++;
      }
      if (this.token().equals("{")) {
         this.block(storage, type, qualifier);
         return;
      }
      if (type.contains("image") && !type.contains("sampler")) {
         this.storesImages = true;
         this.skipTo(";");
         return;
      }
      String typeArray = this.array();
      do {
         String name = this.token();
         this.at++;
         String array = typeArray + this.array();
         if (this.token().equals("=")) {
            int depth = 0;
            while (depth > 0 || !this.token().equals(",") && !this.token().equals(";")) {
               depth += this.token().equals("(") || this.token().equals("{") ? 1 : this.token().equals(")") || this.token().equals("}") ? -1 : 0;
               this.at++;
            }
         }
         this.declare(storage, type, name, array, qualifier, location);
         location = location < 0 ? -1 : location + 1;
      } while (this.take(","));
      this.skipTo(";");
   }

   private boolean take(String token) throws GlslException {
      if (this.token().equals(token)) {
         this.at++;
         return true;
      }
      return false;
   }

   private String array() throws GlslException {
      StringBuilder result = new StringBuilder();
      while (this.token().equals("[")) {
         int close = this.closing(this.at, "[", "]");
         this.tokens.subList(this.at, close + 1).forEach(result::append);
         this.at = close + 1;
      }
      return result.toString();
   }

   private void declare(String storage, String type, String name, String array, String qualifier, int location) {
      String safe = RESERVED.contains(name) ? "titanium_r_" + name : name;
      Variable variable = new Variable(safe, type, array, qualifier, location);
      switch (storage) {
         case "uniform" -> {
            if (type.contains("sampler")) {
               String known = Samplers.canonical(name, type, this.world, this.waterShadow);
               this.aliases.put(name, known);
               this.samplers.put(known, type);
            } else {
               this.uniforms.put(safe, type + array);
            }
         }
         case "attribute" -> this.attributes.put(safe, variable);
         case "varying" -> (this.vertex ? this.outputs : this.inputs).put(safe, variable);
         case "in" -> (this.vertex ? this.attributes : this.inputs).put(safe, variable);
         default -> this.outputs.put(safe, variable);
      }
   }

   private void block(String storage, String name, String qualifier) throws GlslException {
      int close = this.closing(this.at, "{", "}");
      List<String> members = List.copyOf(this.tokens.subList(this.at + 1, close));
      this.at = close + 1;
      String instance = this.token().equals(";") ? "" : this.token();
      this.skipTo(";");
      if (storage.equals("uniform")) {
         throw new GlslException(this.path + " declares its own uniform block " + name);
      }
      Map<String, String> renamed = new HashMap<>();
      Map<String, Variable> target = storage.equals("in") ? this.inputs : this.outputs;
      int at = 0;
      while (at < members.size()) {
         String mode = qualifier;
         while (INTERPOLATION.contains(members.get(at)) || IGNORED.contains(members.get(at))) {
            mode = members.get(at).equals("flat") || members.get(at).equals("noperspective") ? members.get(at) : mode;
            at++;
         }
         String type = members.get(at++);
         while (at < members.size() && !members.get(at).equals(";")) {
            String member = members.get(at++);
            StringBuilder array = new StringBuilder();
            while (members.get(at).equals("[")) {
               do {
                  array.append(members.get(at));
               } while (!members.get(at++).equals("]"));
            }
            String full = "titanium_b_" + name + "_" + member;
            renamed.put(member, full);
            target.put(full, new Variable(full, type, array.toString(), mode, -1));
            if (members.get(at).equals(",")) {
               at++;
            }
         }
         at++;
      }
      this.blocks.put(instance, renamed);
   }

   private void skipTo(String token) throws GlslException {
      while (!this.token().equals(token)) {
         this.at++;
      }
      this.at++;
   }

   private int closing(int open, String left, String right) throws GlslException {
      int depth = 0;
      for (int i = open; i < this.tokens.size(); i++) {
         String token = this.tokens.get(i);
         if (token.equals(left)) {
            depth++;
         } else if (token.equals(right) && --depth == 0) {
            return i;
         }
      }
      throw new GlslException(this.path + " has unbalanced brackets");
   }

   private void copy(List<String> kept) throws GlslException {
      int start = this.at;
      boolean assigned = false;
      boolean struct = this.token().equals("struct") || this.token().equals("const") && this.tokens.get(this.at + 1).equals("struct");
      while (true) {
         String token = this.token();
         if (token.equals("{")) {
            boolean function = !assigned && !struct;
            this.at = this.closing(this.at, "{", "}") + 1;
            if (function) {
               String name = this.tokens.get(start + 1);
               if (REPLACEABLE.contains(name)) {
                  this.replaced.add(name);
               }
               break;
            }
            continue;
         }
         assigned |= token.equals("=");
         this.at++;
         if (token.equals(";")) {
            break;
         }
      }
      List<String> statement = this.tokens.subList(start, this.at);
      if (statement.size() > 4 && statement.get(0).equals("const") && statement.get(3).equals("=")) {
         this.directives.put(statement.get(2), String.join("", statement.subList(4, statement.size() - 1)));
         if (statement.get(2).endsWith("Format")) {
            return;
         }
      }
      kept.addAll(statement);
   }

   private static int legacyOutputs(List<String> tokens, int targets) {
      int count = 0;
      for (int i = 0; i < tokens.size(); i++) {
         if (tokens.get(i).equals("gl_FragColor")) {
            count = Math.max(count, 1);
         } else if (tokens.get(i).equals("gl_FragData")) {
            String index = i + 3 < tokens.size() && tokens.get(i + 3).equals("]") ? tokens.get(i + 2) : "";
            count = Math.max(count, index.matches("\\d+") ? Integer.parseInt(index) + 1 : targets);
         }
      }
      return count;
   }

   private void flattenBlocks(List<String> kept) {
      Map<String, String> open = this.blocks.getOrDefault("", Map.of());
      for (int i = 0; i < kept.size(); i++) {
         String token = kept.get(i);
         boolean member = i > 0 && kept.get(i - 1).equals(".");
         Map<String, String> block = member || token.isEmpty() ? null : this.blocks.get(token);
         if (block != null && i + 2 < kept.size() && kept.get(i + 1).equals(".") && block.containsKey(kept.get(i + 2))) {
            kept.set(i, block.get(kept.get(i + 2)));
            kept.subList(i + 1, i + 3).clear();
         } else if (!member && open.containsKey(token)) {
            kept.set(i, open.get(token));
         }
      }
   }

   private void withoutImages(List<String> kept) throws GlslException {
      this.tokens = kept;
      List<String> result = new ArrayList<>(kept.size());
      for (int i = 0; i < kept.size(); i++) {
         String token = kept.get(i);
         if (!token.startsWith("image") || i + 1 >= kept.size() || !kept.get(i + 1).equals("(")) {
            result.add(token);
            continue;
         }
         i = this.closing(i + 1, "(", ")");
         result.addAll(token.equals("imageLoad") ? List.of("vec4", "(", "0.0", ")") : token.equals("imageSize") ? List.of("ivec3", "(", "1", ")") : List.of("(", "0", ")"));
      }
      kept.clear();
      kept.addAll(result);
   }

   private void rename(List<String> kept, int version) {
      for (int i = 0; i < kept.size(); i++) {
         String token = kept.get(i);
         if (!Lexer.isName(token)) {
            continue;
         }
         boolean call = i + 1 < kept.size() && kept.get(i + 1).equals("(");
         String replacement = token;
         if (token.startsWith("gl_") || token.equals("ftransform")) {
            replacement = token.equals("gl_Color") ? this.vertex ? "titanium_VertexColor" : "titanium_Color" : LEGACY.getOrDefault(token, token);
         } else if (call && this.replaced.contains(token)) {
            replacement = "titanium_r_" + token;
         } else if (call && CALLS.containsKey(token)) {
            replacement = CALLS.get(token);
         } else if (!call && this.aliases.containsKey(token) && (i == 0 || !kept.get(i - 1).equals("."))) {
            replacement = this.aliases.get(token);
         } else if (RESERVED.contains(token) && !this.isQualifier(kept, i, version)) {
            replacement = "titanium_r_" + token;
         } else if (!call && (i == 0 || !kept.get(i - 1).equals("."))) {
            replacement = token.equals("texture") ? "titanium_r_texture" : token;
         }
         if (!replacement.equals(token)) {
            kept.set(i, replacement);
         }
      }
   }

   private boolean isQualifier(List<String> kept, int index, int version) {
      String token = kept.get(index);
      if (version < 400 || !token.equals("precise") && !token.equals("readonly") && !token.equals("restrict")) {
         return false;
      }
      return index + 1 < kept.size() && Lexer.isName(kept.get(index + 1));
   }
}
