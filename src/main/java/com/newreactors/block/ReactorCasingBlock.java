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
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Casing de réacteur. Formé, il prend la texture de sa position dans la coque : coin, arête (selon l'axe)
 * ou face. La coque dessine ainsi un cadre sur les arêtes, quelle que soit la taille du réacteur.
 */
public class ReactorCasingBlock extends FormedBlock {

    public enum Part implements StringRepresentable {
        FACE, CORNER, FRAME_X, FRAME_Y, FRAME_Z;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);

    public ReactorCasingBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FORMED, Form.NONE).setValue(PART, Part.FACE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FORMED, PART);
    }

    /** Partie de la coque d'après la position dans la boîte [min, max] (bornes incluses). */
    public static Part partAt(int x, int y, int z, int x0, int y0, int z0, int x1, int y1, int z1) {
        boolean bx = x == x0 || x == x1, by = y == y0 || y == y1, bz = z == z0 || z == z1;
        int n = (bx ? 1 : 0) + (by ? 1 : 0) + (bz ? 1 : 0);
        if (n >= 3) return Part.CORNER;
        if (n == 2) return !bx ? Part.FRAME_X : !by ? Part.FRAME_Y : Part.FRAME_Z;
        return Part.FACE;
    }
}
