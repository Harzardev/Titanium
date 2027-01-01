package dev.titanium.mixin.qol;

import java.util.List;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ModelPart.class)
public interface ModelPartAccessor {
   @Accessor("cubes")
   List<ModelPart.Cube> titanium$cubes();
}
