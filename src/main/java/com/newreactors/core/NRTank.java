package com.newreactors.core;

import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Réservoir NeoForge avec les surcharges booléennes de l'ancienne API (true = exécuter). */
public class NRTank extends FluidTank {

    private Runnable onChange;

    public NRTank(int capacity) { super(capacity); }

    public NRTank onChange(Runnable r) { this.onChange = r; return this; }

    public int fill(FluidStack fs, boolean doFill) {
        return fs == null || fs.isEmpty() ? 0 : fill(fs, doFill ? FluidAction.EXECUTE : FluidAction.SIMULATE);
    }

    public FluidStack drain(int amount, boolean doDrain) {
        return amount <= 0 ? FluidStack.EMPTY : drain(amount, doDrain ? FluidAction.EXECUTE : FluidAction.SIMULATE);
    }

    public FluidStack drain(FluidStack fs, boolean doDrain) {
        return fs == null || fs.isEmpty() ? FluidStack.EMPTY : drain(fs, doDrain ? FluidAction.EXECUTE : FluidAction.SIMULATE);
    }

    public int fillInternal(FluidStack fs, boolean doFill) { return fill(fs, doFill); }

    public FluidStack drainInternal(int amount, boolean doDrain) { return drain(amount, doDrain); }

    @Override
    protected void onContentsChanged() {
        if (onChange != null) onChange.run();
    }
}
