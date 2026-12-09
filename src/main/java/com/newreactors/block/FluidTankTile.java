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

import net.minecraft.core.component.DataComponentMap;
import net.neoforged.neoforge.fluids.SimpleFluidContent;

/**
 * Réservoir vitré : stocke un seul fluide, pousse vers le bas (le haut pour un gaz) puis sur les côtés.
 * Garde son contenu une fois ramassé (composant newreactors:fluid). Synchro client pour le rendu.
 */
public class FluidTankTile extends NRTile {

    private static final int SYNC_PERIOD = 5;

    private FluidStack fluid = FluidStack.EMPTY;
    private boolean syncPending;
    private boolean pushing;

    public FluidTankTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLUID_TANK, pos, state);
    }

    public FluidTransport.Carrier carrier() {
        return getBlockState().getBlock() instanceof FluidTankBlock b ? b.getCarrier() : FluidTransport.Carrier.STEEL;
    }

    public int capacity() { return FluidTransport.capacity(carrier()); }

    public FluidStack getFluid() { return fluid.copy(); }

    void setFluid(FluidStack fs) {
        fluid = fs == null || fs.isEmpty() ? FluidStack.EMPTY : fs.copy();
        changed();
    }

    private void changed() {
        setChanged();
        syncPending = true;
    }

    public IFluidHandler getHandler() { return handler; }

    @Override
    public IFluidHandler fluidCap(@Nullable Direction side) { return handler; }

    private final BaseFluidHandler handler = new BaseFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int tank) { return getFluid(); }
        @Override public int getTankCapacity(int tank) { return capacity(); }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (resource == null || resource.isEmpty()) return 0;
            if (!FluidTransport.tankAccepts(carrier(), NRFluids.name(resource))) return 0;
            if (!fluid.isEmpty() && !FluidStack.isSameFluidSameComponents(fluid, resource)) return 0;
            int n = Math.min(capacity() - fluid.getAmount(), resource.getAmount());
            if (n <= 0) return 0;
            if (doFill) {
                if (fluid.isEmpty()) fluid = resource.copyWithAmount(n);
                else fluid.grow(n);
                changed();
            }
            return n;
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            if (resource == null || fluid.isEmpty() || !FluidStack.isSameFluidSameComponents(fluid, resource)) return FluidStack.EMPTY;
            return drain(resource.getAmount(), doDrain);
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            if (fluid.isEmpty() || maxDrain <= 0) return FluidStack.EMPTY;
            FluidStack out = fluid.copyWithAmount(Math.min(maxDrain, fluid.getAmount()));
            if (doDrain) {
                fluid.shrink(out.getAmount());
                if (fluid.isEmpty()) fluid = FluidStack.EMPTY;
                changed();
            }
            return out;
        }
    };

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide) return;
        if (!fluid.isEmpty() && !pushing && !w.hasNeighborSignal(getBlockPos())) push(w);
        if (syncPending && w.getGameTime() % SYNC_PERIOD == 0) {
            syncPending = false;
            sync();
            w.updateNeighbourForOutputSignal(getBlockPos(), getBlockState().getBlock());
        }
    }

    /**
     * Vrai pendant une poussée latérale : les tuyaux ne livrent alors pas aux autres réservoirs
     * (sinon deux réservoirs reliés par tuyau se renverraient le fluide en boucle).
     */
    static boolean sidePush;

    /** Fond d'abord (dessus pour un gaz : colonnes de réservoirs), puis les autres faces vers tuyaux, machines, ports. */
    private void push(Level w) {
        Direction main = FluidTransport.outputDown(fluid.getFluidType().isLighterThanAir()) ? Direction.DOWN : Direction.UP;
        pushing = true;
        try {
            pushTo(w, main, false);
            for (Direction f : Direction.values()) {
                if (fluid.isEmpty()) break;
                if (f != main) pushTo(w, f, true);
            }
        } finally {
            pushing = false;
        }
    }

    private void pushTo(Level w, Direction out, boolean side) {
        if (fluid.isEmpty()) return;
        BlockPos np = getBlockPos().relative(out);
        BlockEntity te = w.getBlockEntity(np);
        if (te == null || (side && te instanceof FluidTankTile)) return;
        // Faces latérales : seulement vers les blocs du mod (conduits, machines, ports). Un tuyau d'un autre mod
        // (Mekanism, Pipez, EnderIO...) renverrait sinon le fluide dans le réservoir d'arrivée, qui le repousserait
        // dans le tuyau, en boucle : on le laisse pomper lui-même (mode extraction / pull).
        if (side && !isOwn(te)) return;
        IFluidHandler h = Caps.fluid(w, np, out.getOpposite());
        if (h == null) return;
        FluidStack offer = fluid.copyWithAmount(Math.min(fluid.getAmount(), FluidTransport.TANK_PUSH_PER_TICK));
        sidePush = side;
        try {
            int n = h.fill(offer, FluidAction.EXECUTE);
            if (n > 0) handler.drain(n, FluidAction.EXECUTE);
        } finally {
            sidePush = false;
        }
    }

    private static boolean isOwn(BlockEntity te) {
        var key = net.minecraft.core.registries.BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(te.getType());
        return key != null && key.getNamespace().equals(com.newreactors.core.NewReactors.MODID);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (!fluid.isEmpty()) tag.put("Fluid", fluid.save(reg));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        fluid = tag.contains("Fluid") ? FluidStack.parseOptional(reg, tag.getCompound("Fluid")) : FluidStack.EMPTY;
    }

    @Override
    protected CompoundTag syncTag(HolderLookup.Provider reg) {
        CompoundTag t = new CompoundTag();
        if (!fluid.isEmpty()) t.put("Fluid", fluid.save(reg));
        return t;
    }

    @Override
    protected void readSync(CompoundTag tag, HolderLookup.Provider reg) {
        fluid = tag.contains("Fluid") ? FluidStack.parseOptional(reg, tag.getCompound("Fluid")) : FluidStack.EMPTY;
    }

    /** Objet ramassé : composant newreactors:fluid (copié par la loot table). */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder b) {
        super.collectImplicitComponents(b);
        if (!fluid.isEmpty()) b.set(NRComponents.FLUID, SimpleFluidContent.copyOf(fluid));
    }

    /** Pose de l'objet : reprend son contenu. */
    @Override
    protected void applyImplicitComponents(DataComponentInput in) {
        super.applyImplicitComponents(in);
        SimpleFluidContent c = in.get(NRComponents.FLUID);
        if (c != null) fluid = c.copy();
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Fluid");
    }
}
