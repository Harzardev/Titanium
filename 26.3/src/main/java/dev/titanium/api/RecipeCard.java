package dev.titanium.api;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public record RecipeCard(Component title, List<ItemStack> machine, int columns, List<List<ItemStack>> inputs, List<List<ItemStack>> outputs, Component note) {
   public RecipeCard {
      machine = List.copyOf(machine);
      inputs = inputs.stream().map(List::copyOf).toList();
      outputs = outputs.stream().map(List::copyOf).toList();
      columns = Math.clamp(columns, 1, 9);
   }

   public RecipeCard(Component title, ItemStack machine, List<List<ItemStack>> inputs, List<List<ItemStack>> outputs) {
      this(title, List.of(machine), inputs.size() > 4 ? 3 : Math.max(1, inputs.size()), inputs, outputs, Component.empty());
   }
}
