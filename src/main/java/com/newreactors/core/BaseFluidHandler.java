package com.newreactors.core;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Vue fluide sur une liste de réservoirs : remplissage et vidange à définir par la sous-classe. */
public abstract class BaseFluidHandler implements IFluidHandler {

    /** Réservoirs exposés (propriétés lues par les tuyaux, jauges d'autres mods). */
    protected abstract FluidTank[] tanks();

    @Override public int getTanks() { return tanks().length; }

    @Override public FluidStack getFluidInTank(int tank) {
        FluidTank[] t = tanks();
        return tank >= 0 && tank < t.length ? t[tank].getFluid() : FluidStack.EMPTY;
    }

    @Override public int getTankCapacity(int tank) {
        FluidTank[] t = tanks();
        return tank >= 0 && tank < t.length ? t[tank].getCapacity() : 0;
    }

    @Override public boolean isFluidValid(int tank, FluidStack stack) { return true; }

    @Override public int fill(FluidStack resource, FluidAction action) { return 0; }

    @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }

    @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
}
