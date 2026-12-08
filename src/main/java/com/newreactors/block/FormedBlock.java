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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import java.util.function.Supplier;

/**
 * Bloc de coque à texture normale, ou « formée » selon le palier du réacteur quand le contrôleur a validé
 * la structure (propriété FORMED : none / mk1 / mk2 / mk3, posée et retirée par {@link ReactorTile}).
 * Le bloc ramassé redevient un bloc normal (loot table : le bloc seul).
 */
public class FormedBlock extends NRTileBlock {

    public enum Form implements StringRepresentable {
        NONE, MK1, MK2, MK3;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

        public static Form of(ReactorTier t) {
            switch (t) {
                case MK2: return MK2;
                case MK3: return MK3;
                default: return MK1;
            }
        }
    }

    public static final EnumProperty<Form> FORMED = EnumProperty.create("formed", Form.class);

    public FormedBlock(Properties props, Supplier<BlockEntityType<?>> tile, boolean ticking) {
        super(props, tile, ticking);
        registerDefaultState(stateDefinition.any().setValue(FORMED, Form.NONE));
    }

    public FormedBlock(Properties props) {
        this(props, () -> null, false);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FORMED);
    }
}
