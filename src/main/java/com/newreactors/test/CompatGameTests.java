package com.newreactors.test;

import com.newreactors.block.FluidTankTile;
import com.newreactors.block.MachineTile;
import com.newreactors.core.NewReactors;
import com.newreactors.core.Registration;
import com.newreactors.init.ModFluids;
import com.newreactors.init.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * Compatibilité câbles / tuyaux des autres mods (ATM10). Générés seulement pour les mods présents :
 * python3 tools/fetch_atm10_mods.py puis ./gradlew runCompatGameTestServer.
 *
 * Ligne x=1..5, y=1, z=3 du gabarit 7×7×7 : source (x1), 3 blocs de câble/tuyau (x2..x4), puits (x5) ;
 * pour l'énergie, une machine branchée en dérivation sur le câble du milieu (3,1,4).
 */
@GameTestHolder(NewReactors.MODID)
public final class CompatGameTests {

    private CompatGameTests() {}

    private static final String TEMPLATE = NewReactors.MODID + ":empty7";

    /**
     * Câble/tuyau d'un autre mod ; {@code extractFromSource} : le tuyau doit être mis en extraction côté source
     * (Pipez, EnderIO) ; {@code conduit} : type de conduit EnderIO ajouté au bloc enderio:conduit.
     */
    private record Pipe(String id, boolean extractFromSource, String conduit) {
        Pipe(String id, boolean extractFromSource) { this(id, extractFromSource, null); }
        String mod() { return id.substring(0, id.indexOf(':')); }
        String name() { return conduit == null ? id.replace(':', '_') : id.replace(':', '_') + "_" + conduit; }
        Block block() { return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)); }
    }

    private static final List<Pipe> ENERGY = List.of(
            new Pipe("mekanism:basic_universal_cable", false),
            new Pipe("pipez:energy_pipe", true),
            new Pipe("pipez:universal_pipe", true),
            new Pipe("powah:energy_cable_basic", false),
            new Pipe("enderio:conduit", true, "energy"));

    private static final List<Pipe> FLUID = List.of(
            new Pipe("mekanism:basic_mechanical_pipe", false),
            new Pipe("pipez:fluid_pipe", true),
            new Pipe("pipez:universal_pipe", true),
            new Pipe("moderndynamics:fluid_pipe", false),
            new Pipe("immersiveengineering:fluid_pipe", false),
            new Pipe("enderio:conduit", true, "fluid"));

    private static final List<Pipe> ITEM = List.of(
            new Pipe("pipez:item_pipe", true),
            new Pipe("pipez:universal_pipe", true),
            new Pipe("enderio:conduit", true, "item"));

    @GameTestGenerator
    public static Collection<TestFunction> generate() {
        List<TestFunction> out = new ArrayList<>();
        for (Pipe p : ENERGY) add(out, p, "energy", h -> energy(h, p));
        for (Pipe p : FLUID) {
            add(out, p, "fluid", h -> fluid(h, p, "demineralized_water"));
            add(out, p, "gas", h -> fluid(h, p, "uf6_natural"));
        }
        for (Pipe p : ITEM) add(out, p, "items", h -> items(h, p));
        // uranium brut d'autres mods (All The Ores, Mekanism, Powah) accepté par le broyeur via les tags c:
        // (tags lus à l'exécution : ils ne sont pas encore chargés ici)
        if (ModList.get().isLoaded("mekanism") || ModList.get().isLoaded("alltheores") || ModList.get().isLoaded("powah"))
            out.add(new TestFunction("compat", "compat_crusher_foreign_uranium", TEMPLATE, 400, 0L, true, CompatGameTests::crusherForeign));
        return out;
    }

    private static void add(List<TestFunction> out, Pipe p, String what, Consumer<GameTestHelper> test) {
        if (!ModList.get().isLoaded(p.mod()) || !BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse(p.id()))) return;
        out.add(new TestFunction("compat", "compat_" + what + "_" + p.name(), TEMPLATE, 300, 0L, true, test));
    }

    // ------------------------------------------------------------------ énergie

    /** Batterie chargée → câble → batterie vide, + broyeur sur le câble : les deux doivent recevoir. */
    private static void energy(GameTestHelper h, Pipe p) {
        BlockPos src = new BlockPos(1, 1, 3), dst = new BlockPos(5, 1, 3), machine = new BlockPos(3, 1, 4);
        line(h, p);
        h.setBlock(src, block("battery"));
        h.setBlock(dst, block("battery"));
        h.setBlock(machine, block("crusher_mk1"));
        refresh(h, p);
        extract(h, p, new BlockPos(2, 1, 3), Direction.WEST);
        IEnergyStorage in = energy(h, src);
        for (int i = 0; i < 50; i++) in.receiveEnergy(10_000, false); // face null : pas de contrôle de chaîne
        h.succeedWhen(() -> {
            int b = energy(h, dst).getEnergyStored();
            int m = energy(h, machine).getEnergyStored();
            h.assertTrue(b > 0, p.id() + " : batterie aval jamais chargée (machine=" + m + ", source=" + energy(h, src).getEnergyStored()
                    + ", capCâbleCôtéSource=" + (h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(new BlockPos(2, 1, 3)), Direction.WEST) != null)
                    + ", état=" + h.getBlockState(new BlockPos(2, 1, 3)) + ")");
            h.assertTrue(m > 0, p.id() + " : broyeur jamais alimenté (batterie aval=" + b + ")");
        });
    }

    // ------------------------------------------------------------------ fluides

    /**
     * Réservoir plein → tuyau → réservoir vide (fluide liquide ou gaz du mod).
     * Tuyau passif : le réservoir se vide par gravité dedans (posé dessus pour un liquide, dessous pour un gaz) ;
     * tuyau à extraction (Pipez) : réservoir sur le côté, tuyau réglé en extraction.
     */
    private static void fluid(GameTestHelper h, Pipe p, String fluidName) {
        Fluid f = BuiltInRegistries.FLUID.get(Registration.rl(fluidName));
        boolean gas = f.getFluidType().isLighterThanAir();
        BlockPos src = p.extractFromSource() ? new BlockPos(1, 1, 3) : new BlockPos(2, gas ? 0 : 2, 3);
        BlockPos dst = new BlockPos(5, 1, 3);
        line(h, p);
        h.setBlock(src, block("fluid_tank"));
        h.setBlock(dst, block("fluid_tank"));
        refresh(h, p);
        extract(h, p, new BlockPos(2, 1, 3), Direction.WEST);
        FluidTankTile a = (FluidTankTile) h.getBlockEntity(src);
        int filled = a.getHandler().fill(new FluidStack(f, 8000), IFluidHandler.FluidAction.EXECUTE);
        h.assertTrue(filled > 0, "réservoir source non rempli");
        h.succeedWhen(() -> {
            FluidStack got = ((FluidTankTile) h.getBlockEntity(dst)).getFluid();
            IFluidHandler pipe = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(new BlockPos(2, 1, 3)), Direction.WEST);
            IFluidHandler last = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(new BlockPos(4, 1, 3)), Direction.EAST);
            h.assertTrue(got.getAmount() > 0 && got.getFluid().isSame(f), p.id() + " : rien reçu (" + fluidName + ") ; source="
                    + a.getFluid().getAmount() + " capTuyauCôtéSource=" + (pipe != null) + " capTuyauCôtéPuits=" + (last != null)
                    + " état=" + h.getBlockState(new BlockPos(2, 1, 3)) + eioState(h, p, new BlockPos(2, 1, 3), Direction.WEST)
                    + eioState(h, p, new BlockPos(4, 1, 3), Direction.EAST));
        });
    }

    // ------------------------------------------------------------------ items

    /** Coffre (uraninite brute) → tuyau → broyeur (entrée), puis broyeur (sortie) → tuyau → coffre. */
    private static void items(GameTestHelper h, Pipe p) {
        BlockPos chestIn = new BlockPos(1, 1, 3), crusher = new BlockPos(5, 1, 3);
        BlockPos chestOut = new BlockPos(5, 1, 1), up = new BlockPos(5, 1, 2);
        line(h, p);
        place(h, p, up);
        h.setBlock(chestIn, Blocks.CHEST);
        h.setBlock(crusher, block("crusher_mk1"));
        h.setBlock(chestOut, Blocks.CHEST);
        refresh(h, p);
        refresh(h, up);
        if (p.conduit() != null) eioConnect(h, p, up);
        extract(h, p, new BlockPos(2, 1, 3), Direction.WEST);
        extract(h, p, up, Direction.SOUTH);
        IItemHandler chest = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestIn), Direction.EAST);
        chest.insertItem(0, new ItemStack(ModItems.RAW_URANINITE, 4), false);
        MachineTile tile = (MachineTile) h.getBlockEntity(crusher);
        h.onEachTick(() -> tile.energyCap(null).receiveEnergy(10_000, false));
        h.succeedWhen(() -> {
            IItemHandler out = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestOut), Direction.SOUTH);
            boolean ok = false;
            for (int i = 0; i < out.getSlots(); i++) ok |= out.getStackInSlot(i).is(ModItems.CRUSHED_URANINITE);
            h.assertTrue(ok, p.id() + " : uraninite concassée jamais sortie du broyeur ; entrée broyeur="
                    + tile.getItemHandler().getStackInSlot(0) + " sortie=" + tile.getItemHandler().getStackInSlot(1)
                    + eioState(h, p, new BlockPos(2, 1, 3), Direction.WEST) + eioState(h, p, new BlockPos(4, 1, 3), Direction.EAST)
                    + eioState(h, p, new BlockPos(5, 1, 2), Direction.SOUTH));
        });
    }

    /** Chaque uranium brut d'un autre mod présent dans #newreactors:crushable_uranium est broyé (un broyeur chacun). */
    private static void crusherForeign(GameTestHelper h) {
        List<net.minecraft.world.item.Item> raws = new ArrayList<>();
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(MachineTile.CRUSHABLE_URANIUM))
            if (!BuiltInRegistries.ITEM.getKey(holder.value()).getNamespace().equals(NewReactors.MODID)) raws.add(holder.value());
        h.assertTrue(!raws.isEmpty(), "aucun uranium brut d'un autre mod dans #newreactors:crushable_uranium");
        BlockPos[] slots = {new BlockPos(1, 1, 1), new BlockPos(3, 1, 1), new BlockPos(5, 1, 1), new BlockPos(1, 1, 5), new BlockPos(3, 1, 5), new BlockPos(5, 1, 5)};
        h.assertTrue(raws.size() <= slots.length, "trop d'items : " + raws);
        List<MachineTile> tiles = new ArrayList<>();
        for (int i = 0; i < raws.size(); i++) {
            h.setBlock(slots[i], block("crusher_mk1"));
            MachineTile t = (MachineTile) h.getBlockEntity(slots[i]);
            t.getItemHandler().setStackInSlot(0, new ItemStack(raws.get(i), 2));
            tiles.add(t);
        }
        NewReactors.LOGGER.info("broyeur, uranium d'autres mods : {}", raws.stream().map(BuiltInRegistries.ITEM::getKey).toList());
        h.onEachTick(() -> tiles.forEach(t -> t.energyCap(null).receiveEnergy(10_000, false)));
        h.succeedWhen(() -> {
            for (int i = 0; i < tiles.size(); i++)
                h.assertTrue(tiles.get(i).getItemHandler().getStackInSlot(1).is(ModItems.CRUSHED_URANINITE),
                        BuiltInRegistries.ITEM.getKey(raws.get(i)) + " non broyé");
        });
    }

    // ------------------------------------------------------------------ outils

    private static Block block(String name) { return BuiltInRegistries.BLOCK.get(Registration.rl(name)); }

    private static IEnergyStorage energy(GameTestHelper h, BlockPos rel) {
        return h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(rel), null);
    }

    private static void line(GameTestHelper h, Pipe p) {
        for (int x = 2; x <= 4; x++) place(h, p, new BlockPos(x, 1, 3));
    }

    private static void place(GameTestHelper h, Pipe p, BlockPos rel) {
        h.setBlock(rel, p.block());
        if (p.conduit() == null) return;
        try {
            BlockEntity be = h.getBlockEntity(rel);
            Object holder = eioConduit(h, p.conduit());
            for (var m : be.getClass().getMethods())
                if (m.getName().equals("addConduit") && m.getParameterCount() == 3) { m.invoke(be, holder, Direction.UP, null); return; }
            throw new IllegalStateException("addConduit introuvable");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("EnderIO : " + e, e);
        }
    }

    private static Object eioConduit(GameTestHelper h, String name) {
        var key = net.minecraft.resources.ResourceKey.<Object>createRegistryKey(ResourceLocation.parse("enderio:conduit"));
        return h.getLevel().registryAccess().registryOrThrow(key)
                .getHolderOrThrow(net.minecraft.resources.ResourceKey.create(key, ResourceLocation.parse("enderio:" + name)));
    }

    /** Recalcule les connexions des tuyaux comme après une pose par un joueur. */
    private static void refresh(GameTestHelper h, Pipe p) {
        for (int x = 2; x <= 4; x++) refresh(h, new BlockPos(x, 1, 3));
        if (p.conduit() != null) for (int x = 2; x <= 4; x++) eioConnect(h, p, new BlockPos(x, 1, 3));
    }

    private static String eioState(GameTestHelper h, Pipe p, BlockPos rel, Direction side) {
        if (p.conduit() == null) return "";
        BlockEntity be = h.getBlockEntity(rel);
        Object holder = eioConduit(h, p.conduit());
        try {
            Class<?> hc = net.minecraft.core.Holder.class;
            return " [" + rel.toShortString() + " " + side + " statut=" + be.getClass().getMethod("getConnectionStatus", hc, Direction.class).invoke(be, holder, side)
                    + " config=" + be.getClass().getMethod("getConnectionConfig", hc, Direction.class).invoke(be, holder, side) + "]";
        } catch (ReflectiveOperationException e) {
            return " [eio ?" + e + "]";
        }
    }

    /** EnderIO : raccorde le conduit à ses voisins (posés après lui dans le test). */
    private static void eioConnect(GameTestHelper h, Pipe p, BlockPos rel) {
        BlockEntity be = h.getBlockEntity(rel);
        Object holder = eioConduit(h, p.conduit());
        try {
            var m = be.getClass().getMethod("tryConnectTo", net.minecraft.core.Holder.class, Direction.class, boolean.class);
            for (Direction d : Direction.values()) m.invoke(be, holder, d, true);
            Class<?> hc = net.minecraft.core.Holder.class;
            var status = be.getClass().getMethod("getConnectionStatus", hc, Direction.class);
            for (Direction d : Direction.values())
                if (String.valueOf(status.invoke(be, holder, d)).equals("CONNECTED_BLOCK")) eioConfigure(h, p, rel, d, true, false);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(p.name() + " : tryConnectTo : " + e, e);
        }
    }

    private static void refresh(GameTestHelper h, BlockPos rel) {
        ServerLevel w = h.getLevel();
        BlockPos abs = h.absolutePos(rel);
        BlockState s = w.getBlockState(abs);
        BlockState u = Block.updateFromNeighbourShapes(s, w, abs);
        if (u != s) w.setBlock(abs, u, Block.UPDATE_ALL);
        for (Direction d : Direction.values()) w.getBlockState(abs).handleNeighborChanged(w, abs, w.getBlockState(abs.relative(d)).getBlock(), abs.relative(d), false);
    }

    /** EnderIO : connexion côté source passée en extraction permanente (comme dans le menu du conduit). */
    private static void eioExtract(GameTestHelper h, Pipe p, BlockPos rel, Direction side) {
        eioConfigure(h, p, rel, side, false, true);
    }

    /** EnderIO : règle une connexion conduit → bloc (insertion / extraction, redstone ignorée). */
    private static void eioConfigure(GameTestHelper h, Pipe p, BlockPos rel, Direction side, boolean insert, boolean extract) {
        BlockEntity be = h.getBlockEntity(rel);
        Object holder = eioConduit(h, p.conduit());
        try {
            Class<?> hc = net.minecraft.core.Holder.class;
            Object cfg = be.getClass().getMethod("getConnectionConfig", hc, Direction.class).invoke(be, holder, side);
            Class<?> rc = Class.forName("com.enderio.enderio.api.io.RedstoneControl");
            Object always = rc.getField("ALWAYS_ACTIVE").get(null);
            for (var m : cfg.getClass().getMethods()) {
                if (m.getName().equals("withIsInsert")) cfg = m.invoke(cfg, insert);
            }
            for (var m : cfg.getClass().getMethods()) {
                if (m.getName().equals("withIsExtract")) cfg = m.invoke(cfg, extract);
            }
            for (var m : cfg.getClass().getMethods()) {
                if (m.getName().equals("withExtractRedstoneControl")) cfg = m.invoke(cfg, always);
            }
            for (var m : be.getClass().getMethods())
                if (m.getName().equals("setConnectionConfig") && m.getParameterCount() == 3) m.invoke(be, holder, side, cfg);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(p.name() + " : réglage EnderIO : " + e, e);
        }
    }

    /** Pipez : un tuyau n'extrait que sur les faces réglées à la clé ; équivalent par réflexion. */
    private static void extract(GameTestHelper h, Pipe p, BlockPos rel, Direction side) {
        if (!p.extractFromSource()) return;
        if (p.conduit() != null) {
            eioExtract(h, p, rel, side);
            return;
        }
        BlockState st = h.getBlockState(rel);
        for (var prop : st.getProperties())
            if (prop.getName().equals("has_data") && prop instanceof net.minecraft.world.level.block.state.properties.BooleanProperty b)
                h.setBlock(rel, st.setValue(b, true));
        BlockEntity be = h.getBlockEntity(rel);
        try {
            be.getClass().getMethod("setExtracting", Direction.class, boolean.class).invoke(be, side, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(p.id() + " : setExtracting introuvable", e);
        }
    }
}
