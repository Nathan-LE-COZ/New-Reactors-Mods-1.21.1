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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Extracteur d'objets : posé contre un inventaire (face avant = FACING, tournée vers lui), il en tire les objets
 * qui passent son filtre et les pousse par sa face arrière (câble d'objets, coffre…).
 * Clic main vide = GUI filtre ; clic avec la clé = tourner la face avant.
 * Modèle réduit : hotte contre l'inventaire, petit corps, manchon de la section du câble à l'arrière.
 */
public class ItemExtractorBlock extends NRTileBlock {

    public static final DirectionProperty FACING = BlockStateProperties.FACING;

    private static final VoxelShape X = Shapes.box(0, 2 / 16.0, 2 / 16.0, 1, 14 / 16.0, 14 / 16.0);
    private static final VoxelShape Y = Shapes.box(2 / 16.0, 0, 2 / 16.0, 14 / 16.0, 1, 14 / 16.0);
    private static final VoxelShape Z = Shapes.box(2 / 16.0, 2 / 16.0, 0, 14 / 16.0, 14 / 16.0, 1);

    public ItemExtractorBlock() {
        super(NRBlock.metal(2.5f, 7.5f).noOcclusion(), () -> ModBlockEntities.ITEM_EXTRACTOR, true);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    /** Face avant tournée vers le bloc contre lequel on le pose. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getClickedFace().getOpposite());
    }

    @Override
    protected boolean activate(BlockState state, Level w, BlockPos pos, Player p, InteractionHand hand,
                               ItemStack held, Direction side) {
        if (p.isShiftKeyDown()) return false;
        if (held.getItem() instanceof WrenchItem) {
            if (!w.isClientSide) {
                Direction next = Direction.from3DDataValue((state.getValue(FACING).get3DDataValue() + 1) % 6);
                w.setBlock(pos, state.setValue(FACING, next), 3);
            }
            return true;
        }
        if (!held.isEmpty()) return false;
        if (!w.isClientSide) GuiHandler.open(p, GuiHandler.EXTRACTOR, pos);
        return true;
    }

    @Override
    protected void onBroken(Level w, BlockPos pos, BlockEntity be) { ConduitTile.invalidate(w); }

    @Override
    protected void onPlace(BlockState state, Level w, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, w, pos, old, moving);
        ConduitTile.invalidate(w);
    }

    /** Hotte + corps + manchon (plein sur l'axe avant / arrière, 12×12 en travers). */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter g, BlockPos pos, CollisionContext ctx) {
        switch (state.getValue(FACING).getAxis()) {
            case X: return X;
            case Y: return Y;
            default: return Z;
        }
    }
}
