package com.newreactors.init;

import com.newreactors.block.BatteryBlock;
import com.newreactors.block.ConduitBlock;
import com.newreactors.block.FluidTankBlock;
import com.newreactors.block.ItemExtractorBlock;
import com.newreactors.core.Registration;
import com.newreactors.sim.fluid.FluidTransport;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Raccordements : tuyaux (acier, Nébrium), réservoirs, arbre, ligne HT, câble BT, câble d'objets, extracteur ; batteries. */
public final class ModTransport {

    public static ConduitBlock FLUID_PIPE, DRIVE_SHAFT, HV_CABLE, LV_CABLE, ITEM_CABLE, NEBRIUM_PIPE;
    public static FluidTankBlock FLUID_TANK, NEBRIUM_TANK;
    public static ItemExtractorBlock ITEM_EXTRACTOR;
    public static BatteryBlock BATTERY, CREATIVE_BATTERY;

    private ModTransport() {}

    public static void register(RegisterEvent.RegisterHelper<Block> h) {
        FLUID_PIPE = Registration.block(h, "fluid_pipe", new ConduitBlock(ConduitBlock.Kind.PIPE, 2.0f));
        DRIVE_SHAFT = Registration.block(h, "drive_shaft", new ConduitBlock(ConduitBlock.Kind.SHAFT, 2.0f));
        HV_CABLE = Registration.block(h, "hv_cable", new ConduitBlock(ConduitBlock.Kind.HV, 2.0f));
        LV_CABLE = Registration.block(h, "lv_cable", new ConduitBlock(ConduitBlock.Kind.LV, 1.0f));
        ITEM_CABLE = Registration.block(h, "item_cable", new ConduitBlock(ConduitBlock.Kind.ITEM, 1.5f));
        ITEM_EXTRACTOR = Registration.block(h, "item_extractor", new ItemExtractorBlock());
        NEBRIUM_PIPE = Registration.block(h, "nebrium_pipe", new ConduitBlock(ConduitBlock.Kind.NEBRIUM_PIPE, 4.0f));
        FLUID_TANK = Registration.block(h, "fluid_tank", new FluidTankBlock(FluidTransport.Carrier.STEEL), FluidTankBlock.TankItem::new);
        NEBRIUM_TANK = Registration.block(h, "nebrium_tank", new FluidTankBlock(FluidTransport.Carrier.NEBRIUM), FluidTankBlock.TankItem::new);
        BATTERY = Registration.block(h, "battery", new BatteryBlock(false));
        CREATIVE_BATTERY = Registration.block(h, "creative_battery", new BatteryBlock(true));
    }
}
