package com.newreactors.client.manual;

import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lit les recettes réellement chargées (établi + four) pour les afficher dans le manuel.
 * Le manuel reste donc toujours synchro avec les recettes JSON, sans recopier les patterns.
 */
public final class ManualRecipes {

    /** Une recette affichable : 9 cases (liste d'alternatives, vide = case vide) + résultat. */
    public static final class Grid {
        public final List<List<ItemStack>> cells;
        public final ItemStack output;
        public final boolean smelting;

        Grid(List<List<ItemStack>> cells, ItemStack output, boolean smelting) {
            this.cells = cells;
            this.output = output;
            this.smelting = smelting;
        }
    }

    private static Map<ResourceLocation, List<Grid>> cache;
    /** Gestionnaire de recettes ayant servi au cache : reconstruit après /reload ou changement de monde. */
    private static RecipeManager source;

    private ManualRecipes() {}

    /** Recettes produisant cet item. Liste vide si aucune. */
    public static List<Grid> forOutput(ItemStack stack) {
        if (stack.isEmpty()) return Collections.emptyList();
        build();
        List<Grid> l = cache.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        return l == null ? Collections.emptyList() : l;
    }

    private static void build() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (cache == null) cache = new HashMap<>();
            return;
        }
        RecipeManager rm = mc.level.getRecipeManager();
        if (cache != null && source == rm) return;
        source = rm;
        cache = new HashMap<>();
        RegistryAccess ra = mc.level.registryAccess();
        for (RecipeHolder<CraftingRecipe> h : rm.getAllRecipesFor(RecipeType.CRAFTING)) {
            ItemStack out = h.value().getResultItem(ra);
            if (out.isEmpty()) continue;
            List<List<ItemStack>> cells = cells(h.value());
            if (cells == null) continue;
            add(out, new Grid(cells, out, false));
        }
        for (RecipeHolder<SmeltingRecipe> h : rm.getAllRecipesFor(RecipeType.SMELTING)) {
            ItemStack out = h.value().getResultItem(ra);
            List<Ingredient> in = h.value().getIngredients();
            if (out.isEmpty() || in.isEmpty()) continue;
            List<List<ItemStack>> cells = emptyCells();
            cells.set(4, expand(in.get(0)));
            add(out, new Grid(cells, out, true));
        }
    }

    private static void add(ItemStack out, Grid g) {
        cache.computeIfAbsent(BuiltInRegistries.ITEM.getKey(out.getItem()), k -> new ArrayList<>()).add(g);
    }

    /** Convertit une recette en grille 3×3, null si le type de recette n'est pas lisible. */
    private static List<List<ItemStack>> cells(CraftingRecipe r) {
        List<List<ItemStack>> cells = emptyCells();
        List<Ingredient> in = r.getIngredients();
        if (r instanceof ShapedRecipe s) {
            int w = s.getWidth(), h = s.getHeight();
            if (w > 3 || h > 3) return null;
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) cells.set(y * 3 + x, expand(in.get(y * w + x)));
            return cells;
        }
        if (!(r instanceof ShapelessRecipe) || in.size() > 9) return null;
        for (int i = 0; i < in.size(); i++) cells.set(i, expand(in.get(i)));
        return cells;
    }

    private static List<List<ItemStack>> emptyCells() {
        List<List<ItemStack>> cells = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) cells.add(Collections.emptyList());
        return cells;
    }

    /** Ingrédient -> alternatives affichables (quantité 1). */
    private static List<ItemStack> expand(Ingredient ing) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : Arrays.asList(ing.getItems())) out.add(s.copyWithCount(1));
        return out;
    }
}
