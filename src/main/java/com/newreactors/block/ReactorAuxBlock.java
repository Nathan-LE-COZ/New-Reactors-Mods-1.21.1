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
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.function.Supplier;

/**
 * Équipement du réacteur (séparateur de vapeur, pressuriseur, core catcher) : clic main vide = sa GUI.
 * Séparateur et pressuriseur : GUI d'information lue sur le contrôleur voisin.
 * Core catcher : GUI propre (corium stocké), ouverte sur sa position.
 */
public class ReactorAuxBlock extends NRTileBlock {

    private final int guiId;
    /** Vrai si la GUI s'ouvre sur ce bloc (il porte son propre BlockEntity), faux = sur le contrôleur voisin. */
    private final boolean ownGui;

    /**
     * @param guiId GuiHandler.PRESSURIZER, SEPARATOR ou CORE_CATCHER
     * @param tile  BlockEntity du bloc (pressuriseur : énergie, core catcher : corium), null = aucun
     */
    public ReactorAuxBlock(float hardness, int guiId, Supplier<BlockEntityType<?>> tile, boolean ownGui) {
        super(NRBlock.metal(hardness, hardness * 3.0f), tile, false);
        this.guiId = guiId;
        this.ownGui = ownGui;
    }

    @Override
    protected boolean activate(BlockState state, Level w, BlockPos pos, Player p, InteractionHand hand,
                               ItemStack held, Direction side) {
        if (!held.isEmpty() || p.isShiftKeyDown()) return false;
        if (w.isClientSide) return true;
        if (ownGui) {
            GuiHandler.open(p, guiId, pos);
            return true;
        }
        BlockPos controller = null;
        for (Direction f : Direction.values()) {
            BlockEntity te = w.getBlockEntity(pos.relative(f));
            if (te instanceof ReactorTile) { controller = te.getBlockPos(); break; }
        }
        if (controller == null) {
            p.sendSystemMessage(Component.translatable("msg.newreactors.aux_unlinked"));
        } else {
            GuiHandler.open(p, guiId, controller);
        }
        return true;
    }

    /** Core catcher : le corium stocké est lâché à la casse. */
    @Override
    protected void onBroken(Level world, BlockPos pos, BlockEntity te) {
        if (te instanceof CoreCatcherTile c) c.dropContents();
    }
}
