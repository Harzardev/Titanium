import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.imageio.ImageIO;

public class Montage {
   public static void main(String[] args) throws Exception {
      int columns = Integer.parseInt(args[2]), width = Integer.parseInt(args[3]);
      List<Path> files;
      try (var list = Files.list(Path.of(args[0]))) {
         files = list.filter(path -> path.toString().endsWith(".png")).sorted().toList();
      }
      BufferedImage first = ImageIO.read(files.getFirst().toFile());
      int height = first.getHeight() * width / first.getWidth(), rows = (files.size() + columns - 1) / columns;
      BufferedImage all = new BufferedImage(columns * width, rows * height, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = all.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
      for (int i = 0; i < files.size(); i++) {
         int x = i % columns * width, y = i / columns * height;
         g.drawImage(ImageIO.read(files.get(i).toFile()), x, y, width, height, null);
         g.setColor(Color.YELLOW);
         g.drawString(files.get(i).getFileName().toString().replace(".png", ""), x + 6, y + 14);
      }
      ImageIO.write(all, "png", Path.of(args[1]).toFile());
   }
}
