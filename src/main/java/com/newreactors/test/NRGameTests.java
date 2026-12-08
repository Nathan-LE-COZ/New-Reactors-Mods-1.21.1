package com.newreactors.test;

import com.newreactors.core.NRFluid;
import com.newreactors.core.NewReactors;
import com.newreactors.init.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** GameTests : ./gradlew runGameTestServer (pas d'EULA, monde plat jetable). */
@GameTestHolder(NewReactors.MODID)
@PrefixGameTestTemplate(false)
public final class NRGameTests {

    private static final int RECIPES = 132;

    private NRGameTests() {}

    private static NRFluid fluid(String name) {
        for (NRFluid f : ModFluids.DEFS) if (f.name.equals(name)) return f;
        throw new IllegalArgumentException(name);
    }

    /** Toutes les recettes JSON chargées, et chaque tag d'ingrédient résolu (sinon recette incraftable). */
    @GameTest(template = "empty")
    public static void recipesLoad(GameTestHelper h) {
        List<String> bad = new ArrayList<>();
        int n = 0;
        for (RecipeHolder<?> r : h.getLevel().getRecipeManager().getRecipes()) {
            if (!r.id().getNamespace().equals(NewReactors.MODID)) continue;
            n++;
            for (Ingredient i : r.value().getIngredients()) {
                if (!i.isEmpty() && i.hasNoItems()) bad.add(r.id().toString());
            }
        }
        h.assertTrue(n == RECIPES, "recettes chargées : " + n + " / " + RECIPES);
        h.assertTrue(bad.isEmpty(), "ingrédients vides : " + bad);
        h.succeed();
    }

    /** Chaque bloc du mod se pose et tient un tick (BlockEntity, onPlace, état par défaut). */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyBlockPlaces(GameTestHelper h) {
        List<Block> blocks = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            if (BuiltInRegistries.BLOCK.getKey(b).getNamespace().equals(NewReactors.MODID) && !(b instanceof LiquidBlock)) blocks.add(b);
        }
        BlockPos p = new BlockPos(2, 2, 2);
        int[] i = {0};
        h.onEachTick(() -> {
            if (i[0] > 0) h.assertBlockPresent(blocks.get(i[0] - 1), p);
            if (i[0] == blocks.size()) {
                h.setBlock(p, Blocks.AIR);
                h.succeed();
                return;
            }
            h.setBlock(p, blocks.get(i[0]++));
        });
    }

    /** Gaz : monte en colonne, puis s'étale sous le plafond (la source s'étale aussi, comme BlockFluidClassic 1.10). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void gasRises(GameTestHelper h) {
        NRFluid steam = fluid("clean_steam");
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 4, z), Blocks.GLASS);
        h.setBlock(new BlockPos(2, 1, 2), steam.block);
        h.succeedWhen(() -> {
            h.assertTrue(h.getBlockState(new BlockPos(2, 3, 2)).getFluidState().getType().isSame(steam.source), "colonne");
            h.assertTrue(h.getBlockState(new BlockPos(3, 3, 2)).getFluidState().getType().isSame(steam.source), "nappe sous plafond");
        });
    }

    /** Liquide : coule vers le bas comme l'eau. */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void liquidFalls(GameTestHelper h) {
        NRFluid acid = fluid("sulfuric_acid");
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        h.setBlock(new BlockPos(2, 4, 2), acid.block);
        h.succeedWhen(() -> h.assertTrue(
                h.getBlockState(new BlockPos(2, 2, 2)).getFluidState().getType().isSame(acid.source), "acide au sol"));
    }
}
