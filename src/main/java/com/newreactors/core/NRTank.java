package com.newreactors.core;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Réservoir NeoForge avec les raccourcis de l'ancienne API (fillInternal / drainInternal en booléen). */
public class NRTank extends FluidTank {

    private Runnable onChange;

    public NRTank(int capacity) { super(capacity); }

    public NRTank onChange(Runnable r) { this.onChange = r; return this; }

    public int fillInternal(FluidStack fs, boolean doFill) {
        return fs == null || fs.isEmpty() ? 0 : fill(fs, doFill ? FluidAction.EXECUTE : FluidAction.SIMULATE);
    }

    public FluidStack drainInternal(int amount, boolean doDrain) {
        return amount <= 0 ? FluidStack.EMPTY : drain(amount, doDrain ? FluidAction.EXECUTE : FluidAction.SIMULATE);
    }

    @Override
    protected void onContentsChanged() {
        if (onChange != null) onChange.run();
    }
}
