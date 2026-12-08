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
import com.newreactors.sim.power.EnergyRoute.Node;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Conduit à connexions : tuyau (fluides, acier ou Nébrium), arbre de transmission, ligne HT, câble BT, câble d'objets.
 * Les connexions sont stockées dans l'état (recalculées à la pose et quand un voisin change) ;
 * le transport passe par {@link ConduitTile}.
 */
public class ConduitBlock extends NRTileBlock {

    public enum Kind {
        PIPE(null, 3), SHAFT(Node.SHAFT, 2), HV(Node.HV, 3), LV(Node.LV, 2), ITEM(null, 3), NEBRIUM_PIPE(null, 3);

        /** Rôle énergie (null pour le tuyau et le câble d'objets). */
        public final Node node;
        /** Demi-épaisseur du conduit en pixels (sur 16). */
        public final int radius;

        Kind(Node node, int radius) {
            this.node = node;
            this.radius = radius;
        }

        /** Tuyau (acier ou Nébrium). */
        public boolean isFluid() { return this == PIPE || this == NEBRIUM_PIPE; }

        /** Matière du tuyau pour les règles de transport ; null si ce n'est pas un tuyau. */
        public FluidTransport.Carrier carrier() {
            return this == PIPE ? FluidTransport.Carrier.STEEL
                    : this == NEBRIUM_PIPE ? FluidTransport.Carrier.NEBRIUM : null;
        }
    }

    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty EAST = BooleanProperty.create("east");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty DOWN = BooleanProperty.create("down");

    private final Kind kind;
    private final VoxelShape[] shapes = new VoxelShape[64];

    public ConduitBlock(Kind kind, float hardness) {
        super(NRBlock.metal(hardness, hardness * 3.0f).noOcclusion(), () -> ModBlockEntities.CONDUIT, false);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(SOUTH, false)
                .setValue(EAST, false).setValue(WEST, false).setValue(UP, false).setValue(DOWN, false));
        double r = kind.radius / 16.0, lo = 0.5 - r, hi = 0.5 + r;
        for (int m = 0; m < 64; m++) {
            VoxelShape s = Shapes.box(lo, lo, lo, hi, hi, hi);
            for (Direction f : Direction.values()) {
                if ((m & (1 << f.ordinal())) == 0) continue;
                double x0 = f == Direction.WEST ? 0 : lo, x1 = f == Direction.EAST ? 1 : hi;
                double y0 = f == Direction.DOWN ? 0 : lo, y1 = f == Direction.UP ? 1 : hi;
                double z0 = f == Direction.NORTH ? 0 : lo, z1 = f == Direction.SOUTH ? 1 : hi;
                s = Shapes.or(s, Shapes.box(x0, y0, z0, x1, y1, z1));
            }
            shapes[m] = s.optimize();
        }
    }

    public Kind getKind() { return kind; }

    public static BooleanProperty prop(Direction f) {
        switch (f) {
            case NORTH: return NORTH;
            case SOUTH: return SOUTH;
            case EAST: return EAST;
            case WEST: return WEST;
            case UP: return UP;
            default: return DOWN;
        }
    }

    /** Connexion vers {@code f} : même conduit, ou bloc compatible (capability fluide / objets / maillon d'énergie). */
    public boolean connects(BlockGetter g, BlockPos pos, Direction f) {
        BlockPos n = pos.relative(f);
        BlockState s = g.getBlockState(n);
        if (s.getBlock() instanceof ConduitBlock c) return c.kind == kind;
        BlockEntity te = g.getBlockEntity(n);
        if (te == null || !(g instanceof Level w)) return false;
        if (kind.isFluid()) return Caps.fluid(w, n, f.getOpposite()) != null;
        if (kind == Kind.ITEM && te instanceof ItemExtractorTile) {
            // le câble ne se raccorde qu'au manchon arrière de l'extracteur
            return s.getBlock() instanceof ItemExtractorBlock && s.getValue(ItemExtractorBlock.FACING) == f;
        }
        if (kind == Kind.ITEM) return Caps.items(w, n, f.getOpposite()) != null;
        Node other = EnergyNodes.classify(te);
        return other != null && (EnergyRoute.canFeed(other, kind.node) || EnergyRoute.canFeed(kind.node, other));
    }

    private BlockState withConnections(BlockState s, BlockGetter g, BlockPos pos) {
        for (Direction f : Direction.values()) s = s.setValue(prop(f), connects(g, pos, f));
        return s;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return withConnections(defaultBlockState(), ctx.getLevel(), ctx.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor l,
                                     BlockPos pos, BlockPos otherPos) {
        return state.setValue(prop(dir), connects(l, pos, dir));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter g, BlockPos pos, CollisionContext ctx) {
        int m = 0;
        for (Direction f : Direction.values()) if (state.getValue(prop(f))) m |= 1 << f.ordinal();
        return shapes[m];
    }

    /** Un BlockEntity voisin posé ou retiré (machine, batterie) : connexions et réseau recalculés. */
    @Override
    protected void neighborChanged(BlockState state, Level w, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        BlockState n = withConnections(state, w, pos);
        if (n != state) w.setBlock(pos, n, Block.UPDATE_CLIENTS);
        ConduitTile.invalidate(w);
    }

    @Override
    protected void onPlace(BlockState state, Level w, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, w, pos, old, moving);
        ConduitTile.invalidate(w);
    }

    @Override
    protected void onBroken(Level w, BlockPos pos, BlockEntity be) {
        ConduitTile.invalidate(w);
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.item.Item.TooltipContext ctx, List<Component> tooltip, TooltipFlag flag) {
        if (kind == Kind.PIPE) tooltip.add(Component.translatable("tooltip.newreactors.steel_no_nebrium"));
        if (kind == Kind.NEBRIUM_PIPE) tooltip.add(Component.translatable("tooltip.newreactors.nebrium_pipe"));
    }
}
