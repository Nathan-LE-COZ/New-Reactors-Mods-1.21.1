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
 * Conduit sans stock : ce qui entre par une face est livré tout de suite aux blocs raccordés au réseau
 * (les blocs non-conduits voisins du réseau), sauf celui d'où ça vient. Énergie : règles de chaîne
 * {@link EnergyRoute}. Fluides : chaque fluide va aux blocs qui l'acceptent (un réseau peut en porter plusieurs) ;
 * le tuyau en acier refuse le Nébrium ({@link FluidTransport}).
 */
public class ConduitTile extends NRTile {

    public ConduitTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONDUIT, pos, state);
    }

    /** Taille max d'un réseau (nombre de conduits parcourus). */
    public static final int MAX_NETWORK = 2048;
    /** Capacité affichée aux autres mods (le conduit ne stocke rien). */
    private static final int NOMINAL = 1_000_000;

    /** Révision par monde : incrémentée à chaque pose / casse / changement de voisin d'un conduit. */
    private static final Map<Level, long[]> REVISION = Collections.synchronizedMap(new WeakHashMap<Level, long[]>());
    /** Garde contre la réentrance (une livraison qui retomberait dans un réseau). */
    private static int depth;

    private List<Endpoint> endpoints = Collections.emptyList();
    private long cachedRevision = -1;
    private int roundRobin;

    /** Bloc raccordé au réseau, vu depuis {@code side} (face du bloc tournée vers le conduit). */
    private static final class Endpoint {
        final BlockPos pos;
        final Direction side;
        Endpoint(BlockPos pos, Direction side) { this.pos = pos; this.side = side; }
    }

    public static void invalidate(Level w) {
        if (w == null) return;
        synchronized (REVISION) {
            long[] r = REVISION.get(w);
            if (r == null) REVISION.put(w, new long[] {1});
            else r[0]++;
        }
    }

    private static long revision(Level w) {
        synchronized (REVISION) {
            long[] r = REVISION.get(w);
            return r == null ? 0 : r[0];
        }
    }

    public ConduitBlock.Kind getKind() {
        return getBlockState().getBlock() instanceof ConduitBlock b ? b.getKind() : null;
    }

    /** Blocs raccordés au réseau de ce conduit (parcours en largeur, mis en cache jusqu'au prochain changement). */
    private List<Endpoint> endpoints() {
        Level w = getLevel();
        long rev = revision(w);
        if (rev == cachedRevision) return endpoints;
        ConduitBlock.Kind kind = getKind();
        List<Endpoint> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        Set<String> seenEnd = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        queue.add(getBlockPos());
        while (!queue.isEmpty() && seen.size() < MAX_NETWORK) {
            BlockPos p = queue.poll();
            if (!seen.add(p)) continue;
            for (Direction f : Direction.values()) {
                BlockPos n = p.relative(f);
                if (!w.isLoaded(n)) continue;
                Block b = w.getBlockState(n).getBlock();
                if (b instanceof ConduitBlock) {
                    if (((ConduitBlock) b).getKind() == kind && !seen.contains(n)) queue.add(n);
                    continue;
                }
                if (w.getBlockEntity(n) == null) continue;
                Direction side = f.getOpposite();
                if (seenEnd.add(n.asLong() + ":" + side.ordinal())) out.add(new Endpoint(n, side));
            }
        }
        endpoints = out;
        cachedRevision = rev;
        return out;
    }

    // ---- Énergie ------------------------------------------------------------

    private int routeEnergy(Direction from, int amount, boolean simulate) {
        Level w = getLevel();
        ConduitBlock.Kind kind = getKind();
        if (w == null || w.isClientSide || kind == null || kind.node == null || amount <= 0 || depth > 0) return 0;
        BlockPos srcPos = from == null ? null : getBlockPos().relative(from);
        Node source = srcPos == null ? Node.CONSUMER : EnergyNodes.classify(w.getBlockEntity(srcPos));
        if (!EnergyRoute.canFeed(source, kind.node)) return 0;
        List<Endpoint> list = endpoints();
        if (list.isEmpty()) return 0;
        int sent = 0;
        depth++;
        try {
            int start = roundRobin++ % list.size();
            for (int i = 0; i < list.size() && sent < amount; i++) {
                Endpoint e = list.get((start + i) % list.size());
                if (e.pos.equals(srcPos)) continue;
                BlockEntity te = w.getBlockEntity(e.pos);
                if (te == null || !EnergyRoute.canDeliver(source, kind.node, EnergyNodes.classify(te))) continue;
                IEnergyStorage target = Caps.energy(w, e.pos, e.side);
                if (target != null) sent += target.receiveEnergy(amount - sent, simulate);
            }
        } finally {
            depth--;
        }
        return sent;
    }

    private final class EnergyFace implements IEnergyStorage {
        private final Direction side;
        EnergyFace(Direction side) { this.side = side; }
        @Override public int receiveEnergy(int maxReceive, boolean simulate) { return routeEnergy(side, maxReceive, simulate); }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return NOMINAL; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    }

    // ---- Fluides ------------------------------------------------------------

    private int routeFluid(Direction from, FluidStack resource, boolean doFill) {
        Level w = getLevel();
        if (w == null || w.isClientSide || resource == null || resource.isEmpty() || depth > 0) return 0;
        ConduitBlock.Kind kind = getKind();
        if (kind == null || !FluidTransport.accepts(kind.carrier(), NRFluids.name(resource))) return 0;
        BlockPos srcPos = from == null ? null : getBlockPos().relative(from);
        List<Endpoint> list = endpoints();
        if (list.isEmpty()) return 0;
        int sent = 0;
        depth++;
        try {
            int start = roundRobin++ % list.size();
            for (int i = 0; i < list.size() && sent < resource.getAmount(); i++) {
                Endpoint e = list.get((start + i) % list.size());
                if (e.pos.equals(srcPos)) continue;
                BlockEntity te = w.getBlockEntity(e.pos);
                if (te instanceof FluidTankTile && FluidTankTile.sidePush) continue;
                if (te == null) continue;
                IFluidHandler h = Caps.fluid(w, e.pos, e.side);
                if (h == null) continue;
                sent += h.fill(resource.copyWithAmount(resource.getAmount() - sent),
                        doFill ? FluidAction.EXECUTE : FluidAction.SIMULATE);
            }
        } finally {
            depth--;
        }
        return sent;
    }

    private final class FluidFace extends BaseFluidHandler {
        private final Direction side;
        FluidFace(Direction side) { this.side = side; }
        @Override public int getTanks() { return 1; }
        @Override public int getTankCapacity(int tank) { return NOMINAL; }
        @Override public int fill(FluidStack resource, boolean doFill) { return routeFluid(side, resource, doFill); }
        @Override public FluidStack drain(FluidStack resource, boolean doDrain) { return null; }
        @Override public FluidStack drain(int maxDrain, boolean doDrain) { return null; }
    }

    // ---- Objets ------------------------------------------------------------

    /** Livre l'objet au premier inventaire du réseau qui l'accepte (tourniquet) ; renvoie le reste. */
    private ItemStack routeItem(Direction from, ItemStack stack, boolean simulate) {
        Level w = getLevel();
        if (w == null || w.isClientSide || stack.isEmpty() || depth > 0) return stack;
        BlockPos srcPos = from == null ? null : getBlockPos().relative(from);
        List<Endpoint> list = endpoints();
        if (list.isEmpty()) return stack;
        ItemStack rest = stack;
        depth++;
        try {
            int start = Math.floorMod(simulate ? roundRobin : roundRobin++, list.size());
            for (int i = 0; i < list.size() && !rest.isEmpty(); i++) {
                Endpoint e = list.get((start + i) % list.size());
                if (e.pos.equals(srcPos)) continue;
                BlockEntity te = w.getBlockEntity(e.pos);
                if (te == null || te instanceof ItemExtractorTile) continue;
                IItemHandler h = Caps.items(w, e.pos, e.side);
                if (h != null) rest = ItemHandlerHelper.insertItem(h, rest, simulate);
            }
        } finally {
            depth--;
        }
        return rest;
    }

    /** Face d'entrée d'objets : un emplacement virtuel toujours vide, rien ne se retire. */
    private final class ItemFace implements IItemHandler {
        private final Direction side;
        ItemFace(Direction side) { this.side = side; }
        @Override public int getSlots() { return 1; }
        @Override public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return routeItem(side, stack, simulate); }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return true; }
    }

    private final ItemFace[] itemFaces = new ItemFace[7];
    private final EnergyFace[] energyFaces = new EnergyFace[7];
    private final FluidFace[] fluidFaces = new FluidFace[7];

    {
        for (Direction f : Direction.values()) {
            energyFaces[f.ordinal()] = new EnergyFace(f);
            fluidFaces[f.ordinal()] = new FluidFace(f);
            itemFaces[f.ordinal()] = new ItemFace(f);
        }
        itemFaces[6] = new ItemFace(null);
        energyFaces[6] = new EnergyFace(null);
        fluidFaces[6] = new FluidFace(null);
    }

    @Override
    public IFluidHandler fluidCap(@Nullable Direction facing) {
        ConduitBlock.Kind k = getKind();
        return k != null && k.isFluid() ? fluidFaces[facing == null ? 6 : facing.ordinal()] : null;
    }

    @Override
    public IEnergyStorage energyCap(@Nullable Direction facing) {
        ConduitBlock.Kind k = getKind();
        return k != null && k.node != null ? energyFaces[facing == null ? 6 : facing.ordinal()] : null;
    }

    @Override
    public IItemHandler itemCap(@Nullable Direction facing) {
        return getKind() == ConduitBlock.Kind.ITEM ? itemFaces[facing == null ? 6 : facing.ordinal()] : null;
    }
}
