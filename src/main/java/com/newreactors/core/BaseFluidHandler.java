package com.newreactors.core;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Vue fluide sur une liste de réservoirs, écrite avec les surcharges booléennes de la 1.10.2
 * (null accepté en retour = rien). Par défaut : ni remplissage ni vidange.
 */
public abstract class BaseFluidHandler implements IFluidHandler {

    /** Réservoirs exposés (propriétés lues par les tuyaux, jauges d'autres mods). */
    protected FluidTank[] tanks() { return new FluidTank[0]; }

    public int fill(FluidStack resource, boolean doFill) { return 0; }

    public FluidStack drain(FluidStack resource, boolean doDrain) { return FluidStack.EMPTY; }

    public FluidStack drain(int maxDrain, boolean doDrain) { return FluidStack.EMPTY; }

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

    @Override public final int fill(FluidStack resource, FluidAction action) {
        return resource == null || resource.isEmpty() ? 0 : fill(resource, action.execute());
    }

    @Override public final FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource == null || resource.isEmpty()) return FluidStack.EMPTY;
        FluidStack d = drain(resource, action.execute());
        return d == null ? FluidStack.EMPTY : d;
    }

    @Override public final FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        FluidStack d = drain(maxDrain, action.execute());
        return d == null ? FluidStack.EMPTY : d;
    }
}
