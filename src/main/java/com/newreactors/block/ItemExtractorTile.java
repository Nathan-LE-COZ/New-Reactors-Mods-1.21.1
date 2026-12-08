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
 * Extracteur : toutes les {@link #PERIOD} ticks, tire jusqu'à {@link #BATCH} objets d'un emplacement de l'inventaire
 * avant qui passent le filtre (9 fantômes, liste blanche ou noire ; objet + métadonnée, NBT ignoré) et les pousse
 * par l'arrière. Filtre vide en liste noire = tout passe.
 */
public class ItemExtractorTile extends NRTile {

    public ItemExtractorTile(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ITEM_EXTRACTOR, pos, state);
    }

    public static final int PERIOD = 10, BATCH = 8, FILTER_SLOTS = 9;

    private final ItemStackHandler filter = new ItemStackHandler(FILTER_SLOTS) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private boolean whitelist;
    private int lastMoved;

    public ItemStackHandler getFilter() { return filter; }
    public boolean isWhitelist() { return whitelist; }
    public void toggleWhitelist() { whitelist = !whitelist; setChanged(); }
    /** Objets déplacés au dernier passage. */
    public int getLastMoved() { return lastMoved; }

    public Direction front() {
        BlockState s = getBlockState();
        return s.getBlock() instanceof ItemExtractorBlock ? s.getValue(ItemExtractorBlock.FACING) : Direction.NORTH;
    }

    public boolean passes(ItemStack s) {
        if (s.isEmpty()) return false;
        boolean listed = false;
        for (int i = 0; i < FILTER_SLOTS; i++) {
            ItemStack f = filter.getStackInSlot(i);
            if (!f.isEmpty() && ItemStack.isSameItem(f, s)) {
                listed = true;
                break;
            }
        }
        return whitelist == listed;
    }

    private IItemHandler handler(Direction dir) {
        BlockPos n = getBlockPos().relative(dir);
        BlockEntity te = getLevel().getBlockEntity(n);
        if (te == null || te instanceof ItemExtractorTile) return null;
        return Caps.items(getLevel(), n, dir.getOpposite());
    }

    @Override
    public void tick() {
        Level w = getLevel();
        if (w == null || w.isClientSide || w.getGameTime() % PERIOD != 0) return;
        if (w.hasNeighborSignal(getBlockPos())) { lastMoved = 0; return; }   // signal redstone = pause
        Direction front = front();
        IItemHandler src = handler(front), dst = handler(front.getOpposite());
        int moved = 0;
        if (src != null && dst != null) {
            for (int i = 0; i < src.getSlots() && moved == 0; i++) {
                ItemStack peek = src.extractItem(i, BATCH, true);
                if (peek.isEmpty() || !passes(peek)) continue;
                ItemStack rest = ItemHandlerHelper.insertItem(dst, peek, true);
                int n = peek.getCount() - rest.getCount();
                if (n <= 0) continue;
                ItemStack taken = src.extractItem(i, n, false);
                if (taken.isEmpty()) continue;
                ItemStack back = ItemHandlerHelper.insertItem(dst, taken, false);
                moved = taken.getCount() - back.getCount();
                if (!back.isEmpty()) ItemHandlerHelper.insertItem(src, back, false);   // rendu si la cible a changé d'avis
            }
        }
        lastMoved = moved;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("filter", filter.serializeNBT(reg));
        tag.putBoolean("whitelist", whitelist);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        filter.deserializeNBT(reg, tag.getCompound("filter"));
        whitelist = tag.getBoolean("whitelist");
    }
}
