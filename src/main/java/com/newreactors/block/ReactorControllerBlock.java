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
import net.minecraft.core.registries.BuiltInRegistries;

/** Contrôleur du réacteur : valide le multiblock et fournit la sortie électrique. */
public class ReactorControllerBlock extends NRTileBlock {

    private final ReactorTier tier;

    public ReactorControllerBlock(ReactorTier tier) {
        super(NRBlock.metal(5.0f, 30.0f), () -> ModBlockEntities.REACTOR, true);
        this.tier = tier;
    }

    public ReactorTier getTier() { return tier; }

    @Override
    protected boolean activate(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand,
                               ItemStack held, Direction side) {
        if (player.isShiftKeyDown()) return false; // permet de poser un bloc contre la machine
        // Seau à la main : toutes les faces acceptent (la config des faces ne vaut que pour les tuyaux)
        if (!held.isEmpty() && "newreactors:boric_acid_bucket".equals(BuiltInRegistries.ITEM.getKey(held.getItem()).toString())
                && tier != ReactorTier.MK3) {
            if (!world.isClientSide) player.sendSystemMessage(Component.translatable("msg.newreactors.boron_mk3_only"));
            return true;
        }
        if (BucketHelper.interact(world, pos, player, hand, held, null)) return true;
        if (!world.isClientSide) GuiHandler.open(player, GuiHandler.REACTOR, pos);
        return true;
    }

    /** Lâche l'inventaire et défait la coque avant de retirer le BlockEntity. */
    @Override
    protected void onBroken(Level world, BlockPos pos, BlockEntity te) {
        if (te instanceof ReactorTile r) {
            r.dropContents(world, pos);
            r.unformAll(world);
        }
    }
}
