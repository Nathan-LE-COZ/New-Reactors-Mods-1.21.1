package com.newreactors.core;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import javax.annotation.Nullable;

/** Noms courts des fluides (« clean_steam », « water ») comme l'ancien FluidRegistry. */
public final class NRFluids {
    private NRFluids() {}

    /** Fluide source (une variante « flowing » est ramenée à sa source). */
    public static Fluid source(Fluid f) {
        return f instanceof FlowingFluid ff ? ff.getSource() : f;
    }

    public static String name(Fluid f) {
        if (f == null || f == Fluids.EMPTY) return null;
        return BuiltInRegistries.FLUID.getKey(source(f)).getPath();
    }

    @Nullable
    public static String name(FluidStack s) {
        return s == null || s.isEmpty() ? null : name(s.getFluid());
    }

    /** Fluide du mod, puis vanilla ; null si inconnu. */
    @Nullable
    public static Fluid byName(String name) {
        if (name == null) return null;
        Fluid f = BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath(NewReactors.MODID, name));
        if (f == Fluids.EMPTY) f = BuiltInRegistries.FLUID.get(ResourceLocation.withDefaultNamespace(name));
        return f == Fluids.EMPTY ? null : f;
    }

    public static boolean is(FluidStack s, Fluid f) {
        return s != null && !s.isEmpty() && f != null && source(s.getFluid()) == source(f);
    }

    /** Id numérique synchronisé (GUI), -1 si vide. */
    public static int id(FluidStack s) {
        return s == null || s.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(source(s.getFluid()));
    }

    @Nullable
    public static Fluid byId(int id) {
        if (id < 0) return null;
        Fluid f = BuiltInRegistries.FLUID.byId(id);
        return f == null || f == Fluids.EMPTY ? null : f;
    }
}
