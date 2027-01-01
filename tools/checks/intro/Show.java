import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.image.BufferedImage;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.server.packs.resources.ResourceManager;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

public class Show {
   static int wide, high, scale;
   static float[] r, g, b;
   static NativeImage font, studios, title;
   static int quads;

   public static void main(String[] args) throws Exception {
      ResourceManager.game = new ZipFile(args[0]);
      ResourceManager.own = Path.of(args[1]);
      Path out = Path.of(args[2]);
      int guiWide = Integer.parseInt(args[3]), guiHigh = Integer.parseInt(args[4]);
      scale = Integer.parseInt(args[5]);
      String mode = args[6];
      Files.createDirectories(out);
      font = image("textures/font/ascii.png");
      studios = image("textures/gui/title/mojangstudios.png");
      title = image("textures/gui/title/minecraft.png");
      widths();
      wide = guiWide * scale;
      high = guiHigh * scale;
      r = new float[wide * high];
      g = new float[wide * high];
      b = new float[wide * high];
      Minecraft minecraft = Minecraft.getInstance();
      minecraft.gui.screen = new TitleScreen();
      Class<?> type = Class.forName("dev.titanium.intro.Intro");
      Constructor<?> maker = type.getDeclaredConstructor(boolean.class);
      maker.setAccessible(true);
      Overlay intro = (Overlay) maker.newInstance(true);
      minecraft.gui.overlay = intro;
      Field last = type.getDeclaredField("lastFrame"), time = type.getDeclaredField("time"), leaving = type.getDeclaredField("leaving");
      last.setAccessible(true);
      time.setAccessible(true);
      leaving.setAccessible(true);
      if (mode.equals("moments")) {
         for (Field field : type.getDeclaredFields()) {
            if (field.getType() == float.class && !java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
               field.setAccessible(true);
               System.out.printf("%-14s %.3f%n", field.getName(), field.getFloat(intro));
            }
         }
         SoundManager.loud = true;
      }
      GuiGraphicsExtractor graphics = new GuiGraphicsExtractor();
      graphics.width = guiWide;
      graphics.height = guiHigh;
      graphics.writer = new Writer();
      graphics.guiRenderState.sink = Show::element;
      List<Float> wanted = new ArrayList<>();
      int step = 0;
      if (mode.startsWith("at:")) {
         for (String part : mode.substring(3).split(",")) {
            wanted.add(Float.parseFloat(part));
         }
      } else if (mode.startsWith("every:")) {
         step = Integer.parseInt(mode.substring(6));
      }
      float skip = args.length > 7 ? Float.parseFloat(args[7]) : -1.0F;
      Method leave = type.getDeclaredMethod("leave");
      leave.setAccessible(true);
      float delta = 1.0F / 60.0F;
      int number = 0, saved = 0;
      long slowest = 0L, all = 0L;
      while (minecraft.gui.overlay != null && number < 1500) {
         last.setLong(intro, number == 0 ? 0L : System.nanoTime() - (long) (delta * 1.0E9));
         float before = time.getFloat(intro);
         boolean wants = step > 0 && number % step == 0 || !wanted.isEmpty() && before + delta * 0.99F >= wanted.getFirst();
         drawing = wants;
         if (wants) {
            java.util.Arrays.fill(r, 0.0F);
            java.util.Arrays.fill(g, 0.0F);
            java.util.Arrays.fill(b, 0.0F);
         }
         quads = 0;
         long start = System.nanoTime();
         intro.extractRenderState(graphics);
         if (!wants) {
            slowest = Math.max(slowest, number > 120 ? System.nanoTime() - start : 0L);
            all += System.nanoTime() - start;
         }
         time.setFloat(intro, number == 0 ? 0.0F : Math.round(time.getFloat(intro) / delta) * delta);
         if (mode.equals("moments") && number % 30 == 0) {
            System.out.printf("   t %.2f  quads %d%n", time.getFloat(intro), quads);
         }
         if (wants) {
            float shown = time.getFloat(intro);
            if (!wanted.isEmpty()) {
               wanted.removeFirst();
            }
            save(out.resolve(step > 0 ? String.format("f%04d.png", saved) : String.format("t%05.2f.png", shown)));
            saved++;
            if (step == 0 && wanted.isEmpty()) {
               break;
            }
         }
         if (skip > 0.0F && time.getFloat(intro) >= skip) {
            leave.invoke(intro);
            skip = -1.0F;
         }
         intro.tick();
         number++;
      }
      System.out.printf("%d frames, %d saved, ended at %.2f, leaving %.2f, java %.2f ms per frame, slowest %.2f ms%n", number, saved, time.getFloat(intro), leaving.getFloat(intro), all / 1.0E6 / Math.max(1, number - saved), slowest / 1.0E6);
   }

