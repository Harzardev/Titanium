package dev.titanium.mixin.chunks;

import dev.titanium.chunks.Unpacked;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LevelChunkSection.class)
abstract class LevelChunkSectionMixin implements Unpacked.Adopting {
   @Shadow
   private short nonEmptyBlockCount;
   @Shadow
   private short fluidCount;
   @Shadow
   @Final
   private PalettedContainer<BlockState> states;
   @Shadow
   private PalettedContainerRO<Holder<Biome>> biomes;

   @Override
   public void titanium$adopt(Object fresh) {
      LevelChunkSectionMixin section = (LevelChunkSectionMixin) fresh;
      this.nonEmptyBlockCount = section.nonEmptyBlockCount;
      this.fluidCount = section.fluidCount;
      ((Unpacked.Adopting) this.states).titanium$adopt(section.states);
      this.biomes = section.biomes;
   }
}
