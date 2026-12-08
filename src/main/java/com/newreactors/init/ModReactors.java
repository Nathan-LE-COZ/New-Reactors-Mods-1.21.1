package com.newreactors.init;

import com.newreactors.block.*;
import com.newreactors.core.NRBlock;
import com.newreactors.core.Registration;
import com.newreactors.gui.GuiHandler;
import com.newreactors.sim.power.PowerChain;
import com.newreactors.sim.reactor.ReactorTier;
import com.newreactors.sim.reactor.TurbineTier;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Blocs du réacteur : coque, ports, contrôleurs, équipement, turbines, condenseur, alternateurs. */
public final class ModReactors {

    public static Block CASING;
    /** Verre de réacteur (hublot dans la coque). */
    public static Block GLASS;
    public static ReactorControllerBlock CONTROLLER_MK1, CONTROLLER_MK2, CONTROLLER_MK3;
    public static TurbineBlock TURBINE_MK1, TURBINE_MK2, TURBINE_MK3;
    public static Block CORE_CATCHER;
    /** Ports de coque : entrée d'eau (+ bore MK3), sortie de vapeur, accès aux assemblages… */
    public static ReactorPortBlock WATER_PORT, STEAM_PORT, ACCESS_PORT, POWER_PORT, FUEL_IN_PORT, FUEL_OUT_PORT, NEBRIUM_PORT, NEBRIUM_OUT_PORT;
    /** Séparateur de vapeur : au-dessus de la cuve, obligatoire pour un réacteur MK2. */
    public static Block STEAM_SEPARATOR;
    /** Pressuriseur : au-dessus de la cuve, obligatoire pour un réacteur MK3. */
    public static Block PRESSURIZER;
    /** Condenseur (sortie turbine) et tour aéroréfrigérante (son refroidissement). */
    public static Block CONDENSER, COOLING_TOWER;
    public static PowerBlock ALTERNATOR_COPPER, ALTERNATOR_ELECTRUM, ALTERNATOR_SUPERCONDUCTOR, SUBSTATION;

    private ModReactors() {}

    public static void register(RegisterEvent.RegisterHelper<Block> h) {
        CASING = Registration.block(h, "reactor_casing", new ReactorCasingBlock(NRBlock.metal(5.0f, 15.0f)));
        GLASS = Registration.block(h, "reactor_glass", new ReactorGlassBlock());

        WATER_PORT = Registration.block(h, "reactor_water_port", new ReactorPortBlock(ReactorPortBlock.Kind.WATER));
        STEAM_PORT = Registration.block(h, "reactor_steam_port", new ReactorPortBlock(ReactorPortBlock.Kind.STEAM));
        ACCESS_PORT = Registration.block(h, "reactor_access_port", new ReactorPortBlock(ReactorPortBlock.Kind.ACCESS));
        POWER_PORT = Registration.block(h, "reactor_power_port", new ReactorPortBlock(ReactorPortBlock.Kind.POWER));
        FUEL_IN_PORT = Registration.block(h, "reactor_fuel_input_port", new ReactorPortBlock(ReactorPortBlock.Kind.FUEL_IN));
        FUEL_OUT_PORT = Registration.block(h, "reactor_fuel_output_port", new ReactorPortBlock(ReactorPortBlock.Kind.FUEL_OUT));
        NEBRIUM_PORT = Registration.block(h, "reactor_nebrium_port", new ReactorPortBlock(ReactorPortBlock.Kind.NEBRIUM));
        NEBRIUM_OUT_PORT = Registration.block(h, "reactor_nebrium_output_port", new ReactorPortBlock(ReactorPortBlock.Kind.NEBRIUM_OUT));

        CONTROLLER_MK1 = Registration.block(h, "reactor_controller_mk1", new ReactorControllerBlock(ReactorTier.MK1));
        CONTROLLER_MK2 = Registration.block(h, "reactor_controller_mk2", new ReactorControllerBlock(ReactorTier.MK2));
        CONTROLLER_MK3 = Registration.block(h, "reactor_controller_mk3", new ReactorControllerBlock(ReactorTier.MK3));

        CORE_CATCHER = Registration.block(h, "core_catcher",
                new ReactorAuxBlock(8.0f, GuiHandler.CORE_CATCHER, () -> ModBlockEntities.CORE_CATCHER, true));
        STEAM_SEPARATOR = Registration.block(h, "steam_separator",
                new ReactorAuxBlock(5.0f, GuiHandler.SEPARATOR, () -> null, false));
        PRESSURIZER = Registration.block(h, "pressurizer",
                new ReactorAuxBlock(5.0f, GuiHandler.PRESSURIZER, () -> ModBlockEntities.PRESSURIZER, false));

        CONDENSER = Registration.block(h, "condenser", new CondenserBlock());
        COOLING_TOWER = Registration.block(h, "cooling_tower", new NRBlock(NRBlock.props(4.0f)));

        TURBINE_MK1 = Registration.block(h, "turbine_mk1", new TurbineBlock(TurbineTier.MK1));
        TURBINE_MK2 = Registration.block(h, "turbine_mk2", new TurbineBlock(TurbineTier.MK2));
        TURBINE_MK3 = Registration.block(h, "turbine_mk3", new TurbineBlock(TurbineTier.MK3));

        ALTERNATOR_COPPER = Registration.block(h, "alternator_copper", new PowerBlock(PowerBlock.Role.ALTERNATOR, PowerChain.Coil.COPPER));
        ALTERNATOR_ELECTRUM = Registration.block(h, "alternator_electrum", new PowerBlock(PowerBlock.Role.ALTERNATOR, PowerChain.Coil.ELECTRUM));
        ALTERNATOR_SUPERCONDUCTOR = Registration.block(h, "alternator_superconductor", new PowerBlock(PowerBlock.Role.ALTERNATOR, PowerChain.Coil.SUPERCONDUCTOR));
        SUBSTATION = Registration.block(h, "substation", new PowerBlock(PowerBlock.Role.SUBSTATION, PowerChain.Coil.COPPER));
    }
}
