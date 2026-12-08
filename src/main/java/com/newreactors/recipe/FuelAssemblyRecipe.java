package com.newreactors.recipe;

import com.mojang.serialization.MapCodec;
import com.newreactors.material.MaterialNBT;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;

/**
 * Assemblage combustible : copie les données matière (composant newreactors:material) d'une pastille vers
 * l'assemblage. Sans ça, l'assemblage sortirait avec l'uranium naturel par défaut.
 * JSON identique à minecraft:crafting_shapeless, type newreactors:fuel_assembly.
 */
public class FuelAssemblyRecipe extends ShapelessRecipe {

    public static final RecipeSerializer<FuelAssemblyRecipe> SERIALIZER = new RecipeSerializer<>() {
        private final MapCodec<FuelAssemblyRecipe> codec = RecipeSerializer.SHAPELESS_RECIPE.codec()
                .xmap(FuelAssemblyRecipe::new, r -> r);
        private final StreamCodec<RegistryFriendlyByteBuf, FuelAssemblyRecipe> stream = RecipeSerializer.SHAPELESS_RECIPE
                .streamCodec().map(FuelAssemblyRecipe::new, r -> r);

        @Override public MapCodec<FuelAssemblyRecipe> codec() { return codec; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, FuelAssemblyRecipe> streamCodec() { return stream; }
    };

    public FuelAssemblyRecipe(ShapelessRecipe base) {
        super(base.getGroup(), base.category(), base.getResultItem(null), base.getIngredients());
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack out = super.assemble(input, registries);
        for (int i = 0; i < input.size(); i++) {
            ItemStack s = input.getItem(i);
            if (MaterialNBT.has(s)) {
                MaterialNBT.set(out, MaterialNBT.get(s));
                break;
            }
        }
        return out;
    }

    @Override
    public RecipeSerializer<?> getSerializer() { return SERIALIZER; }
}
