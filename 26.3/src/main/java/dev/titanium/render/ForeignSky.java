package dev.titanium.render;

import dev.titanium.core.TitaniumCore;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SkyRenderer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

final class ForeignSky {
   private static final List<String> TRUSTED = List.of("dev.titanium.", "net.fabricmc.");
   private static final String SKY = "sky";
   private static Boolean present;

   private ForeignSky() {
   }

   static boolean isPresent() {
      Boolean known = present;
      if (known == null) {
         known = search();
         present = known;
      }
      return known;
   }

   static void found(String name) {
      if (!Boolean.TRUE.equals(present)) {
         present = true;
         TitaniumCore.LOGGER.info("Another mod draws its own sky ({}), so Titanium draws the sky before the terrain", name);
      }
   }

   private static boolean search() {
      Set<String> names = new TreeSet<>();
      try {
         names.addAll(foreign(SkyRenderer.class));
         for (String name : foreign(LevelRenderer.class)) {
            if (touchesSky(name)) {
               names.add(name);
            }
         }
      } catch (IOException | RuntimeException | LinkageError e) {
         names.add(e.toString());
      }
      if (names.isEmpty()) {
         return false;
      }
      found(String.join(", ", names));
      return true;
   }

   private static Set<String> foreign(Class<?> type) {
      Set<String> names = new TreeSet<>();
      for (Method method : type.getDeclaredMethods()) {
         MixinMerged origin = method.getAnnotation(MixinMerged.class);
         if (origin != null && TRUSTED.stream().noneMatch(origin.mixin()::startsWith)) {
            names.add(origin.mixin());
         }
      }
      return names;
   }

   private static boolean touchesSky(String name) throws IOException {
      try (InputStream input = ForeignSky.class.getClassLoader().getResourceAsStream(name.replace('.', '/') + ".class")) {
         if (input == null) {
            return false;
         }
         ClassNode node = new ClassNode();
         new ClassReader(input).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
         for (MethodNode method : node.methods) {
            if (mentionsSky(method.visibleAnnotations) || mentionsSky(method.invisibleAnnotations)) {
               return true;
            }
         }
         return false;
      }
   }

   private static boolean mentionsSky(Object value) {
      return switch (value) {
         case null -> false;
         case String text -> text.toLowerCase(Locale.ROOT).contains(SKY);
         case AnnotationNode annotation -> mentionsSky(annotation.values);
         case List<?> list -> list.stream().anyMatch(ForeignSky::mentionsSky);
         default -> false;
      };
   }
}
