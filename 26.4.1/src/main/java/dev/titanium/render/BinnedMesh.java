package dev.titanium.render;

import dev.titanium.core.geometry.FaceBins;
import java.nio.ByteBuffer;

public interface BinnedMesh {
   FaceBins titanium$bins();

   void titanium$setBins(FaceBins bins);

   void titanium$setCorners(ByteBuffer corners);
}
