package com.newreactors.worldgen;

import com.newreactors.core.NRConfig;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

/** Filon de minerai vanilla dont la taille vient de la config (clé déduite du premier bloc cible). */
public class ConfigOreFeature extends Feature<OreConfiguration> {

    public ConfigOreFeature() {
        super(OreConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<OreConfiguration> ctx) {
        OreConfiguration c = ctx.config();
        int size = NRConfig.ore(NRConfig.oreKey(c.targetStates.get(0).state.getBlock())).veinSize();
        OreConfiguration sized = new OreConfiguration(c.targetStates, size, c.discardChanceOnAirExposure);
        return Feature.ORE.place(new FeaturePlaceContext<>(ctx.topFeature(), ctx.level(), ctx.chunkGenerator(),
                ctx.random(), ctx.origin(), sized));
    }
}
