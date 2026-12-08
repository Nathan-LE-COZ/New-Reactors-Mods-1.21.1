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
 * Turbine : vapeur propre -> RF, vapeur détendue -> condenseurs adjacents (MK2/MK3 : 50 % sans condenseur). Débit max 1000 mB/t. Le RF est poussé vers les voisins énergie.
 */
public class TurbineTile extends NRTile implements com.newreactors.gui.InfoTile {

    public TurbineTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TURBINE, pos, state);
    }

    private final NRTank steam = new NRTank(10000);
    private int lastRf;
    private int lastCondensed;
    private int lastMb;
    private boolean sized;
    /** Contrôleur qui pousse sa vapeur en ce moment (posé par ReactorTile autour de ses envois, thread serveur). */
    static BlockPos sendingReactor;
    /** Réacteur qui a fourni la vapeur, et tick monde du dernier apport : le RF part vers ses ports électriques. */
    private BlockPos feeder;
    private long feederTick;

    private TurbineTier tier() {
        return getBlockState().getBlock() instanceof TurbineBlock b ? b.getTier() : TurbineTier.MK1;
    }

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide) return;
        if (!sized) {
            steam.setCapacity(tier().tankCapacity);
            sized = true;
        }

        FluidStack available = steam.getFluid();
        int mb = 0;
        if (available.getFluid() == ModFluids.CLEAN_STEAM) {
            mb = Math.min(tier().maxSteamPerTick, available.getAmount());
            steam.drainInternal(mb, true);
        }
        // vapeur détendue vers le condenseur (collé ou par tuyau) ; MK2/MK3 sans condensation : rendement réduit
        int condensed = 0;
        for (Direction f : Direction.values()) {
            if (condensed >= mb) break;
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            if (te == null || te instanceof TurbineTile || te instanceof ReactorTile || te instanceof ReactorPortTile) continue;
            IFluidHandler h = Caps.fluid(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (h != null && mb > condensed) condensed += h.fill(new FluidStack(ModFluids.EXHAUST_STEAM, mb - condensed), FluidAction.EXECUTE);
        }
        lastCondensed = condensed;
        lastMb = mb;
        lastRf = CondenserModel.turbineRf(tier(), mb, condensed);
        pushEnergy(w, lastRf);
        // ronronnement : son de 2 s rejoué toutes les 40 ticks tant que la turbine produit
        if (lastRf > 0 && (w.getGameTime() + getBlockPos().hashCode()) % 40 == 0) {
            w.playSound(null, getBlockPos(), ModSounds.TURBINE_RUN,
                    SoundSource.BLOCKS, 0.8f, 1.0f - 0.08f * tier().ordinal());
        }
        setChanged();
    }

    /** Pousse le RF vers les alternateurs, collés ou au bout d'un arbre de transmission (cf. EnergyRoute). */
    private void pushEnergy(Level w, int rf) {
        int remaining = rf;
        for (Direction f : Direction.values()) {
            if (remaining <= 0) break;
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            if (te == null || !EnergyRoute.canFeed(EnergyRoute.Node.TURBINE, EnergyNodes.classify(te))) continue;
            IEnergyStorage target = Caps.energy(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (target != null) {
                remaining -= target.receiveEnergy(remaining, false);
            }
        }
        // Reste : port électrique de la cuve qui a fourni la vapeur (par tuyau ou collée), s'il est récent
        if (remaining > 0 && feeder != null && w.getGameTime() - feederTick <= 40 && w.isLoaded(feeder)) {
            BlockEntity te = w.getBlockEntity(feeder);
            if (te instanceof ReactorTile && ((ReactorTile) te).isValid()) {
                remaining -= ((ReactorTile) te).deliverPower(remaining, false);
            }
        }
    }

    /** Réacteur qui alimente cette turbine (null si aucun depuis 2 s). */
    public BlockPos getFeeder() {
        Level w = getLevel();
        return feeder != null && w != null && w.getGameTime() - feederTick <= 40 ? feeder : null;
    }

    public int getLastRf() { return lastRf; }

    @Override
    public int[] guiValues() {
        TurbineTier t = tier();
        return new int[] {steam.getFluidAmount(), steam.getCapacity(), lastMb, t.maxSteamPerTick, lastRf, lastCondensed,
                t.ordinal(), getFeeder() != null ? 1 : 0};
    }
    public int getLastCondensed() { return lastCondensed; }
    public NRTank getSteamTank() { return steam; }

    @Override
    public IFluidHandler fluidCap(@Nullable Direction side) { return steamHandler; }

    /** Accepte uniquement la vapeur propre. */
    private final IFluidHandler steamHandler = new BaseFluidHandler() {
        @Override
        protected NRTank[] tanks() { return new NRTank[] {steam}; }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            if (resource == null || resource.getFluid() != ModFluids.CLEAN_STEAM) return 0;
            int n = steam.fill(resource, doFill);
            if (doFill && n > 0 && sendingReactor != null && getLevel() != null) {
                feeder = sendingReactor;
                feederTick = getLevel().getGameTime();
            }
            return n;
        }

        @Override
        public FluidStack drain(FluidStack resource, boolean doDrain) {
            return null;
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            return null;
        }
    };

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("steam", steam.writeToNBT(reg, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        steam.readFromNBT(reg, tag.getCompound("steam"));
    }
}
