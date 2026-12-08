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
 * Core catcher MK3 (sous le contrôleur) : reçoit le corium d'une fusion contenue.
 * Rien ne s'y insère ; le corium ne se retire (main, trémie) qu'une fois le cœur sous 30 % de chaleur.
 */
public class CoreCatcherTile extends NRTile {

    public CoreCatcherTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CORE_CATCHER, pos, state);
    }

    private final ItemStackHandler stored = new ItemStackHandler(ReactorAuxRules.CATCHER_SLOTS) {
        @Override
        protected void onContentsChanged(int slot) { setChanged(); }
    };

    /** Vue externe (GUI, trémie) : insertion refusée, extraction seulement à froid. */
    private final IItemHandlerModifiable guarded = new IItemHandlerModifiable() {
        /** Utilisé par les slots de GUI (synchro client). */
        @Override public void setStackInSlot(int slot, ItemStack stack) { stored.setStackInSlot(slot, stack); }
        @Override public int getSlots() { return stored.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return stored.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public int getSlotLimit(int slot) { return stored.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return canExtract() ? stored.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
    };

    public IItemHandler getGuardedHandler() { return guarded; }

    /** Contrôleur au-dessus, null s'il n'y en a pas. */
    public ReactorTile reactor() {
        if (getLevel() == null) return null;
        BlockEntity te = getLevel().getBlockEntity(getBlockPos().above());
        return te instanceof ReactorTile ? (ReactorTile) te : null;
    }

    public double reactorHeat() {
        ReactorTile r = reactor();
        return r == null ? 0.0 : r.getThermal().getHeat();
    }

    public boolean canExtract() { return ReactorAuxRules.canExtractCorium(reactorHeat()); }

    /** Fusion contenue : le combustible fondu tombe ici. */
    public void receiveCorium(int count) {
        ItemStack rest = new ItemStack(ModItems.CORIUM, count);
        for (int i = 0; i < stored.getSlots() && !rest.isEmpty(); i++) rest = stored.insertItem(i, rest, false);
    }

    public int coriumCount() {
        int n = 0;
        for (int i = 0; i < stored.getSlots(); i++) {
            ItemStack s = stored.getStackInSlot(i);
            n += s.getCount();
        }
        return n;
    }

    public boolean isEmpty() { return coriumCount() == 0; }

    @Override
    public IItemHandler itemCap(@Nullable Direction side) { return guarded; }

    /** Casse du bloc : le corium est lâché quoi qu'il arrive. */
    public void dropContents() {
        for (int i = 0; i < stored.getSlots(); i++) {
            ItemStack s = stored.getStackInSlot(i);
            if (!s.isEmpty()) net.minecraft.world.Containers.dropItemStack(getLevel(),
                    getBlockPos().getX() + 0.5, getBlockPos().getY() + 0.5, getBlockPos().getZ() + 0.5, s);
            stored.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("corium", stored.serializeNBT(reg));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        if (tag.contains("corium")) stored.deserializeNBT(reg, tag.getCompound("corium"));
    }
}