   static boolean drawing;

   static NativeImage image(String name) throws Exception {
      try (var stream = ResourceManager.game.getInputStream(ResourceManager.game.getEntry("assets/minecraft/" + name))) {
         return NativeImage.read(stream);
      }
   }

   static void widths() {
      int cell = font.wide / 16;
      for (int c = 0; c < 256; c++) {
         int widest = 0;
         for (int y = 0; y < cell; y++) {
            for (int x = 0; x < cell; x++) {
               if (font.getPixel(c % 16 * cell + x, c / 16 * cell + y) >>> 24 != 0) {
                  widest = Math.max(widest, x + 1);
               }
            }
         }
         Font.widths[c] = c == ' ' ? 4 : widest * 8 / cell + 1;
      }
   }

   static void save(Path file) throws Exception {
      BufferedImage image = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
      int[] row = new int[wide * high];
      for (int i = 0; i < row.length; i++) {
         row[i] = level(r[i]) << 16 | level(g[i]) << 8 | level(b[i]);
      }
      image.setRGB(0, 0, wide, high, row, 0, wide);
      ImageIO.write(image, "png", file.toFile());
   }

   static int level(float value) {
      return Math.clamp(Math.round(value * 255.0F), 0, 255);
   }

   static void element(GuiElementRenderState element) {
      Collector collector = new Collector();
      element.buildVertices(collector);
      quads += collector.list.size() / 20;
      if (!drawing) {
         return;
      }
      NativeImage texture = (NativeImage) element.textureSetup().view();
      float[] v = new float[20];
      for (int i = 0; i + 20 <= collector.list.size(); i += 20) {
         for (int k = 0; k < 20; k++) {
            v[k] = collector.list.get(i + k);
         }
         quad(v, texture);
      }
   }

   static void quad(float[] v, NativeImage texture) {
      triangle(v, 0, 1, 2, texture);
      triangle(v, 2, 3, 0, texture);
   }

   static void triangle(float[] v, int i, int j, int k, NativeImage texture) {
      float ax = v[i * 5] * scale, ay = v[i * 5 + 1] * scale, bx = v[j * 5] * scale, by = v[j * 5 + 1] * scale, cx = v[k * 5] * scale, cy = v[k * 5 + 1] * scale;
      float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
      if (area >= 0.0F) {
         return;
      }
      int left = Math.max(0, (int) Math.floor(Math.min(ax, Math.min(bx, cx)))), right = Math.min(wide - 1, (int) Math.ceil(Math.max(ax, Math.max(bx, cx))));
      int top = Math.max(0, (int) Math.floor(Math.min(ay, Math.min(by, cy)))), bottom = Math.min(high - 1, (int) Math.ceil(Math.max(ay, Math.max(by, cy))));
      int color = Float.floatToRawIntBits(v[i * 5 + 4]);
      float ca = (color >>> 24) / 255.0F, cr = (color >> 16 & 255) / 255.0F, cg = (color >> 8 & 255) / 255.0F, cb = (color & 255) / 255.0F;
      for (int y = top; y <= bottom; y++) {
         for (int x = left; x <= right; x++) {
            float px = x + 0.5F, py = y + 0.5F;
            float wa = ((bx - px) * (cy - py) - (by - py) * (cx - px)) / area, wb = ((cx - px) * (ay - py) - (cy - py) * (ax - px)) / area, wc = 1.0F - wa - wb;
            if (wa < 0.0F || wb < 0.0F || wc < 0.0F || wa == 0.0F && inner(bx, by, cx, cy) || wb == 0.0F && inner(cx, cy, ax, ay) || wc == 0.0F && inner(ax, ay, bx, by)) {
               continue;
            }
            float u = wa * v[i * 5 + 2] + wb * v[j * 5 + 2] + wc * v[k * 5 + 2], w = wa * v[i * 5 + 3] + wb * v[j * 5 + 3] + wc * v[k * 5 + 3];
            int pixel = texture.getPixel(Math.clamp((int) (u * texture.wide), 0, texture.wide - 1), Math.clamp((int) (w * texture.high), 0, texture.high - 1));
            blend(y * wide + x, (pixel >> 16 & 255) / 255.0F * cr, (pixel >> 8 & 255) / 255.0F * cg, (pixel & 255) / 255.0F * cb, (pixel >>> 24) / 255.0F * ca);
         }
      }
   }

