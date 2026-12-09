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
import net.neoforged.neoforge.items.wrapper.EmptyItemHandler;

/** Port de coque : délègue au contrôleur qui l'a enregistré à la dernière validation. */
public class ReactorPortTile extends NRTile {

    public ReactorPortTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.REACTOR_PORT, pos, state);
    }

    private BlockPos controller;


    public ReactorPortBlock.Kind getKind() {
        return getBlockState().getBlock() instanceof ReactorPortBlock b ? b.getKind() : null;
    }

    void setController(BlockPos c) {
        if (c == null ? controller == null : c.equals(controller)) return;
        controller = c;
        setChanged();
        if (level != null) level.invalidateCapabilities(worldPosition);
    }

    /** Contrôleur relié, si la structure est valide et que ce port en fait partie ; null sinon. */
    public ReactorTile reactor() {
        Level w = getLevel();
        if (w == null || controller == null || !w.isLoaded(controller)) return null;
        BlockEntity te = w.getBlockEntity(controller);
        if (!(te instanceof ReactorTile)) return null;
        ReactorTile r = (ReactorTile) te;
        return r.isValid() && r.hasPort(getBlockPos()) ? r : null;
    }

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide) return;
        ReactorPortBlock.Kind k = getKind();
        if (k == ReactorPortBlock.Kind.STEAM) {
            ReactorTile r = reactor();
            if (r != null) r.pushSteamFromPort(w, getBlockPos());
        } else if (k == ReactorPortBlock.Kind.NEBRIUM_OUT) {
            ReactorTile r = reactor();
            if (r != null) r.pushDepletedFromPort(w, getBlockPos());
        } else if (k == ReactorPortBlock.Kind.FUEL_OUT && w.getGameTime() % PUSH_PERIOD == 0) {
            pushWaste(w);
        }
    }

    /** Port combustible usé : cadence d'éjection (ticks), un objet par emplacement et par passage. */
    public static final int PUSH_PERIOD = 10;

    private final FuelPortHandler.Source fuelSource = () -> {
        ReactorTile r = reactor();
        return r == null ? null : r.getFuelHandler();
    };
    private final FuelPortHandler fuelIn = new FuelPortHandler(fuelSource, FuelPortHandler.Mode.IN);
    private final FuelPortHandler fuelOut = new FuelPortHandler(fuelSource, FuelPortHandler.Mode.OUT);
    private final FuelPortHandler fuelGui = new FuelPortHandler(fuelSource, FuelPortHandler.Mode.GUI);

    /** Vue des emplacements du contrôleur pour la GUI du port (neufs seulement en entrée, retrait libre). */
    public FuelPortHandler getGuiHandler() { return fuelGui; }

    /** Pousse les assemblages usés et le corium vers les inventaires voisins hors réacteur (câble d'objets, coffre…). */
    private void pushWaste(Level w) {
        if (reactor() == null) return;
        for (Direction f : Direction.values()) {
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            if (te instanceof ReactorTile || te instanceof ReactorPortTile) continue;
            IItemHandler target = Caps.items(w, getBlockPos().relative(f), f.getOpposite());
            if (target == null) continue;
            for (int i = 0; i < fuelOut.getSlots(); i++) {
                ItemStack one = fuelOut.extractItem(i, 1, true);
                if (one.isEmpty()) continue;
                if (!ItemHandlerHelper.insertItem(target, one, true).isEmpty()) continue;
                ItemHandlerHelper.insertItem(target, fuelOut.extractItem(i, 1, false), false);
            }
        }
    }

    /**
     * Vues stables renvoyées aux tuyaux : NeoForge met les capabilities en cache (BlockCapabilityCache des
     * Mekanism, Pipez, AE2...), donc on ne renvoie jamais directement un handler du contrôleur, qui peut être
     * déchargé puis recréé : chaque appel retrouve le contrôleur courant.
     */
    private final IItemHandler accessView = new IItemHandler() {
        private IItemHandler d() { ReactorTile r = reactor(); return r == null ? EmptyItemHandler.INSTANCE : r.getFuelHandler(); }
        @Override public int getSlots() { return d().getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return d().getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return d().insertItem(slot, stack, simulate); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return d().extractItem(slot, amount, simulate); }
        @Override public int getSlotLimit(int slot) { return d().getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return d().isItemValid(slot, stack); }
    };

    private final IFluidHandler nebriumInView = delegate(true), nebriumOutView = delegate(false);

    private IFluidHandler delegate(boolean in) {
        return new IFluidHandler() {
            private IFluidHandler d() {
                ReactorTile r = reactor();
                return r == null ? EMPTY_FLUID : in ? r.getNebriumInHandler() : r.getNebriumOutHandler();
            }
            @Override public int getTanks() { return d().getTanks(); }
            @Override public FluidStack getFluidInTank(int tank) { return d().getFluidInTank(tank); }
            @Override public int getTankCapacity(int tank) { return d().getTankCapacity(tank); }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return d().isFluidValid(tank, stack); }
            @Override public int fill(FluidStack resource, FluidAction action) { return d().fill(resource, action); }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return d().drain(resource, action); }
            @Override public FluidStack drain(int maxDrain, FluidAction action) { return d().drain(maxDrain, action); }
        };
    }

    /** Port non relié : aucun réservoir. */
    private static final IFluidHandler EMPTY_FLUID = new BaseFluidHandler() {};

    /** Réservoir vu par les tuyaux : entrée d'eau du contrôleur ou sa vapeur. */
    private IFluidHandler view() {
        ReactorTile r = reactor();
        if (r == null) return EMPTY_FLUID;
        return getKind() == ReactorPortBlock.Kind.WATER ? r.getPortWaterHandler() : r.getSteamView();
    }

    /** Port d'eau : remplissage seulement. Port de vapeur : vidange seulement (pompes d'autres mods). */
    private final IFluidHandler fluid = new BaseFluidHandler() {
        @Override public int getTanks() { return view().getTanks(); }
        @Override public FluidStack getFluidInTank(int tank) { return view().getFluidInTank(tank); }
        @Override public int getTankCapacity(int tank) { return view().getTankCapacity(tank); }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            ReactorTile r = reactor();
            if (r == null || getKind() != ReactorPortBlock.Kind.WATER) return 0;
            return r.getPortWaterHandler().fill(resource, doFill ? FluidAction.EXECUTE : FluidAction.SIMULATE);
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            ReactorTile r = reactor();
            if (r == null || getKind() != ReactorPortBlock.Kind.STEAM) return FluidStack.EMPTY;
            FluidStack d = r.drainSteam(resource.getAmount(), false);
            if (d.isEmpty() || !FluidStack.isSameFluidSameComponents(d, resource)) return FluidStack.EMPTY;
            return r.drainSteam(resource.getAmount(), doDrain);
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            ReactorTile r = reactor();
            if (r == null || getKind() != ReactorPortBlock.Kind.STEAM) return FluidStack.EMPTY;
            return r.drainSteam(maxDrain, doDrain);
        }
    };

    /**
     * Port électrique : pas de stock. Reçoit seulement d'une turbine ou d'un arbre collés (renvoyé tout de suite
     * vers la sortie par le contrôleur) ; la sortie vers ligne HT / sous-station est poussée par le contrôleur.
     */
    private final IEnergyStorage[] energy = new IEnergyStorage[7];

    private IEnergyStorage energyFace(final Direction side) {
        int i = side == null ? 6 : side.ordinal();
        if (energy[i] == null) {
            energy[i] = new IEnergyStorage() {
                @Override
                public int receiveEnergy(int maxReceive, boolean simulate) {
                    ReactorTile r = reactor();
                    if (r == null || side == null || maxReceive <= 0) return 0;
                    EnergyRoute.Node src = EnergyNodes.classify(getLevel(), getBlockPos().relative(side));
                    if (src != EnergyRoute.Node.TURBINE && src != EnergyRoute.Node.SHAFT) return 0;
                    return r.deliverPower(maxReceive, simulate);
                }
                @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
                @Override public int getEnergyStored() { return 0; }
                @Override public int getMaxEnergyStored() { return 0; }
                @Override public boolean canExtract() { return false; }
                @Override public boolean canReceive() { return reactor() != null; }
            };
        }
        return energy[i];
    }

    @Override
    public IItemHandler itemCap(@Nullable Direction side) {
        ReactorPortBlock.Kind k = getKind();
        if (k == ReactorPortBlock.Kind.ACCESS) return accessView;
        if (k == ReactorPortBlock.Kind.FUEL_IN) return fuelIn;
        if (k == ReactorPortBlock.Kind.FUEL_OUT) return fuelOut;
        return null;
    }

    @Override
    public IFluidHandler fluidCap(@Nullable Direction side) {
        ReactorPortBlock.Kind k = getKind();
        if (k == ReactorPortBlock.Kind.NEBRIUM) return nebriumInView;
        if (k == ReactorPortBlock.Kind.NEBRIUM_OUT) return nebriumOutView;
        if (k == ReactorPortBlock.Kind.WATER || k == ReactorPortBlock.Kind.STEAM) return fluid;
        return null;
    }

    @Override
    public IEnergyStorage energyCap(@Nullable Direction side) {
        return getKind() == ReactorPortBlock.Kind.POWER ? energyFace(side) : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (controller != null) tag.putLong("controller", controller.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        controller = tag.contains("controller") ? BlockPos.of(tag.getLong("controller")) : null;
    }
}
