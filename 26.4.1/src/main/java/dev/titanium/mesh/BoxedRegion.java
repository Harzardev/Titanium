package dev.titanium.mesh;

import net.minecraft.core.SectionPos;

public interface BoxedRegion {
   BlockBox titanium$box();

   void titanium$open(SectionPos section);

   void titanium$close();
}
