import java.nio.file.Files;
import java.nio.file.Path;

public class Split {
   public static void main(String[] args) throws Exception {
      Path root = Path.of(args[1]);
      for (String part : Files.readString(Path.of(args[0])).split("(?m)^@@ ")) {
         if (!part.isBlank()) {
            int end = part.indexOf('\n');
            Path file = root.resolve(part.substring(0, end).trim());
            Files.createDirectories(file.getParent());
            Files.writeString(file, part.substring(end + 1));
         }
      }
   }
}
