package com.newreactors.core;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/** Bloc de base. Outil requis et niveau de récolte : tags mineable/pickaxe et needs_*_tool (datapack). */
public class NRBlock extends Block {

    public NRBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    /** Pierre/métal : dureté h, résistance 3h, pioche obligatoire pour lâcher le bloc. */
    public static BlockBehaviour.Properties props(float hardness) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(hardness, hardness * 3.0f)
                .requiresCorrectToolForDrops();
    }

    /** Machines et blocs métalliques. */
    public static BlockBehaviour.Properties metal(float hardness, float resistance) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(hardness, resistance)
                .sound(SoundType.METAL).requiresCorrectToolForDrops();
    }
}
