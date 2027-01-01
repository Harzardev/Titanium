package dev.titanium.qol;

import net.minecraft.resources.Identifier;

public interface Moving {
   void titanium$setting(Toggle setting);

   static Toggle find(Identifier sprite) {
      String path = sprite.getPath();
      if (!path.startsWith("block/") && !path.startsWith("item/")) {
         return null;
      }
      if (path.contains("water")) {
         return QualityOfLife.MOVING_WATER;
      }
      if (path.contains("lava") || path.contains("magma")) {
         return QualityOfLife.MOVING_LAVA;
      }
      if (path.contains("fire") || path.contains("portal")) {
         return QualityOfLife.MOVING_FIRE;
      }
      return QualityOfLife.MOVING_REST;
   }
}
