package dev.titanium.shaders.glsl;

import dev.titanium.shaders.PackFiles;
import dev.titanium.shaders.PackOptions;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SourceReader {
   static final String TARGETS = "titanium_targets";
   static final String DIRECTIVE = "titanium_directive";
   private static final Pattern INCLUDE = Pattern.compile("\\s*#\\s*include\\s+[\"<]([^\">]+)[\">].*");
   private static final Pattern VERSION = Pattern.compile("\\s*#\\s*version\\s+(\\d+).*");
   private static final Pattern DROPPED = Pattern.compile("\\s*#\\s*(version|extension|pragma|line|error|warning)\\b.*");
   private static final Pattern DEFINED = Pattern.compile("\\s*#\\s*define\\s+(\\w+).*");
   private static final Pattern DRAW_BUFFERS = Pattern.compile("DRAWBUFFERS:\\s*([0-9A-Fa-f]+)");
   private static final Pattern RENDER_TARGETS = Pattern.compile("RENDERTARGETS:\\s*([0-9,\\s]+)");
   private static final Pattern CONSTANT = Pattern.compile("const\\s+(?:int|bool|float|vec4)\\s+(\\w+)\\s*=\\s*([^;]+);");
   private final PackFiles files;
   private final PackOptions options;
   private final String prologue;

   public SourceReader(PackFiles files, PackOptions options, Map<String, String> macros) {
      this.files = files;
      this.options = options;
      StringBuilder text = new StringBuilder();
      macros.forEach((name, value) -> text.append("#define ").append(name).append(' ').append(value).append('\n'));
      this.prologue = text.toString();
   }

   public Source read(String path) throws GlslException {
      String text = this.files.text(path);
      return text == null ? null : this.process(path, text);
   }

   public Source inline(String path, String text) throws GlslException {
      return this.process(path, text);
   }

   private Source process(String path, String text) throws GlslException {
      StringBuilder joined = new StringBuilder(text.length() * 4);
      this.expand(path, text, joined, new ArrayDeque<>());
      int version = 120;
      String clean = withoutComments(joined);
      StringBuilder out = new StringBuilder(clean.length() + this.prologue.length());
      out.append("#version 460 core\n").append(this.prologue);
      boolean first = true;
      for (String line : clean.split("\n", -1)) {
         if (line.indexOf('#') >= 0) {
            Matcher number = VERSION.matcher(line);
            if (number.matches() && first) {
               version = Integer.parseInt(number.group(1));
               first = false;
            }
            if (DROPPED.matcher(line).matches()) {
               out.append('\n');
               continue;
            }
            Matcher defined = DEFINED.matcher(line);
            if (defined.matches() && !defined.group(1).startsWith("GL_") && !defined.group(1).equals("defined") && !defined.group(1).startsWith("__")) {
               out.append("#undef ").append(defined.group(1)).append('\n');
            }
         }
         out.append(line).append('\n');
      }
      return new Source(path, version, Preprocessor.run(path, out.toString()));
   }

   private void expand(String path, String text, StringBuilder out, Deque<String> open) throws GlslException {
      if (open.contains(path)) {
         return;
      }
      open.push(path);
      for (String line : text.split("\n", -1)) {
         Matcher include = line.indexOf('#') < 0 ? null : INCLUDE.matcher(line);
         if (include == null || !include.matches()) {
            out.append(this.options.apply(line)).append('\n');
            continue;
         }
         String target = resolve(path, include.group(1));
         String content = this.files.text(target);
         if (content == null) {
            throw new GlslException(path + " includes " + target + ", which does not exist");
         }
         this.expand(target, content, out, open);
      }
      open.pop();
   }

   static String resolve(String from, String target) {
      String joined = target;
      if (!target.startsWith("/")) {
         int slash = from.lastIndexOf('/');
         joined = (slash < 0 ? "" : from.substring(0, slash + 1)) + target;
      }
      Deque<String> parts = new ArrayDeque<>();
      for (String part : joined.split("/")) {
         if (part.equals("..")) {
            parts.pollLast();
         } else if (!part.isEmpty() && !part.equals(".")) {
            parts.addLast(part);
         }
      }
      return String.join("/", parts);
   }

   private static String withoutComments(CharSequence text) {
      StringBuilder out = new StringBuilder(text.length());
      int length = text.length();
      int i = 0;
      while (i < length) {
         char c = text.charAt(i);
         char next = i + 1 < length ? text.charAt(i + 1) : 0;
         if (c == '/' && next == '/') {
            while (i < length && text.charAt(i) != '\n') {
               i++;
            }
         } else if (c == '/' && next == '*') {
            int end = i + 2;
            while (end + 1 < length && !(text.charAt(end) == '*' && text.charAt(end + 1) == '/')) {
               end++;
            }
            String comment = text.subSequence(i + 2, Math.min(end, length)).toString();
            out.append(' ');
            mark(comment, out);
            comment.chars().filter(letter -> letter == '\n').forEach(letter -> out.append('\n'));
            i = Math.min(length, end + 2);
         } else {
            out.append(c < 128 ? c : ' ');
            i++;
         }
      }
      return out.toString();
   }

   private static void mark(String comment, StringBuilder out) {
      Matcher buffers = DRAW_BUFFERS.matcher(comment);
      if (buffers.find()) {
         out.append(TARGETS).append('(');
         String digits = buffers.group(1);
         for (int i = 0; i < digits.length(); i++) {
            out.append(i == 0 ? "" : ",").append(Character.digit(digits.charAt(i), 16));
         }
         out.append(") ");
      }
      Matcher targets = RENDER_TARGETS.matcher(comment);
      if (targets.find()) {
         out.append(TARGETS).append('(').append(targets.group(1).replaceAll("\\s+", "").replaceAll(",+$", "")).append(") ");
      }
      Matcher constants = CONSTANT.matcher(comment);
      while (constants.find()) {
         out.append(DIRECTIVE).append('(').append(constants.group(1)).append(',').append(constants.group(2).replaceAll("\\s+", " ")).append(") ");
      }
   }

   public record Source(String path, int version, String text) {
   }
}
