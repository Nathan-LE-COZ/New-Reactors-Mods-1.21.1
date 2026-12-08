package com.newreactors.block;

import com.newreactors.sim.power.EnergyRoute.Node;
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

/** Rôle énergie d'un BlockEntity (cf. {@link com.newreactors.sim.power.EnergyRoute}). */
public final class EnergyNodes {

    private EnergyNodes() {}

    /** null si le bloc ne participe pas à l'énergie. */
    public static Node classify(BlockEntity te) {
        if (te == null) return null;
        if (te instanceof TurbineTile) return Node.TURBINE;
        if (te instanceof BatteryTile) return Node.BATTERY;
        if (te instanceof ReactorPortTile) {
            // port électrique de la cuve : joue le rôle d'alternateur ; les autres ports ne sont pas des nœuds énergie
            return ((ReactorPortTile) te).getKind() == ReactorPortBlock.Kind.POWER ? Node.ALTERNATOR : null;
        }
        if (te instanceof ConduitTile) {
            ConduitBlock.Kind k = ((ConduitTile) te).getKind();
            return k == null ? null : k.node;
        }
        if (te instanceof PowerTile) {
            Block b = te.getBlockState().getBlock();
            if (!(b instanceof PowerBlock)) return null;
            return ((PowerBlock) b).getRole() == PowerBlock.Role.ALTERNATOR ? Node.ALTERNATOR : Node.SUBSTATION;
        }
        if (te.getLevel() != null && Caps.energy(te.getLevel(), te.getBlockPos(), null) != null) return Node.CONSUMER;
        return null;
    }
}
