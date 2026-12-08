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
import com.newreactors.sim.chem.Tier;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

/** Bloc de machine : un bloc par couple (type, palier). Le BlockEntity lit type/palier depuis ce bloc. */
public class MachineBlock extends NRTileBlock {

    /** Face avant (écran) tournée vers le joueur à la pose. Purement visuel : les faces E/S restent absolues. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Machine en marche : face avant allumée (variante _front_on). */
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private final MachineType type;
    private final Tier tier;

    public MachineBlock(MachineType type, Tier tier) {
        // four de frittage allumé : éclaire comme un four vanilla
        super(NRBlock.metal(3.5f, 17.0f).lightLevel(s -> type == MachineType.SINTER && s.getValue(ACTIVE) ? 13 : 0),
                () -> ModBlockEntities.MACHINE, true);
        this.type = type;
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, ACTIVE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    /** Change uniquement l'état visuel : le BlockEntity est conservé (même bloc). */
    public static void setActive(Level world, BlockPos pos, boolean active) {
        BlockState s = world.getBlockState(pos);
        if (s.getBlock() instanceof MachineBlock && s.getValue(ACTIVE) != active) {
            world.setBlock(pos, s.setValue(ACTIVE, active), 3);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    public MachineType getMachineType() { return type; }
    public Tier getTier() { return tier; }

    @Override
    protected boolean activate(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand,
                               ItemStack held, Direction side) {
        if (player.isShiftKeyDown()) return false; // permet de poser un bloc contre la machine
        if (BucketHelper.interact(world, pos, player, hand, held, side)) return true;
        if (!world.isClientSide) GuiHandler.open(player, GuiHandler.MACHINE, pos);
        return true;
    }

    /** Lâche l'inventaire avant de retirer le BlockEntity. */
    @Override
    protected void onBroken(Level world, BlockPos pos, BlockEntity te) {
        if (te instanceof MachineTile m) m.dropContents(world, pos);
    }
}
