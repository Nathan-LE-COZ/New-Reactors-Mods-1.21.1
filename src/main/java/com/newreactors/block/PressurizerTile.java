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
 * Pressuriseur MK3 : consommateur du réseau BT (câble BT, batterie, sous-station).
 * Le contrôleur en dessous tire {@link ReactorAuxRules#PRESSURIZER_RF_PER_TICK} par tick ; sans énergie il ne régule plus.
 */
public class PressurizerTile extends NRTile {

    public PressurizerTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PRESSURIZER, pos, state);
    }

    private int energy;

    public int getEnergy() { return energy; }

    /** Tire la consommation d'un tick si le pressuriseur est allumé. @return vrai s'il régule ce tick. */
    public boolean draw(boolean switchedOn) {
        if (!ReactorAuxRules.pressurizerActive(switchedOn, energy)) return false;
        energy -= ReactorAuxRules.PRESSURIZER_RF_PER_TICK;
        setChanged();
        return true;
    }

    private final IEnergyStorage storage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int max, boolean simulate) {
            int n = Math.max(0, Math.min(max, ReactorAuxRules.PRESSURIZER_BUFFER - energy));
            if (!simulate && n > 0) { energy += n; setChanged(); }
            return n;
        }
        @Override public int extractEnergy(int max, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return energy; }
        @Override public int getMaxEnergyStored() { return ReactorAuxRules.PRESSURIZER_BUFFER; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    @Override
    public IEnergyStorage energyCap(@Nullable Direction side) { return storage; }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putInt("energy", energy);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        energy = tag.getInt("energy");
    }
}
