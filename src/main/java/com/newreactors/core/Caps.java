package com.newreactors.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;

/** Recherche des capabilities d'un bloc voisin (remplace hasCapability / getCapability de la 1.10.2). */
public final class Caps {
    private Caps() {}

    @Nullable
    public static IFluidHandler fluid(Level l, BlockPos p, @Nullable Direction side) {
        return l.isLoaded(p) ? l.getCapability(Capabilities.FluidHandler.BLOCK, p, side) : null;
    }

    @Nullable
    public static IEnergyStorage energy(Level l, BlockPos p, @Nullable Direction side) {
        return l.isLoaded(p) ? l.getCapability(Capabilities.EnergyStorage.BLOCK, p, side) : null;
    }

    @Nullable
    public static IItemHandler items(Level l, BlockPos p, @Nullable Direction side) {
        return l.isLoaded(p) ? l.getCapability(Capabilities.ItemHandler.BLOCK, p, side) : null;
    }
}
