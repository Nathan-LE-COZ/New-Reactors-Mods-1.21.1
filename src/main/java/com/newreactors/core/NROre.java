package com.newreactors.core;

import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Minerai à produit brut : drops dans la loot table (fortune, toucher de soie), 1 à 3 XP. */
public class NROre extends DropExperienceBlock {
    public NROre(BlockBehaviour.Properties props) {
        super(UniformInt.of(1, 3), props);
    }
}
