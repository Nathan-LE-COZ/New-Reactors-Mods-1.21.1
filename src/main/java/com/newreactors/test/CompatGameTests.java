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
        if (ModList.get().isLoaded("fluxnetworks"))
            out.add(new TestFunction("compat", "compat_energy_fluxnetworks", TEMPLATE, 300, 0L, true, CompatGameTests::flux));
        if (ModList.get().isLoaded("xnet"))
        {
            out.add(new TestFunction("compat", "compat_energy_xnet", TEMPLATE, 300, 0L, true, CompatGameTests::xnet));
            out.add(new TestFunction("compat", "compat_fluid_xnet", TEMPLATE, 300, 0L, true, h -> xnetFluid(h, "demineralized_water")));
            out.add(new TestFunction("compat", "compat_gas_xnet", TEMPLATE, 300, 0L, true, h -> xnetFluid(h, "uf6_natural")));
            out.add(new TestFunction("compat", "compat_items_xnet", TEMPLATE, 400, 0L, true, CompatGameTests::xnetItems));
        }
        if (ModList.get().isLoaded("laserio")) {
            out.add(new TestFunction("compat", "compat_energy_laserio", TEMPLATE, 300, 0L, true, CompatGameTests::laserEnergy));
            out.add(new TestFunction("compat", "compat_fluid_laserio", TEMPLATE, 300, 0L, true, h -> laserFluid(h, "demineralized_water")));
            out.add(new TestFunction("compat", "compat_gas_laserio", TEMPLATE, 300, 0L, true, h -> laserFluid(h, "uf6_natural")));
            out.add(new TestFunction("compat", "compat_items_laserio", TEMPLATE, 400, 0L, true, CompatGameTests::laserItems));
        }
        if (ModList.get().isLoaded("refinedstorage")) {
            out.add(new TestFunction("compat", "compat_items_refinedstorage", TEMPLATE, 400, 0L, true, CompatGameTests::rsItems));
            out.add(new TestFunction("compat", "compat_fluid_refinedstorage", TEMPLATE, 300, 0L, true, h -> rsFluid(h, "demineralized_water")));
            out.add(new TestFunction("compat", "compat_gas_refinedstorage", TEMPLATE, 300, 0L, true, h -> rsFluid(h, "uf6_natural")));
        }
        if (ModList.get().isLoaded("integratedtunnels")) {
            out.add(new TestFunction("compat", "compat_energy_integratedtunnels", TEMPLATE, 800, 0L, true, CompatGameTests::itEnergy));
            out.add(new TestFunction("compat", "compat_fluid_integratedtunnels", TEMPLATE, 800, 0L, true, h -> itFluid(h, "demineralized_water")));
            out.add(new TestFunction("compat", "compat_gas_integratedtunnels", TEMPLATE, 800, 0L, true, h -> itFluid(h, "uf6_natural")));
            out.add(new TestFunction("compat", "compat_items_integratedtunnels", TEMPLATE, 800, 0L, true, CompatGameTests::itItems));
        }
        if (ModList.get().isLoaded("alltheores"))
            out.add(new TestFunction("compat", "compat_alltheores_ores_skipped", TEMPLATE, 20, 0L, true, CompatGameTests::allTheOres));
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

    /**
     * Flux Networks : batterie chargée → flux plug ~ réseau sans fil ~ flux point → batterie vide + broyeur.
     * Réseau créé par un joueur factice (comme via le GUI), plug et point connectés dessus.
     */
    private static void flux(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 3), plug = new BlockPos(2, 1, 3), point = new BlockPos(4, 1, 3);
        BlockPos dst = new BlockPos(5, 1, 3), machine = new BlockPos(4, 1, 4);
        h.setBlock(plug, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("fluxnetworks:flux_plug")));
        h.setBlock(point, BuiltInRegistries.BLOCK.get(ResourceLocation.parse("fluxnetworks:flux_point")));
        h.setBlock(src, block("battery"));
        h.setBlock(dst, block("battery"));
        h.setBlock(machine, block("crusher_mk1"));
        try {
            var fp = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(),
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "nr_flux_test"));
            Class<?> data = Class.forName("sonar.fluxnetworks.common.connection.FluxNetworkData");
            Class<?> sec = Class.forName("sonar.fluxnetworks.api.network.SecurityLevel");
            Object inst = data.getMethod("getInstance").invoke(null);
            Object net = data.getMethod("createNetwork", net.minecraft.server.level.ServerPlayer.class, String.class, int.class, sec, String.class)
                    .invoke(inst, fp, "nr_test", 0x33AA33, sec.getField("PUBLIC").get(null), "");
            h.assertTrue(net != null, "réseau Flux non créé");
            for (BlockPos d : List.of(plug, point)) {
                BlockEntity be = h.getBlockEntity(d);
                be.getClass().getMethod("setOwnerUUID", java.util.UUID.class).invoke(be, fp.getUUID());
                Object ok = null;
                for (var m : be.getClass().getMethods()) if (m.getName().equals("connect") && m.getParameterCount() == 1) ok = m.invoke(be, net);
                h.assertTrue(Boolean.TRUE.equals(ok), "connexion Flux refusée : " + d);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Flux Networks : " + e, e);
        }
        IEnergyStorage in = energy(h, src);
        h.onEachTick(() -> in.receiveEnergy(10_000, false)); // XNet sert par priorité : batterie aval d'abord, puis le broyeur
        h.succeedWhen(() -> {
            int b = energy(h, dst).getEnergyStored(), m = energy(h, machine).getEnergyStored();
            h.assertTrue(b > 0 && m > 0, "Flux : batterie aval=" + b + " broyeur=" + m + " source=" + energy(h, src).getEnergyStored());
        });
    }

    /**
     * XNet : contrôleur (2,1,2) contre le connecteur (2,1,3) (obligatoire), câble (3,1,3), connecteur (4,1,3).
     * Canaux et connecteurs réglés comme via le GUI (mode 0 = insertion, 1 = extraction).
     */
    private static final BlockPos XN_C1 = new BlockPos(2, 1, 3), XN_CABLE = new BlockPos(3, 1, 3), XN_C2 = new BlockPos(4, 1, 3),
            XN_CTRL = new BlockPos(2, 1, 2);

    /** Énergie : batterie chargée → XNet → batterie vide + broyeur. */
    private static void xnet(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 3), dst = new BlockPos(5, 1, 3), machine = new BlockPos(4, 1, 4);
        h.setBlock(src, block("battery"));
        h.setBlock(dst, block("battery"));
        h.setBlock(machine, block("crusher_mk1"));
        BlockEntity controller = xnetNetwork(h);
        xnetChannel(controller, 0, "xnet.energy");
        xnetConnector(h, controller, 0, src, Direction.EAST, 1);
        xnetConnector(h, controller, 0, dst, Direction.WEST, 0);
        xnetConnector(h, controller, 0, machine, Direction.NORTH, 0);
        IEnergyStorage in = energy(h, src);
        h.onEachTick(() -> in.receiveEnergy(10_000, false)); // XNet sert par priorité : batterie aval d'abord, puis le broyeur
        h.succeedWhen(() -> {
            int b = energy(h, dst).getEnergyStored(), m = energy(h, machine).getEnergyStored();
            h.assertTrue(b > 0 && m > 0, "XNet : batterie aval=" + b + " broyeur=" + m + " source=" + energy(h, src).getEnergyStored()
                    + xnetDiag(controller));
        });
    }

    /** Fluide (liquide ou gaz du mod) : réservoir plein → XNet → réservoir vide. */
    private static void xnetFluid(GameTestHelper h, String fluidName) {
        Fluid f = BuiltInRegistries.FLUID.get(Registration.rl(fluidName));
        BlockPos src = new BlockPos(1, 1, 3), dst = new BlockPos(5, 1, 3);
        h.setBlock(src, block("fluid_tank"));
        h.setBlock(dst, block("fluid_tank"));
        BlockEntity controller = xnetNetwork(h);
        xnetChannel(controller, 0, "xnet.fluid");
        xnetConnector(h, controller, 0, src, Direction.EAST, 1);
        xnetConnector(h, controller, 0, dst, Direction.WEST, 0);
        FluidTankTile a = (FluidTankTile) h.getBlockEntity(src);
        h.assertTrue(a.getHandler().fill(new FluidStack(f, 8000), IFluidHandler.FluidAction.EXECUTE) > 0, "réservoir source non rempli");
        h.succeedWhen(() -> {
            FluidStack got = ((FluidTankTile) h.getBlockEntity(dst)).getFluid();
            h.assertTrue(got.getAmount() > 0 && got.getFluid().isSame(f), "XNet " + fluidName + " : rien reçu ; source="
                    + a.getFluid().getAmount() + xnetDiag(controller));
        });
    }

    /** Items : coffre → XNet → broyeur (canal 0), broyeur → XNet → coffre (canal 1). */
    private static void xnetItems(GameTestHelper h) {
        BlockPos chestIn = new BlockPos(1, 1, 3), crusher = new BlockPos(5, 1, 3), chestOut = new BlockPos(4, 1, 4);
        h.setBlock(chestIn, Blocks.CHEST);
        h.setBlock(crusher, block("crusher_mk1"));
        h.setBlock(chestOut, Blocks.CHEST);
        BlockEntity controller = xnetNetwork(h);
        xnetChannel(controller, 0, "xnet.item");
        xnetChannel(controller, 1, "xnet.item");
        xnetConnector(h, controller, 0, chestIn, Direction.EAST, 1);
        xnetConnector(h, controller, 0, crusher, Direction.WEST, 0);
        xnetConnector(h, controller, 1, crusher, Direction.WEST, 1);
        xnetConnector(h, controller, 1, chestOut, Direction.NORTH, 0);
        h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestIn), Direction.EAST)
                .insertItem(0, new ItemStack(ModItems.RAW_URANINITE, 4), false);
        MachineTile tile = (MachineTile) h.getBlockEntity(crusher);
        h.onEachTick(() -> tile.energyCap(null).receiveEnergy(10_000, false));
        h.succeedWhen(() -> {
            IItemHandler out = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestOut), Direction.NORTH);
            boolean ok = false;
            for (int i = 0; i < out.getSlots(); i++) ok |= out.getStackInSlot(i).is(ModItems.CRUSHED_URANINITE);
            h.assertTrue(ok, "XNet items : entrée broyeur=" + tile.getItemHandler().getStackInSlot(0) + " sortie="
                    + tile.getItemHandler().getStackInSlot(1) + xnetDiag(controller));
        });
    }

    /** Pose connecteurs, câble puis contrôleur (comme un joueur) et alimente le contrôleur chaque tick. */
    private static BlockEntity xnetNetwork(GameTestHelper h) {
        ServerLevel w = h.getLevel();
        var placer = net.neoforged.neoforge.common.util.FakePlayerFactory.get(w,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "nr_xnet_test"));
        for (var e : List.of(java.util.Map.entry(XN_C1, "xnet:connector"), java.util.Map.entry(XN_CABLE, "xnet:netcable"),
                java.util.Map.entry(XN_C2, "xnet:connector"), java.util.Map.entry(XN_CTRL, "xnet:controller"))) {
            Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(e.getValue()));
            h.setBlock(e.getKey(), b);
            BlockPos abs = h.absolutePos(e.getKey());
            BlockState st = w.getBlockState(abs);
            st.getBlock().setPlacedBy(w, abs, st, placer, new ItemStack(b)); // enregistre le segment de câble
            BlockEntity be = w.getBlockEntity(abs);
            if (be != null) {
                try {
                    be.getClass().getMethod("onBlockPlacedBy", net.minecraft.world.level.Level.class, BlockPos.class, BlockState.class,
                            net.minecraft.world.entity.LivingEntity.class, ItemStack.class).invoke(be, w, abs, st, placer, new ItemStack(b));
                } catch (NoSuchMethodException ignored) {
                } catch (ReflectiveOperationException ex) {
                    throw new IllegalStateException("XNet onBlockPlacedBy : " + ex, ex);
                }
            }
        }
        IEnergyStorage power = w.getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(XN_CTRL), Direction.UP);
        h.onEachTick(() -> { if (power != null) power.receiveEnergy(1000, false); });
        return h.getBlockEntity(XN_CTRL);
    }

    private static void xnetChannel(BlockEntity controller, int ch, String type) {
        try {
            var create = controller.getClass().getDeclaredMethod("createChannel", int.class, String.class);
            create.setAccessible(true);
            create.invoke(controller, ch, type);
            Object channel = ((List<?>) controller.getClass().getMethod("getChannels").invoke(controller)).get(ch);
            for (var m : channel.getClass().getMethods()) if (m.getName().equals("setEnabled")) m.invoke(channel, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("XNet canal : " + e, e);
        }
    }

    /** served = bloc desservi, face = côté vers son connecteur ; mode 0 = insertion, 1 = extraction. */
    private static void xnetConnector(GameTestHelper h, BlockEntity controller, int ch, BlockPos served, Direction face, int mode) {
        try {
            Class<?> sp = Class.forName("mcjty.rftoolsbase.api.xnet.keys.SidedPos");
            var mk = controller.getClass().getDeclaredMethod("createConnector", int.class, sp);
            mk.setAccessible(true);
            Object info = mk.invoke(controller, ch, sp.getConstructor(BlockPos.class, Direction.class).newInstance(h.absolutePos(served), face));
            h.assertTrue(info != null, "connecteur XNet non créé : " + served + " " + face);
            Object settings = info.getClass().getMethod("getConnectorSettings").invoke(info);
            java.util.Map<String, Object> data = new java.util.HashMap<>();
            data.put("mode", mode);
            data.put("enabled", true);
            data.put("speed", "20"); // fluide/items : lu par Integer.parseInt (valeur du GUI)
            for (int i = 0; i < 64; i++) data.put("flt" + i, ItemStack.EMPTY); // items : filtres vides (liste non-null)
            settings.getClass().getMethod("update", java.util.Map.class).invoke(settings, data);
            controller.setChanged();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("XNet connecteur : " + e, e);
        }
    }

    // ------------------------------------------------------------------ LaserIO

    private static final BlockPos LIO_A = new BlockPos(2, 1, 3), LIO_B = new BlockPos(4, 1, 3);

    /** Énergie : batterie → nœud A (carte extraction) ~ laser ~ nœud B (cartes insertion) → batterie + broyeur. */
    private static void laserEnergy(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 3), dst = new BlockPos(5, 1, 3), machine = new BlockPos(4, 1, 4);
        h.setBlock(src, block("battery"));
        h.setBlock(dst, block("battery"));
        h.setBlock(machine, block("crusher_mk1"));
        laserNodes(h);
        laserCard(h, LIO_A, Direction.WEST, "card_energy", 1, 0);
        laserCard(h, LIO_B, Direction.EAST, "card_energy", 0, 0);
        laserCard(h, LIO_B, Direction.SOUTH, "card_energy", 0, 0);
        IEnergyStorage in = energy(h, src);
        h.onEachTick(() -> in.receiveEnergy(10_000, false));
        h.succeedWhen(() -> {
            int b = energy(h, dst).getEnergyStored(), m = energy(h, machine).getEnergyStored();
            h.assertTrue(b > 0 && m > 0, "LaserIO : batterie aval=" + b + " broyeur=" + m + " source=" + in.getEnergyStored());
        });
    }

    /** Fluide (liquide ou gaz du mod) : réservoir → nœud A ~ nœud B → réservoir. */
    private static void laserFluid(GameTestHelper h, String fluidName) {
        Fluid f = BuiltInRegistries.FLUID.get(Registration.rl(fluidName));
        BlockPos src = new BlockPos(1, 1, 3), dst = new BlockPos(5, 1, 3);
        h.setBlock(src, block("fluid_tank"));
        h.setBlock(dst, block("fluid_tank"));
        laserNodes(h);
        laserCard(h, LIO_A, Direction.WEST, "card_fluid", 1, 0);
        laserCard(h, LIO_B, Direction.EAST, "card_fluid", 0, 0);
        FluidTankTile a = (FluidTankTile) h.getBlockEntity(src);
        h.assertTrue(a.getHandler().fill(new FluidStack(f, 8000), IFluidHandler.FluidAction.EXECUTE) > 0, "réservoir source non rempli");
        h.succeedWhen(() -> {
            FluidStack got = ((FluidTankTile) h.getBlockEntity(dst)).getFluid();
            h.assertTrue(got.getAmount() > 0 && got.getFluid().isSame(f), "LaserIO " + fluidName + " : rien reçu ; source=" + a.getFluid().getAmount());
        });
    }

    /** Items : coffre → broyeur (canal 0), broyeur → coffre (canal 1). */
    private static void laserItems(GameTestHelper h) {
        BlockPos chestIn = new BlockPos(1, 1, 3), crusher = new BlockPos(5, 1, 3), chestOut = new BlockPos(4, 1, 4);
        h.setBlock(chestIn, Blocks.CHEST);
        h.setBlock(crusher, block("crusher_mk1"));
        h.setBlock(chestOut, Blocks.CHEST);
        laserNodes(h);
        laserCard(h, LIO_A, Direction.WEST, "card_item", 1, 0);
        laserCard(h, LIO_B, Direction.EAST, "card_item", 0, 0);
        laserCard(h, LIO_B, Direction.EAST, "card_item", 1, 1);
        laserCard(h, LIO_B, Direction.SOUTH, "card_item", 0, 1);
        h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestIn), Direction.EAST)
                .insertItem(0, new ItemStack(ModItems.RAW_URANINITE, 4), false);
        MachineTile tile = (MachineTile) h.getBlockEntity(crusher);
        h.onEachTick(() -> tile.energyCap(null).receiveEnergy(10_000, false));
        h.succeedWhen(() -> {
            IItemHandler out = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestOut), Direction.NORTH);
            boolean ok = false;
            for (int i = 0; i < out.getSlots(); i++) ok |= out.getStackInSlot(i).is(ModItems.CRUSHED_URANINITE);
            h.assertTrue(ok, "LaserIO items : entrée broyeur=" + tile.getItemHandler().getStackInSlot(0) + " sortie="
                    + tile.getItemHandler().getStackInSlot(1));
        });
    }

    /** Deux nœuds reliés comme avec la clé laser (handleConnection). */
    private static void laserNodes(GameTestHelper h) {
        Block node = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("laserio:laser_node"));
        h.setBlock(LIO_A, node);
        h.setBlock(LIO_B, node);
        BlockEntity a = h.getBlockEntity(LIO_A), b = h.getBlockEntity(LIO_B);
        try {
            Class<?> base = Class.forName("com.direwolf20.laserio.common.blockentities.basebe.BaseLaserBE");
            base.getMethod("handleConnection", base).invoke(a, b);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("LaserIO liaison : " + e, e);
        }
    }

    /** Carte posée dans le premier emplacement libre de la face ; mode 0 = insertion, 1 = extraction. */
    private static void laserCard(GameTestHelper h, BlockPos node, Direction face, String card, int mode, int channel) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("laserio:" + card)));
        try {
            Class<?> bc = Class.forName("com.direwolf20.laserio.common.items.cards.BaseCard");
            bc.getMethod("setTransferMode", ItemStack.class, byte.class).invoke(null, stack, (byte) mode);
            bc.getMethod("setChannel", ItemStack.class, byte.class).invoke(null, stack, (byte) channel);
            BlockEntity be = h.getBlockEntity(node);
            Object cache = ((Object[]) be.getClass().getField("nodeSideCaches").get(be))[face.ordinal()];
            var handler = (net.neoforged.neoforge.items.ItemStackHandler) cache.getClass().getField("itemHandler").get(cache);
            for (int i = 0; i < 9; i++) {
                if (handler.getStackInSlot(i).isEmpty()) { handler.setStackInSlot(i, stack); return; }
            }
            throw new IllegalStateException("LaserIO : face pleine");
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("LaserIO carte : " + e, e);
        }
    }

    // ------------------------------------------------------------------ Refined Storage 2

    /**
     * Source (1,1,3) → importeur (2,1,3) → câble (3,1,3) → exporteur filtré (4,1,3) → cible (5,1,3) ;
     * contrôleur créatif (3,1,2), bloc de stockage (3,1,4).
     */
    private static void rsNetwork(GameTestHelper h, String storage, Object filterResource) {
        Direction[] dirs = {Direction.WEST, null, Direction.EAST};
        String[] ids = {"importer", "cable", "exporter"};
        for (int i = 0; i < 3; i++) {
            BlockState st = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("refinedstorage:" + ids[i])).defaultBlockState();
            if (dirs[i] != null) st = withProp(st, "direction", dirs[i]);
            h.setBlock(new BlockPos(2 + i, 1, 3), st);
        }
        h.setBlock(new BlockPos(3, 1, 2), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("refinedstorage:creative_controller")));
        h.setBlock(new BlockPos(3, 1, 4), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("refinedstorage:" + storage)));
        BlockEntity exporter = h.getBlockEntity(new BlockPos(4, 1, 3));
        try {
            Class<?> c = exporter.getClass();
            while (!c.getSimpleName().equals("AbstractExporterBlockEntity")) c = c.getSuperclass();
            var f = c.getDeclaredField("filter");
            f.setAccessible(true);
            Object filter = f.get(exporter);
            Object container = filter.getClass().getMethod("getFilterContainer").invoke(filter);
            Class<?> amount = Class.forName("com.refinedmods.refinedstorage.api.resource.ResourceAmount");
            Class<?> key = Class.forName("com.refinedmods.refinedstorage.api.resource.ResourceKey");
            Object ra = amount.getConstructor(key, long.class).newInstance(filterResource, 1L);
            container.getClass().getMethod("set", int.class, amount).invoke(container, 0, ra);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Refined Storage filtre exporteur : " + e, e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static BlockState withProp(BlockState st, String name, Direction d) {
        var prop = st.getBlock().getStateDefinition().getProperty(name);
        return prop == null ? st : st.setValue((net.minecraft.world.level.block.state.properties.Property) prop, (Comparable) d);
    }

    private static Object rsResource(String cls, Object what) {
        try {
            Class<?> c = Class.forName("com.refinedmods.refinedstorage.common.support.resource." + cls);
            return c.getConstructor(what instanceof Fluid ? Fluid.class : net.minecraft.world.item.Item.class).newInstance(what);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Refined Storage ressource : " + e, e);
        }
    }

    /** Items : coffre → RS → broyeur ; le broyeur doit produire de l'uraninite concassée. */
    private static void rsItems(GameTestHelper h) {
        BlockPos chestIn = new BlockPos(1, 1, 3), crusher = new BlockPos(5, 1, 3);
        h.setBlock(chestIn, Blocks.CHEST);
        h.setBlock(crusher, block("crusher_mk1"));
        rsNetwork(h, "1k_storage_block", rsResource("ItemResource", ModItems.RAW_URANINITE));
        h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestIn), Direction.EAST)
                .insertItem(0, new ItemStack(ModItems.RAW_URANINITE, 4), false);
        MachineTile tile = (MachineTile) h.getBlockEntity(crusher);
        h.onEachTick(() -> tile.energyCap(null).receiveEnergy(10_000, false));
        h.succeedWhen(() -> h.assertTrue(tile.getItemHandler().getStackInSlot(1).is(ModItems.CRUSHED_URANINITE),
                "Refined Storage items : entrée broyeur=" + tile.getItemHandler().getStackInSlot(0) + " coffre vide="
                        + h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestIn), Direction.EAST).getStackInSlot(0).isEmpty()));
    }

    /** Fluide (liquide ou gaz du mod) : réservoir → RS → réservoir. */
    private static void rsFluid(GameTestHelper h, String fluidName) {
        Fluid f = BuiltInRegistries.FLUID.get(Registration.rl(fluidName));
        BlockPos src = new BlockPos(1, 1, 3), dst = new BlockPos(5, 1, 3);
        h.setBlock(src, block("fluid_tank"));
        h.setBlock(dst, block("fluid_tank"));
        rsNetwork(h, "64b_fluid_storage_block", rsResource("FluidResource", f));
        FluidTankTile a = (FluidTankTile) h.getBlockEntity(src);
        h.assertTrue(a.getHandler().fill(new FluidStack(f, 8000), IFluidHandler.FluidAction.EXECUTE) > 0, "réservoir source non rempli");
        h.succeedWhen(() -> {
            FluidStack got = ((FluidTankTile) h.getBlockEntity(dst)).getFluid();
            h.assertTrue(got.getAmount() > 0 && got.getFluid().isSame(f), "Refined Storage " + fluidName + " : rien reçu ; source=" + a.getFluid().getAmount());
        });
    }

    // ------------------------------------------------------------------ Integrated Tunnels

    /**
     * Câbles ID (2..4,1,3) ; importeur sur (2,1,3) côté ouest, interface sur (3,1,3) côté sud vers le tampon (3,1,4),
     * exporteur sur (4,1,3) côté est. Importeur/exporteur pilotés par une carte variable booléenne « true » (aspect « tout »).
     */
    private static void itNetwork(GameTestHelper h, String kind) {
        ServerLevel w = h.getLevel();
        var placer = net.neoforged.neoforge.common.util.FakePlayerFactory.get(w,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "nr_it_test"));
        Block cable = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("integrateddynamics:cable"));
        for (int x = 2; x <= 4; x++) {
            BlockPos rel = new BlockPos(x, 1, 3);
            h.setBlock(rel, cable);
            BlockPos abs = h.absolutePos(rel);
            BlockState st = w.getBlockState(abs);
            st.getBlock().setPlacedBy(w, abs, st, placer, new ItemStack(cable));
        }
        // parts posées une fois le réseau de câbles formé, puis activation reconfirmée (le réseau ID s'initialise en différé)
        h.runAfterDelay(2, () -> itParts(h, kind, true));
        h.runAfterDelay(20, () -> itParts(h, kind, false));
    }

    private static void itParts(GameTestHelper h, String kind, boolean add) {
        try {
            Class<?> types = Class.forName("org.cyclops.integratedtunnels.part.PartTypes");
            Object importer = types.getField("IMPORTER_" + kind).get(null), iface = types.getField("INTERFACE_" + kind).get(null);
            Object exporter = types.getField("EXPORTER_" + kind).get(null);
            ServerLevel w = h.getLevel();
            itPart(w, h.absolutePos(new BlockPos(2, 1, 3)), Direction.WEST, importer, add, true);
            if (add) itPart(w, h.absolutePos(new BlockPos(3, 1, 3)), Direction.SOUTH, iface, true, false);
            itPart(w, h.absolutePos(new BlockPos(4, 1, 3)), Direction.EAST, exporter, add, true);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Integrated Tunnels : " + e, e);
        }
    }

    private static void itPart(ServerLevel w, BlockPos abs, Direction side, Object type, boolean add, boolean activate) throws ReflectiveOperationException {
        Class<?> helpers = Class.forName("org.cyclops.integrateddynamics.core.helper.PartHelpers");
        Class<?> iPartType = Class.forName("org.cyclops.integrateddynamics.api.part.IPartType");
        if (add) {
            ItemStack item = new ItemStack((net.minecraft.world.item.Item) iPartType.getMethod("getItem").invoke(type));
            boolean ok = (boolean) helpers.getMethod("addPart", net.minecraft.world.level.Level.class, BlockPos.class, Direction.class, iPartType, ItemStack.class)
                    .invoke(null, w, abs, side, type, item);
            if (!ok) throw new IllegalStateException("Integrated Tunnels : part non posée " + type + " " + side);
        }
        if (!activate) return;
        Class<?> partPos = Class.forName("org.cyclops.integrateddynamics.api.part.PartPos");
        Object pos = partPos.getMethod("of", net.minecraft.world.level.Level.class, BlockPos.class, Direction.class).invoke(null, w, abs, side);
        Object data = partPos.getMethod("getPartData", partPos).invoke(null, pos);
        Object state = data.getClass().getMethod("getRight").invoke(data);
        // aspect booléen « tout » : premier aspect d'écriture de type booléen
        Class<?> valueTypes = Class.forName("org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypes");
        Object bool = valueTypes.getField("BOOLEAN").get(null);
        List<?> aspects = (List<?>) type.getClass().getMethod("getWriteAspects").invoke(type);
        int slot = -1;
        var valueType = Class.forName("org.cyclops.integrateddynamics.api.part.aspect.IAspect").getMethod("getValueType");
        for (int i = 0; i < aspects.size() && slot < 0; i++) if (valueType.invoke(aspects.get(i)) == bool) slot = i;
        if (slot < 0) throw new IllegalStateException("Integrated Tunnels : pas d'aspect booléen sur " + type);
        // carte variable « true » (comme le programmeur logique)
        Class<?> vb = Class.forName("org.cyclops.integrateddynamics.core.evaluate.variable.ValueTypeBoolean$ValueBoolean");
        Object vTrue = vb.getMethod("of", boolean.class).invoke(null, true);
        Class<?> ivt = Class.forName("org.cyclops.integrateddynamics.api.evaluate.variable.IValueType");
        Class<?> iv = Class.forName("org.cyclops.integrateddynamics.api.evaluate.variable.IValue");
        Object facade = Class.forName("org.cyclops.integrateddynamics.core.item.ValueTypeVariableFacade")
                .getConstructor(boolean.class, ivt, iv).newInstance(true, bool, vTrue);
        Object id = Class.forName("org.cyclops.integrateddynamics.IntegratedDynamics").getField("_instance").get(null);
        Object regMgr = id.getClass().getMethod("getRegistryManager").invoke(id);
        Class<?> regCls = Class.forName("org.cyclops.integrateddynamics.api.item.IVariableFacadeHandlerRegistry");
        Object reg = regMgr.getClass().getMethod("getRegistry", Class.class).invoke(regMgr, regCls);
        ItemStack card = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("integrateddynamics:variable")));
        card = (ItemStack) regCls.getMethod("writeVariableFacadeItem", ItemStack.class,
                        Class.forName("org.cyclops.integrateddynamics.api.item.IVariableFacade"),
                        Class.forName("org.cyclops.integrateddynamics.api.item.IVariableFacadeHandler"))
                .invoke(reg, card, facade, valueTypes.getField("REGISTRY").get(null));
        Object inv = state.getClass().getMethod("getInventory").invoke(state);
        inv.getClass().getMethod("setItem", int.class, ItemStack.class).invoke(inv, slot, card);
        Class<?> partTarget = Class.forName("org.cyclops.integrateddynamics.api.part.PartTarget");
        Object target = partTarget.getMethod("fromCenter", partPos).invoke(null, pos);
        for (var m : type.getClass().getMethods())
            if (m.getName().equals("updateActivation") && m.getParameterCount() == 3) { m.invoke(type, target, state, null); break; }
    }

    /** Aspect actif + erreurs de l'exporteur (4,1,3) est. */
    private static String itDiag(GameTestHelper h) {
        try {
            Class<?> partPos = Class.forName("org.cyclops.integrateddynamics.api.part.PartPos");
            Object pos = partPos.getMethod("of", net.minecraft.world.level.Level.class, BlockPos.class, Direction.class)
                    .invoke(null, h.getLevel(), h.absolutePos(new BlockPos(4, 1, 3)), Direction.EAST);
            Object data = partPos.getMethod("getPartData", partPos).invoke(null, pos);
            Object type = data.getClass().getMethod("getLeft").invoke(data), state = data.getClass().getMethod("getRight").invoke(data);
            Class<?> sw = Class.forName("org.cyclops.integrateddynamics.api.part.write.IPartStateWriter");
            Class<?> aw = Class.forName("org.cyclops.integrateddynamics.api.part.aspect.IAspectWrite");
            Object active = sw.getMethod("getActiveAspect").invoke(state);
            List<?> aspects = (List<?>) type.getClass().getMethod("getWriteAspects").invoke(type);
            StringBuilder sb = new StringBuilder(" aspects=");
            var name = Class.forName("org.cyclops.integrateddynamics.api.part.aspect.IAspect").getMethod("getUniqueName");
            for (Object a : aspects) sb.append(name.invoke(a)).append(',');
            sb.append(" actif=").append(active == null ? null : name.invoke(active));
            if (active != null) sb.append(" erreurs=").append(sw.getMethod("getErrors", aw).invoke(state, active));
            return sb.toString();
        } catch (ReflectiveOperationException e) {
            return " diag=" + e;
        }
    }

    private static void itEnergy(GameTestHelper h) {
        BlockPos src = new BlockPos(1, 1, 3), buf = new BlockPos(3, 1, 4), dst = new BlockPos(5, 1, 3);
        for (BlockPos p : List.of(src, buf, dst)) h.setBlock(p, block("battery"));
        itNetwork(h, "ENERGY");
        IEnergyStorage in = energy(h, src);
        h.onEachTick(() -> in.receiveEnergy(10_000, false));
        h.succeedWhen(() -> h.assertTrue(energy(h, dst).getEnergyStored() > 0, "Integrated Tunnels énergie : aval="
                + energy(h, dst).getEnergyStored() + " tampon=" + energy(h, buf).getEnergyStored() + " source=" + in.getEnergyStored()));
    }

    private static void itFluid(GameTestHelper h, String fluidName) {
        Fluid f = BuiltInRegistries.FLUID.get(Registration.rl(fluidName));
        BlockPos src = new BlockPos(1, 1, 3), buf = new BlockPos(3, 1, 4), dst = new BlockPos(5, 1, 3);
        for (BlockPos p : List.of(src, buf, dst)) h.setBlock(p, block("fluid_tank"));
        itNetwork(h, "FLUID");
        FluidTankTile a = (FluidTankTile) h.getBlockEntity(src);
        h.assertTrue(a.getHandler().fill(new FluidStack(f, 8000), IFluidHandler.FluidAction.EXECUTE) > 0, "réservoir source non rempli");
        h.succeedWhen(() -> {
            FluidStack got = ((FluidTankTile) h.getBlockEntity(dst)).getFluid();
            h.assertTrue(got.getAmount() > 0 && got.getFluid().isSame(f), "Integrated Tunnels " + fluidName + " : source=" + a.getFluid().getAmount()
                    + " tampon=" + ((FluidTankTile) h.getBlockEntity(buf)).getFluid().getAmount() + itDiag(h));
        });
    }

    private static void itItems(GameTestHelper h) {
        BlockPos chestIn = new BlockPos(1, 1, 3), buf = new BlockPos(3, 1, 4), crusher = new BlockPos(5, 1, 3);
        h.setBlock(chestIn, Blocks.CHEST);
        h.setBlock(buf, Blocks.CHEST);
        h.setBlock(crusher, block("crusher_mk1"));
        itNetwork(h, "ITEM");
        h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chestIn), Direction.EAST)
                .insertItem(0, new ItemStack(ModItems.RAW_URANINITE, 4), false);
        MachineTile tile = (MachineTile) h.getBlockEntity(crusher);
        h.onEachTick(() -> tile.energyCap(null).receiveEnergy(10_000, false));
        h.succeedWhen(() -> h.assertTrue(tile.getItemHandler().getStackInSlot(1).is(ModItems.CRUSHED_URANINITE),
                "Integrated Tunnels items : entrée broyeur=" + tile.getItemHandler().getStackInSlot(0) + " tampon="
                        + h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(buf), Direction.NORTH).getStackInSlot(0) + itDiag(h)));
    }

    private static String xnetDiag(BlockEntity controller) {
        StringBuilder sb = new StringBuilder();
        for (String m : List.of("getNetworkId", "getChannels")) {
            try { sb.append(' ').append(m).append('=').append(controller.getClass().getMethod(m).invoke(controller)); }
            catch (ReflectiveOperationException e) { sb.append(' ').append(m).append("=?"); }
        }
        try { sb.append(" connecteurs=").append(controller.getClass().getMethod("getConnectors", int.class).invoke(controller, 0)); }
        catch (ReflectiveOperationException e) { sb.append(" connecteurs=?"); }
        sb.append(" état=").append(controller.getBlockState());
        return sb.toString();
    }

    /** All The Ores présent : nos minerais en double ne sont plus générés, les autres si. */
    private static void allTheOres(GameTestHelper h) {
        for (String k : List.of("uranium_ore", "fluorite_ore", "sulfur_ore", "nickel_ore", "tin_ore", "silver_ore", "lead_ore"))
            h.assertTrue(com.newreactors.core.NRConfig.ore(k).veinsPerChunk() == 0, k + " encore généré malgré All The Ores");
        for (String k : List.of("zircon_ore", "boron_ore", "chromium_ore", "titanium_ore", "baryte_ore", "copper_ore", "nebrium_ore_end"))
            h.assertTrue(com.newreactors.core.NRConfig.ore(k).veinsPerChunk() > 0, k + " coupé à tort");
        if (ModList.get().isLoaded("almostunified")) {
            // unification ATM10 (priorité alltheores) : nos fontes produisent les lingots All The Ores
            var rm = h.getLevel().getRecipeManager();
            for (String id : List.of("lead_ingot_from_smelting_raw_lead", "lead_ingot_from_smelting_lead_ore"))
                rm.byKey(Registration.rl(id)).ifPresentOrElse(r -> {
                    var out = BuiltInRegistries.ITEM.getKey(r.value().getResultItem(h.getLevel().registryAccess()).getItem());
                    h.assertTrue(out.getNamespace().equals("alltheores"), id + " produit " + out + " au lieu d'alltheores");
                }, () -> h.fail(id + " absente"));
        }
        h.succeed();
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
