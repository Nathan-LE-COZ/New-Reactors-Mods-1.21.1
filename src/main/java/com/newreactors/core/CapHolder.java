package com.newreactors.core;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;

/** BlockEntity exposant des capabilities (enregistrées pour chaque type dans {@link Registration}). null = absente. */
public interface CapHolder {
    @Nullable default IItemHandler itemCap(@Nullable Direction side) { return null; }
    @Nullable default IFluidHandler fluidCap(@Nullable Direction side) { return null; }
    @Nullable default IEnergyStorage energyCap(@Nullable Direction side) { return null; }
}
