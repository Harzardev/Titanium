package dev.titanium.api;

import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;

public interface RecipeSource {
   String ENTRYPOINT = "titanium:recipes";

   void addRecipes(HolderLookup.Provider registries, Consumer<RecipeCard> cards);
}
