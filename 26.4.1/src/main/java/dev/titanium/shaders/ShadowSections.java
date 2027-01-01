package dev.titanium.shaders;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.SectionPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

final class ShadowSections {
   private static final float HALF = 8.0F;
   private static final float RADIUS = 14.0F;
   private final List<SectionRenderDispatcher.RenderSection> found = new ArrayList<>();

   List<SectionRenderDispatcher.RenderSection> collect(ViewArea area, Vec3 camera, Matrix4f light, float reach) {
      this.found.clear();
      RotatingSectionStorage<SectionRenderDispatcher.RenderSection> sections = area.getSections();
      SectionPos center = area.getCameraSectionPos();
      int range = Math.min(sections.radius(), (int) Math.ceil(reach * 1.5F / 16.0F) + 1);
      float limit = reach + RADIUS;
      for (int z = center.z() - range; z <= center.z() + range; z++) {
         for (int x = center.x() - range; x <= center.x() + range; x++) {
            for (int y = area.minSectionY(); y <= area.maxSectionY(); y++) {
               float px = (float) (x * 16.0 - camera.x) + HALF, py = (float) (y * 16.0 - camera.y) + HALF, pz = (float) (z * 16.0 - camera.z) + HALF;
               float lx = light.m00() * px + light.m10() * py + light.m20() * pz, ly = light.m01() * px + light.m11() * py + light.m21() * pz;
               if (Math.abs(lx) > limit || Math.abs(ly) > limit) {
                  continue;
               }
               SectionRenderDispatcher.RenderSection section = sections.getValue(x, y, z);
               if (section != null && section.getSectionMesh().hasRenderableLayers()) {
                  this.found.add(section);
               }
            }
         }
      }
      return this.found;
   }
}
