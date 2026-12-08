package com.newreactors.core;

import net.minecraft.core.component.DataComponentType;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/** Composants d'objet du mod (hors matière : voir MaterialNBT). */
public final class NRComponents {
    /** Contenu d'un réservoir ramassé (newreactors:fluid). */
    public static DataComponentType<SimpleFluidContent> FLUID;

    private NRComponents() {}

    static DataComponentType<SimpleFluidContent> createFluid() {
        return DataComponentType.<SimpleFluidContent>builder()
                .persistent(SimpleFluidContent.CODEC).networkSynchronized(SimpleFluidContent.STREAM_CODEC).build();
    }
}
