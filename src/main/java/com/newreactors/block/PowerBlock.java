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
import com.newreactors.gui.GuiHandler;

/** Alternateur (avec bobine) ou sous-station. Le rôle détermine le rendement et les voisins acceptés. */
public class PowerBlock extends NRTileBlock {

    public enum Role { ALTERNATOR, SUBSTATION }

    private final Role role;
    private final PowerChain.Coil coil;

    public PowerBlock(Role role, PowerChain.Coil coil) {
        super(NRBlock.metal(4.0f, 20.0f), () -> ModBlockEntities.POWER, true);
        this.role = role;
        this.coil = coil;
    }

    public Role getRole() { return role; }
    public PowerChain.Coil getCoil() { return coil; }
    @Override
    protected boolean activate(BlockState state, Level w, BlockPos pos, Player p, InteractionHand hand,
                               ItemStack held, Direction side) {
        if (!held.isEmpty() || p.isShiftKeyDown()) return false;
        if (!w.isClientSide && w.getBlockEntity(pos) instanceof PowerTile) GuiHandler.open(p, GuiHandler.POWER, pos);
        return true;
    }
}
