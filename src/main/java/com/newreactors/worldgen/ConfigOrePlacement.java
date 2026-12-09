package com.newreactors.worldgen;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.newreactors.core.NRConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;

import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Remplace count + in_square + height_range : nombre de filons et bornes Y lus dans la config,
 * comme l'IWorldGenerator 1.10.2 (Y uniforme entre min et max inclus).
 */
public class ConfigOrePlacement extends PlacementModifier {

    public static final MapCodec<ConfigOrePlacement> CODEC = Codec.STRING
            .validate(k -> NRConfig.hasOre(k) ? DataResult.success(k) : DataResult.error(() -> "Minerai inconnu : " + k))
            .fieldOf("ore").xmap(ConfigOrePlacement::new, p -> p.ore);
    public static final PlacementModifierType<ConfigOrePlacement> TYPE = () -> CODEC;

    private final String ore;

    public ConfigOrePlacement(String ore) {
        this.ore = ore;
    }

    @Override
    public Stream<BlockPos> getPositions(PlacementContext ctx, RandomSource r, BlockPos pos) {
        NRConfig.Ore o = NRConfig.ore(ore);
        int lo = o.min(), span = o.max() - lo + 1;
        return IntStream.range(0, o.veinsPerChunk()).mapToObj(i ->
                new BlockPos(pos.getX() + r.nextInt(16), lo + r.nextInt(span), pos.getZ() + r.nextInt(16)));
    }

    @Override
    public PlacementModifierType<?> type() {
        return TYPE;
    }
}
