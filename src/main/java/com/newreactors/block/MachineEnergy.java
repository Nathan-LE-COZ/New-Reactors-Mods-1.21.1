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

/** Stockage FE interne : reçu par l'extérieur, consommé uniquement par la machine (pas d'extraction externe). */
public class MachineEnergy extends EnergyStorage {
    public MachineEnergy(int capacity, int maxReceive) {
        super(capacity, maxReceive, 0);
    }

    /** Applique la capacité et le débit d'entrée propres au palier (RF/t × 200 ticks de buffer). */
    public void configure(int newCapacity, int newMaxReceive) {
        this.capacity = newCapacity;
        this.maxReceive = newMaxReceive;
        this.energy = Math.min(this.energy, newCapacity);
    }

    /** Définit directement le stock (chargement NBT). */
    public void setStored(int value) {
        energy = Math.max(0, Math.min(capacity, value));
    }

    /** Consomme {@code amount} FE si disponibles. */
    public boolean consume(int amount) {
        if (energy < amount) {
            return false;
        }
        energy -= amount;
        return true;
    }
}
