import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.zip.ZipFile;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.impl.launch.knot.Knot;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

public class KnotCheck {
   public static void main(String[] args) throws Exception {
      String mode = args[0];
      Path jar = Path.of(args[1]);
      TreeSet<String> targets = new TreeSet<>();
      int mixins = 0;
      try (ZipFile zip = new ZipFile(jar.toFile())) {
         for (var entries = zip.entries(); entries.hasMoreElements(); ) {
            var entry = entries.nextElement();
            if (entry.getName().startsWith("dev/titanium/") && entry.getName().contains("/mixin/") && entry.getName().endsWith(".class")) {
               ClassNode node = new ClassNode();
               try (InputStream stream = zip.getInputStream(entry)) {
                  new ClassReader(stream.readAllBytes()).accept(node, ClassReader.SKIP_CODE);
               }
               List<AnnotationNode> notes = new ArrayList<>();
               if (node.invisibleAnnotations != null) {
                  notes.addAll(node.invisibleAnnotations);
               }
               for (AnnotationNode note : notes) {
                  if (note.desc.equals("Lorg/spongepowered/asm/mixin/Mixin;")) {
                     mixins++;
                     for (int i = 0; i < note.values.size(); i += 2) {
                        if (note.values.get(i).equals("value")) {
                           ((List<?>) note.values.get(i + 1)).forEach(type -> targets.add(((Type) type).getClassName()));
                        } else if (note.values.get(i).equals("targets")) {
                           ((List<?>) note.values.get(i + 1)).forEach(name -> targets.add(name.toString().replace('/', '.')));
                        }
                     }
                  }
               }
            }
         }
      }
      long start = System.nanoTime();
      ClassLoader loader = new Knot(EnvType.CLIENT).init(new String[] {"--gameDir", Path.of("").toAbsolutePath().toString(), "--version", "test", "--accessToken", "0"});
      Thread.currentThread().setContextClassLoader(loader);
      System.out.printf("RESULT loader ready after %.1f s%n", (System.nanoTime() - start) / 1.0E9);
      if (mode.equals("mixins")) {
         int good = 0;
         for (String target : targets) {
            try {
               Class.forName(target, false, loader).getDeclaredMethods();
               good++;
            } catch (Throwable e) {
               Throwable cause = e;
               while (cause.getCause() != null) {
                  cause = cause.getCause();
               }
               System.out.println("RESULT WRONG " + target + ": " + e + " <- " + cause);
            }
         }
         System.out.println("RESULT " + mixins + " mixins, " + good + " of " + targets.size() + " changed classes load without errors");
         int own = 0, bad = 0;
         try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (var entries = zip.entries(); entries.hasMoreElements(); ) {
               String name = entries.nextElement().getName();
               if (name.startsWith("dev/titanium/") && !name.contains("/mixin/") && name.endsWith(".class")) {
                  try {
                     Class.forName(name.substring(0, name.length() - 6).replace('/', '.'), false, loader).getDeclaredMethods();
                     own++;
                  } catch (Throwable e) {
                     bad++;
                     System.out.println("RESULT WRONG own class " + name + ": " + e);
                  }
               }
            }
         }
         System.out.println("RESULT " + own + " own classes load, " + bad + " wrong");
      } else {
         start = System.nanoTime();
         if (mode.equals("ahead")) {
            Class.forName("dev.titanium.start.Preloader", true, loader).getMethod("start").invoke(null);
         }
         Class.forName("net.minecraft.SharedConstants", true, loader).getMethod("tryDetectVersion").invoke(null);
         Class.forName("net.minecraft.server.Bootstrap", true, loader).getMethod("bootStrap").invoke(null);
         System.out.printf("RESULT %s: game base ready after %.2f s%n", mode, (System.nanoTime() - start) / 1.0E9);
      }
      System.out.flush();
      Runtime.getRuntime().halt(0);
   }
}
