package dev.titanium.qol.skin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.titanium.qol.QualityOfLife;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class SkinLayer {
   private static final float USUAL_GROWTH = 1.7F;
   private static final float UNIT = 1.0F / 16.0F;
   private static final float TOUCHING = 1.0E-3F;
   private static final float TEXEL_SPREAD = 0.25F;
   private static final int LARGEST_CACHE = 256;
   private static final int CORNERS = 4;
   private final Wearer wearer;
   private final ModelPart.Cube cube;
   private final Map<SkinMask, float[]> meshes = new IdentityHashMap<>();
   private int thickness;
   private Side[] sides;

   public static final class Wearer {
      private SkinMask mask;

      public void wear(SkinMask mask) {
         this.mask = mask;
      }
   }

   SkinLayer(Wearer wearer, ModelPart.Cube cube) {
      this.wearer = wearer;
      this.cube = cube;
   }

   public boolean draw(PoseStack.Pose pose, VertexConsumer output, int light, int overlay, int color) {
      SkinMask mask = this.wearer.mask;
      if (mask == null) {
         return false;
      }
      if (this.sides == null || this.thickness != QualityOfLife.SKIN_THICKNESS.get()) {
         this.shape();
      }
      float[] mesh = this.meshes.get(mask);
      if (mesh == null) {
         mesh = this.build(mask);
         if (this.meshes.size() >= LARGEST_CACHE) {
            this.meshes.clear();
         }
         this.meshes.put(mask, mesh);
      }
      Matrix4f matrix = pose.pose();
      Vector3f scratch = new Vector3f();
      int i = 0;
      while (i < mesh.length) {
         pose.transformNormal(scratch.set(mesh[i], mesh[i + 1], mesh[i + 2]), scratch);
         float nx = scratch.x, ny = scratch.y, nz = scratch.z;
         i += 3;
         for (int corner = 0; corner < CORNERS; corner++, i += 5) {
            matrix.transformPosition(mesh[i], mesh[i + 1], mesh[i + 2], scratch);
            output.addVertex(scratch.x, scratch.y, scratch.z, color, mesh[i + 3], mesh[i + 4], overlay, light, nx, ny, nz);
         }
      }
      return true;
   }

   private void shape() {
      this.thickness = QualityOfLife.SKIN_THICKNESS.get();
      this.meshes.clear();
      float growth = USUAL_GROWTH * QualityOfLife.SKIN_THICKNESS.fraction();
      this.sides = new Side[this.cube.polygons.length];
      for (int i = 0; i < this.sides.length; i++) {
         this.sides[i] = new Side(this.cube, this.cube.polygons[i], growth);
      }
   }

   private float[] build(SkinMask mask) {
      FloatArrayList mesh = new FloatArrayList();
      for (Side side : this.sides) {
         side.build(mesh, mask, this.sides);
      }
      return mesh.toFloatArray();
   }

   private static final class Side {
      private final Vector3f[] inner = new Vector3f[CORNERS];
      private final Vector3f[] outer = new Vector3f[CORNERS];
      private final ModelPart.Vertex[] vertices;
      private final Vector3f normal;
      private final Vector3f across;
      private final Vector3f down;
      private final boolean turned;

      Side(ModelPart.Cube cube, ModelPart.Polygon polygon, float growth) {
         this.vertices = byTexture(polygon.vertices());
         this.normal = new Vector3f(polygon.normal());
         for (int i = 0; i < CORNERS; i++) {
            ModelPart.Vertex vertex = this.vertices[i];
            Vector3f base = new Vector3f(
               nearest(vertex.x(), cube.minX, cube.maxX), nearest(vertex.y(), cube.minY, cube.maxY), nearest(vertex.z(), cube.minZ, cube.maxZ)
            );
            Vector3f grown = new Vector3f(vertex.x(), vertex.y(), vertex.z()).sub(base).mul(growth).add(base);
            this.inner[i] = base.mul(UNIT);
            this.outer[i] = grown.mul(UNIT);
         }
         this.across = new Vector3f(this.inner[1]).sub(this.inner[0]);
         this.down = new Vector3f(this.inner[3]).sub(this.inner[0]);
         ModelPart.Vertex[] original = polygon.vertices();
         Vector3f first = new Vector3f(original[1].x() - original[0].x(), original[1].y() - original[0].y(), original[1].z() - original[0].z());
         Vector3f second = new Vector3f(original[2].x() - original[0].x(), original[2].y() - original[0].y(), original[2].z() - original[0].z());
         this.turned = first.cross(second).dot(this.normal) < 0.0F;
      }

      private static float nearest(float value, float low, float high) {
         return value > (low + high) * 0.5F ? high : low;
      }

      private static ModelPart.Vertex[] byTexture(ModelPart.Vertex[] vertices) {
         float left = Float.MAX_VALUE, top = Float.MAX_VALUE;
         for (ModelPart.Vertex vertex : vertices) {
            left = Math.min(left, vertex.u());
            top = Math.min(top, vertex.v());
         }
         ModelPart.Vertex[] result = new ModelPart.Vertex[CORNERS];
         for (ModelPart.Vertex vertex : vertices) {
            boolean right = vertex.u() > left, bottom = vertex.v() > top;
            result[bottom ? right ? 2 : 3 : right ? 1 : 0] = vertex;
         }
         return result;
      }

      private int left(SkinMask mask) {
         return Math.round(this.vertices[0].u() * mask.size);
      }

      private int top(SkinMask mask) {
         return Math.round(this.vertices[0].v() * mask.size);
      }

      private int columns(SkinMask mask) {
         return Math.round((this.vertices[1].u() - this.vertices[0].u()) * mask.size);
      }

      private int rows(SkinMask mask) {
         return Math.round((this.vertices[3].v() - this.vertices[0].v()) * mask.size);
      }

      void build(FloatArrayList mesh, SkinMask mask, Side[] sides) {
         int columns = this.columns(mask), rows = this.rows(mask), left = this.left(mask), top = this.top(mask);
         boolean any = false;
         for (int y = 0; y < rows; y++) {
            for (int x = 0; x < columns; x++) {
               if (!mask.isSolid(left + x, top + y)) {
                  continue;
               }
               any = true;
               float x0 = (float) x / columns, x1 = (x + 1.0F) / columns, y0 = (float) y / rows, y1 = (y + 1.0F) / rows;
               float u = (left + x + 0.5F) / mask.size, v = (top + y + 0.5F) / mask.size, spread = TEXEL_SPREAD / mask.size;
               if (this.isOpen(mask, sides, x - 1, y, x0, (y0 + y1) * 0.5F)) {
                  this.wall(mesh, x0, y0, x0, y1, this.across, -1.0F, u, v, spread);
               }
               if (this.isOpen(mask, sides, x + 1, y, x1, (y0 + y1) * 0.5F)) {
                  this.wall(mesh, x1, y0, x1, y1, this.across, 1.0F, u, v, spread);
               }
               if (this.isOpen(mask, sides, x, y - 1, (x0 + x1) * 0.5F, y0)) {
                  this.wall(mesh, x0, y0, x1, y0, this.down, -1.0F, u, v, spread);
               }
               if (this.isOpen(mask, sides, x, y + 1, (x0 + x1) * 0.5F, y1)) {
                  this.wall(mesh, x0, y1, x1, y1, this.down, 1.0F, u, v, spread);
               }
            }
         }
         if (any) {
            float[][] uv = new float[CORNERS][];
            for (int i = 0; i < CORNERS; i++) {
               uv[i] = new float[]{this.vertices[i].u(), this.vertices[i].v()};
            }
            this.quad(mesh, this.normal, this.outer, uv);
         }
      }

      private boolean isOpen(SkinMask mask, Side[] sides, int column, int row, float s, float t) {
         if (column >= 0 && row >= 0 && column < this.columns(mask) && row < this.rows(mask)) {
            return !mask.isSolid(this.left(mask) + column, this.top(mask) + row);
         }
         Vector3f edge = point(this.inner, s, t);
         for (Side other : sides) {
            if (other != this && other.touches(edge)) {
               Vector3f offset = edge.sub(other.inner[0], new Vector3f());
               int columns = other.columns(mask), rows = other.rows(mask);
               int x = Math.clamp((int) Math.floor(offset.dot(other.across) / other.across.lengthSquared() * columns), 0, columns - 1);
               int y = Math.clamp((int) Math.floor(offset.dot(other.down) / other.down.lengthSquared() * rows), 0, rows - 1);
               return !mask.isSolid(other.left(mask) + x, other.top(mask) + y);
            }
         }
         return true;
      }

      private boolean touches(Vector3fc point) {
         return Math.abs(point.sub(this.inner[0], new Vector3f()).dot(this.normal)) < TOUCHING;
      }

      private static Vector3f point(Vector3f[] corners, float s, float t) {
         Vector3f high = corners[0].lerp(corners[1], s, new Vector3f());
         return high.lerp(corners[3].lerp(corners[2], s, new Vector3f()), t);
      }

      private void wall(FloatArrayList mesh, float s0, float t0, float s1, float t1, Vector3f direction, float sign, float u, float v, float spread) {
         Vector3f[] corners = {point(this.inner, s0, t0), point(this.inner, s1, t1), point(this.outer, s1, t1), point(this.outer, s0, t0)};
         float[][] uv = {{u - spread, v - spread}, {u + spread, v - spread}, {u + spread, v + spread}, {u - spread, v + spread}};
         this.quad(mesh, direction.normalize(sign, new Vector3f()), corners, uv);
      }

      private void quad(FloatArrayList mesh, Vector3f normal, Vector3f[] corners, float[][] uv) {
         Vector3f first = corners[1].sub(corners[0], new Vector3f()), second = corners[2].sub(corners[0], new Vector3f());
         boolean reversed = first.cross(second).dot(normal) < 0.0F != this.turned;
         mesh.add(normal.x);
         mesh.add(normal.y);
         mesh.add(normal.z);
         for (int i = 0; i < CORNERS; i++) {
            int corner = reversed ? CORNERS - 1 - i : i;
            mesh.add(corners[corner].x);
            mesh.add(corners[corner].y);
            mesh.add(corners[corner].z);
            mesh.add(uv[corner][0]);
            mesh.add(uv[corner][1]);
         }
      }
   }
}
