package com.newreactors.block;

import com.newreactors.core.*;
import com.newreactors.init.*;
import com.newreactors.material.MaterialNBT;
import com.newreactors.sim.chem.*;
import com.newreactors.sim.fluid.*;
import com.newreactors.sim.power.*;
import com.newreactors.sim.reactor.*;
import com.newreactors.sim.rad.*;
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
import com.newreactors.sim.power.EnergyRoute.Node;

/**
 * Batterie du réseau basse tension : se charge depuis la sous-station ou le câble BT, alimente machines et câbles BT.
 * Survie : vide à la pose. Créative : source infinie, ne se charge pas.
 */
public class BatteryTile extends NRTile {

    public BatteryTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BATTERY, pos, state);
    }

    public static final int CAPACITY = 1_000_000;
    public static final int RATE = 10_000;
    public static final int CREATIVE_RATE = 100_000;

    private int energy;
    /** Flux du dernier tick complet (RF/t), pour le GUI. */
    private int accIn, accOut, lastIn, lastOut;

    public int getLastIn() { return lastIn; }
    public int getLastOut() { return lastOut; }

    public boolean isCreative() {
        return getBlockState().getBlock() instanceof BatteryBlock b && b.isCreative();
    }

    public int getEnergy() { return isCreative() ? CAPACITY : energy; }

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide) return;
        lastIn = accIn;
        lastOut = accOut;
        accIn = 0;
        accOut = 0;
        boolean creative = isCreative();
        int budget = creative ? CREATIVE_RATE : Math.min(RATE, energy);
        for (Direction f : Direction.values()) {
            if (budget <= 0) break;
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            if (!EnergyRoute.canFeed(Node.BATTERY, EnergyNodes.classify(te))) continue;
            IEnergyStorage target = Caps.energy(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (target == null) continue;
            int sent = target.receiveEnergy(budget, false);
            budget -= sent;
            accOut += sent;
            if (!creative && sent > 0) {
                energy -= sent;
                setChanged();
            }
        }
    }

    private final class Face implements IEnergyStorage {
        private final Direction side;
        Face(Direction side) { this.side = side; }

        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (isCreative() || maxReceive <= 0) return 0;
            if (side != null && getLevel() != null) {
                Node src = EnergyNodes.classify(getLevel().getBlockEntity(getBlockPos().relative(side)));
                if (!EnergyRoute.canFeed(src, Node.BATTERY)) return 0;
            }
            int n = Math.min(Math.min(RATE, maxReceive), CAPACITY - energy);
            if (!simulate && n > 0) {
                energy += n;
                accIn += n;
                setChanged();
            }
            return n;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            if (isCreative()) {
                int c = Math.min(maxExtract, CREATIVE_RATE);
                if (!simulate) accOut += c;
                return c;
            }
            int n = Math.min(Math.min(RATE, maxExtract), energy);
            if (!simulate && n > 0) {
                energy -= n;
                accOut += n;
                setChanged();
            }
            return n;
        }

        @Override public int getEnergyStored() { return getEnergy(); }
        @Override public int getMaxEnergyStored() { return CAPACITY; }
        @Override public boolean canExtract() { return true; }
        @Override public boolean canReceive() { return !isCreative(); }
    }

    private final Face[] faces = new Face[7];

    {
        for (Direction f : Direction.values()) faces[f.ordinal()] = new Face(f);
        faces[6] = new Face(null);
    }

    @Override
    public IEnergyStorage energyCap(@Nullable Direction facing) { return faces[facing == null ? 6 : facing.ordinal()]; }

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
