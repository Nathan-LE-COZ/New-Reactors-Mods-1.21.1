package com.newreactors.init;

import com.newreactors.block.*;
import com.newreactors.core.CapHolder;
import com.newreactors.core.Registration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;

/** Types de BlockEntity et leurs capabilities (lues sur {@link CapHolder}). */
public final class ModBlockEntities {

    public static BlockEntityType<ReactorTile> REACTOR;
    public static BlockEntityType<ReactorPortTile> REACTOR_PORT;
    public static BlockEntityType<CoreCatcherTile> CORE_CATCHER;
    public static BlockEntityType<PressurizerTile> PRESSURIZER;
    public static BlockEntityType<CondenserTile> CONDENSER;
    public static BlockEntityType<TurbineTile> TURBINE;
    public static BlockEntityType<PowerTile> POWER;
    public static BlockEntityType<MachineTile> MACHINE;
    public static BlockEntityType<ConduitTile> CONDUIT;
    public static BlockEntityType<BatteryTile> BATTERY;
    public static BlockEntityType<ItemExtractorTile> ITEM_EXTRACTOR;
    public static BlockEntityType<FluidTankTile> FLUID_TANK;

    private static final List<BlockEntityType<? extends BlockEntity>> ALL = new ArrayList<>();

    private ModBlockEntities() {}

    public static void register(RegisterEvent.RegisterHelper<BlockEntityType<?>> h) {
        REACTOR = reg(h, "reactor", ReactorTile::new,
                ModReactors.CONTROLLER_MK1, ModReactors.CONTROLLER_MK2, ModReactors.CONTROLLER_MK3);
        REACTOR_PORT = reg(h, "reactor_port", ReactorPortTile::new,
                ModReactors.WATER_PORT, ModReactors.STEAM_PORT, ModReactors.ACCESS_PORT, ModReactors.POWER_PORT,
                ModReactors.FUEL_IN_PORT, ModReactors.FUEL_OUT_PORT, ModReactors.NEBRIUM_PORT, ModReactors.NEBRIUM_OUT_PORT);
        CORE_CATCHER = reg(h, "core_catcher", CoreCatcherTile::new, ModReactors.CORE_CATCHER);
        PRESSURIZER = reg(h, "pressurizer", PressurizerTile::new, ModReactors.PRESSURIZER);
        CONDENSER = reg(h, "condenser", CondenserTile::new, ModReactors.CONDENSER);
        TURBINE = reg(h, "turbine", TurbineTile::new, ModReactors.TURBINE_MK1, ModReactors.TURBINE_MK2, ModReactors.TURBINE_MK3);
        POWER = reg(h, "power", PowerTile::new, ModReactors.ALTERNATOR_COPPER, ModReactors.ALTERNATOR_ELECTRUM,
                ModReactors.ALTERNATOR_SUPERCONDUCTOR, ModReactors.SUBSTATION);
        MACHINE = reg(h, "machine", MachineTile::new, ModMachines.ALL.toArray(new Block[0]));
        CONDUIT = reg(h, "conduit", ConduitTile::new, ModTransport.FLUID_PIPE, ModTransport.DRIVE_SHAFT,
                ModTransport.HV_CABLE, ModTransport.LV_CABLE, ModTransport.ITEM_CABLE, ModTransport.NEBRIUM_PIPE);
        BATTERY = reg(h, "battery", BatteryTile::new, ModTransport.BATTERY, ModTransport.CREATIVE_BATTERY);
        ITEM_EXTRACTOR = reg(h, "item_extractor", ItemExtractorTile::new, ModTransport.ITEM_EXTRACTOR);
        FLUID_TANK = reg(h, "fluid_tank", FluidTankTile::new, ModTransport.FLUID_TANK, ModTransport.NEBRIUM_TANK);
    }

    @SuppressWarnings("ConstantConditions")
    private static <T extends BlockEntity> BlockEntityType<T> reg(RegisterEvent.RegisterHelper<BlockEntityType<?>> h, String name,
                                                                 BlockEntityType.BlockEntitySupplier<T> f, Block... blocks) {
        BlockEntityType<T> t = BlockEntityType.Builder.<T>of(f, blocks).build(null);
        h.register(Registration.rl(name), t);
        ALL.add(t);
        return t;
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent e) {
        for (BlockEntityType<? extends BlockEntity> t : ALL) {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, t, (be, side) -> ((CapHolder) be).itemCap(side));
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, t, (be, side) -> ((CapHolder) be).fluidCap(side));
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, t, (be, side) -> ((CapHolder) be).energyCap(side));
        }
    }
}