   static boolean inner(float ax, float ay, float bx, float by) {
      return ay == by ? bx > ax : by > ay;
   }

   static void blend(int at, float red, float green, float blue, float alpha) {
      r[at] += (red - r[at]) * alpha;
      g[at] += (green - g[at]) * alpha;
      b[at] += (blue - b[at]) * alpha;
   }

   static class Collector implements VertexConsumer {
      final ArrayList<Float> list = new ArrayList<>();

      @Override
      public VertexConsumer addVertexWith2DPose(Matrix3x2f pose, float x, float y) {
         Vector2f p = pose.transformPosition(new Vector2f(x, y));
         this.list.add(p.x);
         this.list.add(p.y);
         return this;
      }

      @Override
      public VertexConsumer setUv(float u, float v) {
         this.list.add(u);
         this.list.add(v);
         return this;
      }

      @Override
      public VertexConsumer setColor(int color) {
         this.list.add(Float.intBitsToFloat(color));
         return this;
      }
   }

   static class Writer implements GuiGraphicsExtractor.Writer {
      @Override
      public void fill(int left, int top, int right, int bottom, int color) {
         if (!drawing) {
            return;
         }
         for (int y = Math.max(0, top * scale); y < Math.min(high, bottom * scale); y++) {
            for (int x = Math.max(0, left * scale); x < Math.min(wide, right * scale); x++) {
               blend(y * wide + x, (color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F, (color >>> 24) / 255.0F);
            }
         }
      }

      @Override
      public void text(String text, int x, int y, int color, boolean shadow, Matrix3x2f pose) {
         if (!drawing) {
            return;
         }
         if (shadow) {
            this.letters(text, x + 1, y + 1, color & 0xFF000000 | (color >> 2 & 0x3F3F3F), pose);
         }
         this.letters(text, x, y, color, pose);
      }

      private void letters(String text, float x, float y, int color, Matrix3x2f pose) {
         float cell = 1.0F / 16.0F, bits = Float.intBitsToFloat(color);
         for (int i = 0; i < text.length(); i++) {
            int c = text.charAt(i) & 255;
            float u = c % 16 * cell, v = c / 16 * cell;
            float[] q = new float[20];
            float[][] corners = {{x, y, u, v}, {x, y + 8, u, v + cell}, {x + 8, y + 8, u + cell, v + cell}, {x + 8, y, u + cell, v}};
            for (int k = 0; k < 4; k++) {
               Vector2f p = pose.transformPosition(new Vector2f(corners[k][0], corners[k][1]));
               q[k * 5] = p.x;
               q[k * 5 + 1] = p.y;
               q[k * 5 + 2] = Math.clamp(corners[k][2], 0.00001F, 0.99999F);
               q[k * 5 + 3] = corners[k][3];
               q[k * 5 + 4] = bits;
            }
            quad(q, font);
            x += Font.widths[c];
         }
      }

      @Override
      public void logo(float alpha) {
         if (!drawing) {
            return;
         }
         double size = Math.min(wide * 0.75, high) * 0.25;
         int half = (int) (size * 2), left = wide / 2 - half, top = high / 2 - (int) (size / 2);
         for (int y = 0; y < (int) size; y++) {
            for (int x = 0; x < half * 2; x++) {
               int px = (x % half) * studios.wide / half, py = y * (studios.high / 2) / (int) size + (x >= half ? studios.high / 2 : 0);
               int pixel = studios.getPixel(Math.min(studios.wide - 1, px), Math.min(studios.high - 1, py));
               int at = (top + y) * wide + left + x;
               if (left + x >= 0 && left + x < wide) {
                  float light = (pixel >>> 24) / 255.0F * (pixel & 255) / 255.0F * alpha;
                  r[at] += light;
                  g[at] += light;
                  b[at] += light;
               }
            }
         }
      }

      @Override
      public void screen() {
         if (!drawing) {
            return;
         }
         for (int y = 0; y < high; y++) {
            for (int x = 0; x < wide; x++) {
               float t = (float) y / high;
               blend(y * wide + x, 0.30F - t * 0.1F, 0.42F - t * 0.1F, 0.55F - t * 0.15F, 1.0F);
            }
         }
         int middle = wide / scale / 2, row = high / scale / 4 + 48;
         for (int i = 0; i < 3; i++) {
            this.fill(middle - 100, row + i * 24, middle + 100, row + i * 24 + 20, 0xFF6B6B6B);
            this.fill(middle - 99, row + i * 24 + 1, middle + 99, row + i * 24 + 19, 0xFF4A4A4A);
         }
      }
   }
}
