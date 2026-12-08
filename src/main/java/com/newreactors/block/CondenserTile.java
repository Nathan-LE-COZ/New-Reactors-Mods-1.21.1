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

/**
 * Condenseur : reçoit la vapeur détendue des turbines (collées ou par tuyau, fluide exhaust_steam par capability)
 * dans la limite de sa capacité de refroidissement, et rend de l'eau déminéralisée aux voisins (réacteur, tuyaux).
 * Refroidissement : blocs de tour aéroréfrigérante connectés + sources d'eau adjacentes (prise d'eau)
 * + eau vanilla amenée par tuyau ou aspirée dans un réservoir collé (consommée, cf. CondenserModel).
 */
public class CondenserTile extends NRTile implements com.newreactors.gui.InfoTile {

    public CondenserTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONDENSER, pos, state);
    }

    private static final int SCAN_EVERY_TICKS = 20;
    /** Eau aspirée par tick dans chaque réservoir voisin, au plus. */
    private static final int PULL_PER_TICK = 1_000;

    private final NRTank water = new NRTank(16_000);
    /** Eau de refroidissement (vanilla), entrée par tuyau ou aspirée. */
    private final NRTank cooling = new NRTank(8_000);
    private int towers, sources, scanCooldown;
    /** Tick monde du budget courant ; le budget repart à la capacité à chaque nouveau tick. */
    private long budgetTick = -1;
    private long budget;
    /** Vapeur condensée pas encore convertie en eau (< CONDENSATE_RATIO). */
    private long remainder;
    /** Dernier tick monde où la turbine a offert de la vapeur, et ce qui a été accepté (diagnostic). */
    private long lastOfferTick = -1;
    private int lastOffered, lastAccepted;

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide) return;
        if (--scanCooldown <= 0) {
            scanCooldown = SCAN_EVERY_TICKS;
            scan(w);
        }
        pushWater(w);
        pullCooling(w);
    }

    /**
     * Condense jusqu'à {@code mb} de vapeur ce tick. Renvoie la quantité acceptée (0 si pas de refroidissement).
     * Appelé par TurbineTile ; le surplus d'eau quand le réservoir est plein est perdu (purge).
     */
    public int accept(int mb) {
        return accept(mb, true);
    }

    /** Version simulable (remplissage par capability : turbine collée ou tuyau de vapeur détendue). */
    public int accept(int mb, boolean doIt) {
        Level w = getLevel();
        if (w == null || mb <= 0) return 0;
        long now = w.getGameTime();
        long available = now != budgetTick ? CondenserModel.capacity(towers, sources) : budget;
        int fixed = (int) Math.min(mb, available);
        int take = fixed;
        int used = 0;
        if (take < mb) {
            // complément par l'eau de refroidissement amenée par tuyau
            used = CondenserModel.coolingWaterNeeded(mb - take, cooling.getFluidAmount());
            take = (int) Math.min(mb, take + (long) used * CondenserModel.COOLING_WATER_RATIO);
        }
        if (!doIt) return take;
        if (now != budgetTick) {
            budgetTick = now;
            budget = CondenserModel.capacity(towers, sources);
        }
        budget -= fixed;
        if (used > 0) cooling.drainInternal(used, true);
        if (lastOfferTick != now) {
            lastOffered = 0;
            lastAccepted = 0;
        }
        lastOfferTick = now;
        lastOffered += mb;
        if (take <= 0) return 0;
        lastAccepted += take;
        long[] r = CondenserModel.condensate(remainder, take);
        remainder = r[1];
        if (r[0] > 0) {
            water.fillInternal(new FluidStack(ModFluids.DEMINERALIZED_WATER, (int) Math.min(Integer.MAX_VALUE, r[0])), true);
        }
        setChanged();
        return take;
    }

    private void scan(Level w) {
        BlockPos c = getBlockPos();
        int src = 0;
        Deque<BlockPos> queue = new ArrayDeque<>();
        for (Direction f : Direction.values()) {
            BlockPos n = c.relative(f);
            BlockState s = w.getBlockState(n);
            if (s.getFluidState().isSourceOfType(Fluids.WATER)) {
                src++; // source d'eau (prise d'eau externe)
            } else if (s.getBlock() == ModReactors.COOLING_TOWER) {
                queue.add(n);
            }
        }
        // blocs de tour connectés entre eux, plafonnés
        Set<BlockPos> seen = new HashSet<>();
        while (!queue.isEmpty() && seen.size() < CondenserModel.MAX_TOWER_BLOCKS) {
            BlockPos p = queue.poll();
            if (!seen.add(p)) continue;
            for (Direction f : Direction.values()) {
                BlockPos n = p.relative(f);
                if (!seen.contains(n) && w.getBlockState(n).getBlock() == ModReactors.COOLING_TOWER) queue.add(n);
            }
        }
        sources = src;
        towers = seen.size();
    }

    /** Pousse l'eau vers les voisins qui en acceptent (réacteur, tuyaux), sauf turbines et condenseurs. */
    private void pushWater(Level w) {
        for (Direction f : Direction.values()) {
            if (water.getFluidAmount() <= 0) return;
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            if (te == null || te instanceof TurbineTile || te instanceof CondenserTile) continue;
            IFluidHandler h = Caps.fluid(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (h == null) continue;
            int filled = h.fill(new FluidStack(ModFluids.DEMINERALIZED_WATER, water.getFluidAmount()), FluidAction.EXECUTE);
            if (filled > 0) water.drainInternal(filled, true);
        }
    }

    /** Aspire l'eau vanilla des réservoirs voisins (hors turbines, condenseurs) tant que le réservoir n'est pas plein. */
    private void pullCooling(Level w) {
        for (Direction f : Direction.values()) {
            int room = cooling.getCapacity() - cooling.getFluidAmount();
            if (room <= 0) return;
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            if (te == null || te instanceof TurbineTile || te instanceof CondenserTile) continue;
            IFluidHandler h = Caps.fluid(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (h == null) continue;
            FluidStack got = h.drain(new FluidStack(Fluids.WATER, Math.min(room, PULL_PER_TICK)), FluidAction.EXECUTE);
            if (!got.isEmpty()) cooling.fill(got, true);
        }
    }

    public long getLastOfferTick() { return lastOfferTick; }
    public int getLastOffered() { return lastOffered; }
    public int getLastAccepted() { return lastAccepted; }

    public int getTowers() { return towers; }

    @Override
    public int[] guiValues() {
        boolean recent = getLevel() != null && lastOfferTick >= 0 && getLevel().getGameTime() - lastOfferTick <= 40;
        return new int[] {towers, sources, (int) Math.min(Integer.MAX_VALUE, getCapacity()),
                cooling.getFluidAmount(), cooling.getCapacity(), water.getFluidAmount(), water.getCapacity(),
                recent ? lastOffered : 0, recent ? lastAccepted : 0};
    }
    public int getSources() { return sources; }
    public long getCapacity() { return CondenserModel.capacity(towers, sources); }
    public NRTank getWaterTank() { return water; }
    public NRTank getCoolingTank() { return cooling; }

    @Override
    public IFluidHandler fluidCap(@Nullable Direction side) { return waterHandler; }

    /** Entrée : eau vanilla de refroidissement. Sortie : eau déminéralisée condensée. */
    private final IFluidHandler waterHandler = new BaseFluidHandler() {
        @Override
        protected NRTank[] tanks() { return new NRTank[] {water, cooling}; }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (resource == null) return 0;
            if (resource.getFluid() == ModFluids.EXHAUST_STEAM) return accept(resource.getAmount(), doFill);
            if (resource.getFluid() != Fluids.WATER) return 0;
            return cooling.fillInternal(resource, doFill);
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            if (resource == null || resource.getFluid() != ModFluids.DEMINERALIZED_WATER) return null;
            return water.drainInternal(resource.getAmount(), doDrain);
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) { return water.drainInternal(maxDrain, doDrain); }
    };

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("water", water.writeToNBT(reg, new CompoundTag()));
        tag.put("cooling", cooling.writeToNBT(reg, new CompoundTag()));
        tag.putLong("remainder", remainder);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        water.readFromNBT(reg, tag.getCompound("water"));
        cooling.readFromNBT(reg, tag.getCompound("cooling"));
        remainder = tag.getLong("remainder");
    }
}
