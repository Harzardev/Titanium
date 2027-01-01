package dev.titanium.qol.skin;

import com.mojang.blaze3d.platform.NativeImage;
import dev.titanium.mixin.qol.ModelPartAccessor;
import dev.titanium.qol.QualityOfLife;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

public final class SkinLayers {
   private static final boolean OTHER_MOD = FabricLoader.getInstance().isModLoaded("skinlayers3d");
   private static final Map<Identifier, SkinMask> DOWNLOADED = new ConcurrentHashMap<>();
   private static final Map<Identifier, Bundled> BUNDLED = new HashMap<>();

   private SkinLayers() {
   }

   public static boolean isBlocked() {
      return OTHER_MOD;
   }

   private static boolean isOn() {
      return QualityOfLife.SKIN_LAYERS.on() && !OTHER_MOD;
   }

   public static void attach(SkinLayer.Wearer wearer, ModelPart... parts) {
      for (ModelPart part : parts) {
         List<ModelPart.Cube> cubes = ((ModelPartAccessor) (Object) part).titanium$cubes();
         for (ModelPart.Cube cube : cubes) {
            ((LayeredCube) cube).titanium$layer(new SkinLayer(wearer, cube));
         }
      }
   }

   public static void remember(Identifier texture, NativeImage image) {
      SkinMask mask = SkinMask.of(image);
      if (mask != null) {
         DOWNLOADED.put(texture, mask);
      }
   }

   public static SkinMask worn(AvatarRenderState state) {
      double reach = QualityOfLife.SKIN_DISTANCE.get();
      return isOn() && !state.isSpectator && state.distanceToCameraSq <= reach * reach ? find(state.skin.body().texturePath()) : null;
   }

   public static SkinMask held(Identifier texture) {
      return isOn() ? find(texture) : null;
   }

   private static SkinMask find(Identifier texture) {
      SkinMask downloaded = DOWNLOADED.get(texture);
      if (downloaded != null) {
         return downloaded;
      }
      AbstractTexture handle = Minecraft.getInstance().getTextureManager().getTexture(texture);
      Bundled known = BUNDLED.get(texture);
      if (known == null || known.handle != handle) {
         known = new Bundled(handle, read(texture));
         BUNDLED.put(texture, known);
      }
      return known.mask;
   }

   private static SkinMask read(Identifier texture) {
      Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(texture);
      if (resource.isEmpty()) {
         return null;
      }
      try (InputStream stream = resource.get().open(); NativeImage image = NativeImage.read(stream)) {
         return SkinMask.of(image);
      } catch (IOException | RuntimeException e) {
         return null;
      }
   }

   private record Bundled(AbstractTexture handle, SkinMask mask) {
   }
}
