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
 * Alternateur / sous-station. Reçoit le RF (tampon d'un tick), applique le rendement, pousse vers :
 * - alternateur -> sous-station uniquement ;
 * - sous-station -> réseau (voisins énergie qui ne sont pas des alternateurs/sous-stations).
 */
public class PowerTile extends NRTile implements com.newreactors.gui.InfoTile {

    public PowerTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWER, pos, state);
    }

    /** Débit max traité par tick (RF/t). */
    public static final int MAX_THROUGHPUT = 20_000_000;

    private int pending;
    /** Dernier tick traité : RF reçus et RF réellement transmis (GUI). */
    private int lastIn, lastOut;

    private final IEnergyStorage input = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int accept = Math.min(Math.max(0, maxReceive), MAX_THROUGHPUT - pending);
            if (!simulate) pending += accept;
            return accept;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0; // pas de sortie par extraction : on pousse
        }

        @Override
        public int getEnergyStored() { return pending; }

        @Override
        public int getMaxEnergyStored() { return MAX_THROUGHPUT; }

        @Override
        public boolean canExtract() { return false; }

        @Override
        public boolean canReceive() { return true; }
    };

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide) return;
        PowerBlock block = block();
        if (block == null) return;

        int out = block.getRole() == PowerBlock.Role.ALTERNATOR
                ? PowerChain.alternatorOutput(pending, block.getCoil())
                : PowerChain.substationOutput(pending);
        lastIn = pending;
        pending = 0;
        lastOut = out > 0 ? out - push(w, out, block.getRole()) : 0;
    }

    /** Pousse {@code rf} aux voisins autorisés ; renvoie le reste non transmis. */
    private int push(Level w, int rf, PowerBlock.Role role) {
        int remaining = rf;
        for (Direction f : Direction.values()) {
            if (remaining <= 0) break;
            BlockEntity te = w.getBlockEntity(getBlockPos().relative(f));
            // alternateur -> sous-station (collée ou par ligne HT) ; sous-station -> réseau BT, batteries, machines
            if (!EnergyRoute.canFeed(node(role), EnergyNodes.classify(te))) continue;
            IEnergyStorage target = Caps.energy(te.getLevel(), te.getBlockPos(), f.getOpposite());
            if (target != null) remaining -= target.receiveEnergy(remaining, false);
        }
        return remaining;
    }

    @Override
    public int[] guiValues() {
        PowerBlock b = block();
        boolean alt = b == null || b.getRole() == PowerBlock.Role.ALTERNATOR;
        return new int[] {alt ? 0 : 1, b == null || b.getCoil() == null ? 0 : b.getCoil().ordinal(), lastIn, lastOut};
    }

    private PowerBlock block() {
        return getBlockState().getBlock() instanceof PowerBlock b ? b : null;
    }

    /** Face sans entrée : les câbles s'y connectent (pour recevoir), mais ne peuvent rien y injecter. */
    private final IEnergyStorage closed = new IEnergyStorage() {
        @Override public int receiveEnergy(int maxReceive, boolean simulate) { return 0; }
        @Override public int extractEnergy(int maxExtract, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return 0; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return false; }
    };

    private static EnergyRoute.Node node(PowerBlock.Role role) {
        return role == PowerBlock.Role.ALTERNATOR ? EnergyRoute.Node.ALTERNATOR : EnergyRoute.Node.SUBSTATION;
    }

    /**
     * Entrée autorisée seulement depuis le maillon précédent : turbine ou arbre pour l'alternateur,
     * alternateur ou ligne HT pour la sous-station.
     */
    private boolean acceptsFrom(Direction facing) {
        if (facing == null || getLevel() == null) return true;
        PowerBlock self = block();
        if (self == null) return false;
        BlockEntity n = getLevel().getBlockEntity(getBlockPos().relative(facing));
        return EnergyRoute.canFeed(EnergyNodes.classify(n), node(self.getRole()));
    }

    @Override
    public IEnergyStorage energyCap(@Nullable Direction facing) { return (acceptsFrom(facing) ? input : closed); }

}
