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

    /** Gaz : monte en colonne, puis s'étale sous le plafond (rien au sol ni le long de la colonne). */
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void gasRises(GameTestHelper h) {
        NRFluid steam = fluid("clean_steam");
        for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, 4, z), Blocks.GLASS);
        h.setBlock(new BlockPos(2, 1, 2), steam.block);
        h.succeedWhen(() -> {
            h.assertTrue(h.getBlockState(new BlockPos(2, 3, 2)).getFluidState().getType().isSame(steam.source), "colonne");
            h.assertTrue(h.getBlockState(new BlockPos(3, 3, 2)).getFluidState().getType().isSame(steam.source), "nappe sous plafond");
            h.assertTrue(h.getBlockState(new BlockPos(3, 1, 2)).getFluidState().isEmpty(), "pas de nappe au sol");
            h.assertTrue(h.getBlockState(new BlockPos(3, 2, 2)).getFluidState().isEmpty(), "pas de nappe le long de la colonne");
        });
    }

    /** Filon : le configured feature (taille lue en config) pose bien du minerai dans la pierre. */
    @GameTest(template = "empty")
    public static void oreVeinFromConfig(GameTestHelper h) {
        for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        var reg = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.CONFIGURED_FEATURE);
        var feature = reg.get(com.newreactors.core.Registration.rl("uranium_ore"));
        h.assertTrue(feature != null && feature.feature() instanceof com.newreactors.worldgen.ConfigOreFeature, "feature config_ore");
        feature.place(h.getLevel(), h.getLevel().getChunkSource().getGenerator(), h.getLevel().getRandom(), h.absolutePos(new BlockPos(2, 2, 2)));
        int n = 0;
        for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++)
            if (h.getBlockState(new BlockPos(x, y, z)).is(com.newreactors.init.ModBlocks.URANIUM_ORE)) n++;
        h.assertTrue(n > 0, "aucun minerai posé");
        h.succeed();
    }

    /** Placement : nombre de filons et Y entre les bornes de la config (défauts 1.10.2). */
    @GameTest(template = "empty")
    public static void orePlacementFromConfig(GameTestHelper h) {
        var p = new com.newreactors.worldgen.ConfigOrePlacement("uranium_ore");
        var o = com.newreactors.core.NRConfig.ore("uranium_ore");
        var list = p.getPositions(null, h.getLevel().getRandom(), BlockPos.ZERO).toList();
        h.assertTrue(list.size() == o.veinsPerChunk(), "filons : " + list.size());
        for (BlockPos q : list) {
            h.assertTrue(q.getY() >= o.min() && q.getY() <= o.max(), "Y hors bornes : " + q.getY());
            h.assertTrue(q.getX() >= 0 && q.getX() < 16 && q.getZ() >= 0 && q.getZ() < 16, "hors chunk : " + q);
        }
        h.assertTrue(com.newreactors.core.NRConfig.oreKey(com.newreactors.init.ModBlocks.NEBRIUM_ORE).equals("nebrium_ore_end"), "clé Nébrium");
        h.succeed();
    }

    /** Réacteur MK1 5×5×5 (zone 7×7×7 : les GameTests sont entourés de barrières) : la coque passe en texture formée, puis redevient normale si on retire une arête. */
    @GameTest(template = "empty7", timeoutTicks = 200)
    public static void reactorMk1Forms(GameTestHelper h) {
        var casing = com.newreactors.init.ModReactors.CASING;
        for (int x = 0; x < 5; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 5; z++) {
            boolean shell = x == 0 || x == 4 || y == 0 || y == 4 || z == 0 || z == 4;
            h.setBlock(new BlockPos(x + 1, y + 1, z + 1), shell ? casing : Blocks.AIR);
        }
        h.setBlock(new BlockPos(3, 3, 1), com.newreactors.init.ModReactors.CONTROLLER_MK1);
        h.setBlock(new BlockPos(3, 3, 5), com.newreactors.init.ModReactors.WATER_PORT);
        h.setBlock(new BlockPos(5, 3, 3), com.newreactors.init.ModReactors.GLASS);
        BlockPos corner = new BlockPos(1, 1, 1), edge = new BlockPos(1, 1, 3), port = new BlockPos(3, 3, 5);
        var formed = com.newreactors.block.FormedBlock.FORMED;
        var none = com.newreactors.block.FormedBlock.Form.NONE;
        int[] phase = {0};
        h.onEachTick(() -> {
            if (phase[0] == 0 && h.getBlockState(corner).getValue(formed) != none && h.getBlockState(port).getValue(formed) != none) {
                phase[0] = 1;
                h.setBlock(edge, Blocks.AIR); // cadre incomplet : structure invalide
            } else if (phase[0] == 1 && h.getBlockState(corner).getValue(formed) == none) {
                h.succeed();
            }
        });
    }

    /** Concasseur MK1 alimenté : uraninite brute -> concassée, face avant allumée pendant la marche. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void crusherProcesses(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 1, 2);
        h.setBlock(p, BuiltInRegistries.BLOCK.get(com.newreactors.core.Registration.rl("crusher_mk1")));
        var tile = (com.newreactors.block.MachineTile) h.getBlockEntity(p);
        tile.getItemHandler().setStackInSlot(0, new net.minecraft.world.item.ItemStack(com.newreactors.init.ModItems.RAW_URANINITE, 2));
        boolean[] lit = {false};
        h.onEachTick(() -> {
            tile.energyCap(null).receiveEnergy(10_000, false);
            if (h.getBlockState(p).getValue(com.newreactors.block.MachineBlock.ACTIVE)) lit[0] = true;
        });
        h.succeedWhen(() -> {
            h.assertTrue(tile.getItemHandler().getStackInSlot(1).is(com.newreactors.init.ModItems.CRUSHED_URANINITE), "pas de sortie");
            h.assertTrue(lit[0], "face avant jamais allumée");
        });
    }

    /** Réservoir cassé : l'objet garde son fluide (composant newreactors:fluid via la loot table). */
    @GameTest(template = "empty")
    public static void fluidTankKeepsFluid(GameTestHelper h) {
        BlockPos p = new BlockPos(2, 1, 2);
        h.setBlock(p, com.newreactors.init.ModTransport.FLUID_TANK);
        var tile = (com.newreactors.block.FluidTankTile) h.getBlockEntity(p);
        int filled = tile.fluidCap(null).fill(new net.neoforged.neoforge.fluids.FluidStack(fluid("sulfuric_acid").source, 1000),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(filled == 1000, "remplissage : " + filled);
        BlockPos abs = h.absolutePos(p);
        var drops = Block.getDrops(h.getLevel().getBlockState(abs), h.getLevel(), abs, h.getLevel().getBlockEntity(abs));
        h.assertTrue(drops.size() == 1, "drops : " + drops);
        var content = drops.get(0).get(com.newreactors.core.NRComponents.FLUID);
        h.assertTrue(content != null && content.copy().getAmount() == 1000, "fluide perdu : " + content);
        h.succeed();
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
