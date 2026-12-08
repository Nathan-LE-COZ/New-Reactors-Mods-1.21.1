// GÉNÉRÉ par tools/gen_content.py — ne pas éditer à la main.

package com.newreactors.init;

import com.newreactors.core.NRBlock;
import com.newreactors.core.NROre;
import com.newreactors.core.Registration;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.RegisterEvent;

public final class ModBlocks {
    public static Block URANIUM_ORE;
    public static Block ZIRCON_ORE;
    public static Block FLUORITE_ORE;
    public static Block SULFUR_ORE;
    public static Block NICKEL_ORE;
    public static Block TIN_ORE;
    public static Block CHROMIUM_ORE;
    public static Block SILVER_ORE;
    public static Block TITANIUM_ORE;
    public static Block BARYTE_ORE;
    public static Block COPPER_ORE;
    public static Block BORON_ORE;
    public static Block LEAD_ORE;
    public static Block NEBRIUM_ORE;
    public static Block LEAD_BLOCK;
    public static Block SHIELDING_BLOCK;
    public static Block BARYTE_CONCRETE;
    public static Block GRAPHITE_BLOCK;

    private ModBlocks() {}

    public static void register(RegisterEvent.RegisterHelper<Block> h) {
        URANIUM_ORE = Registration.block(h, "uranium_ore", new NROre(NRBlock.props(3.0f)));
        ZIRCON_ORE = Registration.block(h, "zircon_ore", new NROre(NRBlock.props(3.0f)));
        FLUORITE_ORE = Registration.block(h, "fluorite_ore", new NROre(NRBlock.props(3.0f)));
        SULFUR_ORE = Registration.block(h, "sulfur_ore", new NROre(NRBlock.props(3.0f)));
        NICKEL_ORE = Registration.block(h, "nickel_ore", new NRBlock(NRBlock.props(3.0f)));
        TIN_ORE = Registration.block(h, "tin_ore", new NRBlock(NRBlock.props(3.0f)));
        CHROMIUM_ORE = Registration.block(h, "chromium_ore", new NRBlock(NRBlock.props(3.0f)));
        SILVER_ORE = Registration.block(h, "silver_ore", new NRBlock(NRBlock.props(3.0f)));
        TITANIUM_ORE = Registration.block(h, "titanium_ore", new NRBlock(NRBlock.props(3.0f)));
        BARYTE_ORE = Registration.block(h, "baryte_ore", new NROre(NRBlock.props(3.0f)));
        COPPER_ORE = Registration.block(h, "copper_ore", new NRBlock(NRBlock.props(3.0f)));
        BORON_ORE = Registration.block(h, "boron_ore", new NROre(NRBlock.props(3.0f)));
        LEAD_ORE = Registration.block(h, "lead_ore", new NROre(NRBlock.props(3.0f)));
        NEBRIUM_ORE = Registration.block(h, "nebrium_ore", new NROre(NRBlock.props(5.0f).mapColor(net.minecraft.world.level.material.MapColor.SAND)));
        LEAD_BLOCK = Registration.block(h, "lead_block", new NRBlock(NRBlock.props(5.0f)));
        SHIELDING_BLOCK = Registration.block(h, "shielding_block", new NRBlock(NRBlock.props(6.0f)));
        BARYTE_CONCRETE = Registration.block(h, "baryte_concrete", new NRBlock(NRBlock.props(4.0f)));
        GRAPHITE_BLOCK = Registration.block(h, "graphite_block", new NRBlock(NRBlock.props(1.5f)));
    }

    public static int count() { return 18; }
}
