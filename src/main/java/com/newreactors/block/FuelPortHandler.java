package com.newreactors.block;

import com.newreactors.core.*;
import com.newreactors.init.*;
import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.chem.*;
import com.newreactors.sim.fluid.*;
import com.newreactors.sim.power.*;
import com.newreactors.sim.rad.*;
import com.newreactors.sim.reactor.*;
import com.newreactors.sim.material.MaterialData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import javax.annotation.Nullable;
import java.util.*;

/**
 * Vue filtrée des emplacements de combustible du contrôleur, pour les ports combustible.
 * IN : insertion d'assemblages neufs (UO2 / MOX) seulement. OUT : extraction des usés et du corium seulement.
 * GUI : insertion d'assemblages neufs, retrait de tout (à la main).
 */
public class FuelPortHandler implements IItemHandlerModifiable {

    public enum Mode { IN, OUT, GUI }

    /** Fournit les emplacements du contrôleur relié (null = port non relié). */
    public interface Source { ItemStackHandler fuel(); }

    private final Source source;
    private final Mode mode;

    public FuelPortHandler(Source source, Mode mode) {
        this.source = source;
        this.mode = mode;
    }

    public static boolean isFresh(ItemStack s) {
        return !s.isEmpty() && (s.getItem() == ModItems.UO2_FUEL_ASSEMBLY || s.getItem() == ModItems.MOX_FUEL_ASSEMBLY);
    }

    public static boolean isWaste(ItemStack s) {
        return !s.isEmpty() && (s.getItem() == ModItems.SPENT_FUEL_HOT || s.getItem() == ModItems.SPENT_FUEL_COOLED
                || s.getItem() == ModItems.CORIUM);
    }

    @Override
    public int getSlots() {
        ItemStackHandler f = source.fuel();
        return f == null ? 0 : f.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        ItemStackHandler f = source.fuel();
        return f == null || slot >= f.getSlots() ? ItemStack.EMPTY : f.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        ItemStackHandler f = source.fuel();
        if (f == null || mode == Mode.OUT || !isFresh(stack) || slot >= f.getSlots()) return stack;
        return f.insertItem(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        ItemStackHandler f = source.fuel();
        if (f == null || mode == Mode.IN || slot >= f.getSlots()) return ItemStack.EMPTY;
        if (mode == Mode.OUT && !isWaste(f.getStackInSlot(slot))) return ItemStack.EMPTY;
        return f.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        ItemStackHandler f = source.fuel();
        return f == null || slot >= f.getSlots() ? 0 : f.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) { return mode != Mode.OUT && isFresh(stack); }

    /** Synchro des slots de GUI côté client. */
    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        ItemStackHandler f = source.fuel();
        if (f != null && slot < f.getSlots()) f.setStackInSlot(slot, stack);
    }
}
