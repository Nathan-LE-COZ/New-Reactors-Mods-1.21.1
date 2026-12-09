package com.newreactors.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/**
 * Gaz : écoulement inversé, comme {@code BlockFluidClassic} à densité négative en 1.10.2.
 * Le gaz monte en colonne jusqu'au premier obstacle puis s'étale sous le plafond en perdant un niveau par bloc ;
 * seule la cellule bloquée par un plafond s'étale (pas de nappe au sol ni le long de la colonne).
 * Pas de création de source, pas de recherche de pente.
 */
public final class GasFluid {

    private GasFluid() {}

    @FunctionalInterface
    interface CanSpread {
        boolean test(BlockGetter level, BlockPos from, BlockState fromState, Direction dir, BlockPos to,
                     BlockState toState, FluidState toFluid, Fluid fluid);
    }

    @FunctionalInterface
    interface SpreadTo {
        void apply(LevelAccessor level, BlockPos pos, BlockState state, Direction dir, FluidState fluid);
    }

    static FluidState newLiquid(BaseFlowingFluid f, Level level, BlockPos pos, int dropOff) {
        FluidState below = level.getFluidState(pos.below());
        if (!below.isEmpty() && below.getType().isSame(f)) return f.getFlowing(8, true);
        int max = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            FluidState n = level.getFluidState(pos.relative(d));
            if (n.getType().isSame(f)) max = Math.max(max, n.getAmount());
        }
        int k = max - dropOff;
        return k <= 0 ? Fluids.EMPTY.defaultFluidState() : f.getFlowing(k, false);
    }

    static void spread(BaseFlowingFluid f, Level level, BlockPos pos, FluidState state, int dropOff,
                       CanSpread can, SpreadTo to) {
        if (state.isEmpty()) return;
        BlockState here = level.getBlockState(pos);
        BlockPos up = pos.above();
        BlockState upState = level.getBlockState(up);
        FluidState rising = f.getFlowing(8, true);
        if (can.test(level, pos, here, Direction.UP, up, upState, level.getFluidState(up), rising.getType())) {
            to.apply(level, up, upState, Direction.UP, rising);
            return;
        }
        // colonne déjà montée : rien ne s'étale sous elle (ni au sol, ni à mi-hauteur)
        if (level.getFluidState(up).getType().isSame(f)) return;
        int amount = state.getValue(BaseFlowingFluid.FALLING) ? 7 : state.getAmount() - dropOff;
        if (amount <= 0) return;
        FluidState side = f.getFlowing(amount, false);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = pos.relative(d);
            BlockState s = level.getBlockState(p);
            if (can.test(level, pos, here, d, p, s, level.getFluidState(p), side.getType())) to.apply(level, p, s, d, side);
        }
    }

    public static class Source extends BaseFlowingFluid.Source {
        public Source(Properties p) { super(p); }

        @Override
        protected void spread(Level level, BlockPos pos, FluidState state) {
            GasFluid.spread(this, level, pos, state, getDropOff(level), this::canSpreadTo, this::spreadTo);
        }

        @Override
        protected FluidState getNewLiquid(Level level, BlockPos pos, BlockState state) {
            return GasFluid.newLiquid(this, level, pos, getDropOff(level));
        }

        @Override
        protected boolean canConvertToSource(Level level) { return false; }
    }

    public static class Flowing extends BaseFlowingFluid.Flowing {
        public Flowing(Properties p) { super(p); }

        @Override
        protected void spread(Level level, BlockPos pos, FluidState state) {
            GasFluid.spread(this, level, pos, state, getDropOff(level), this::canSpreadTo, this::spreadTo);
        }

        @Override
        protected FluidState getNewLiquid(Level level, BlockPos pos, BlockState state) {
            return GasFluid.newLiquid(this, level, pos, getDropOff(level));
        }

        @Override
        protected boolean canConvertToSource(Level level) { return false; }
    }
}
