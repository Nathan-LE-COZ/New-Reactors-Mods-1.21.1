package com.newreactors.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * Bloc à BlockEntity. Interaction unifiée {@link #activate} (ancien onBlockActivated : held vide = main nue ;
 * false = laisse l'objet agir). {@link #onBroken} = ancien breakBlock (avant retrait du BlockEntity).
 */
public class NRTileBlock extends NRBlock implements EntityBlock {

    private final Supplier<BlockEntityType<?>> type;
    private final boolean ticking;

    public NRTileBlock(Properties props, Supplier<BlockEntityType<?>> type, boolean ticking) {
        super(props);
        this.type = type;
        this.ticking = ticking;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        BlockEntityType<?> t = type.get();
        return t == null ? null : t.create(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> t) {
        if (!ticking || t != type.get()) return null;
        return (l, p, s, be) -> ((NRTile) be).tick();
    }

    /** @return true si le clic est consommé. */
    protected boolean activate(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                               ItemStack held, Direction side) {
        return false;
    }

    /** Casse du bloc (pas un simple changement d'état) : contenu à lâcher, structure à défaire. */
    protected void onBroken(Level level, BlockPos pos, BlockEntity be) {}

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return activate(state, level, pos, player, hand, stack, hit.getDirection())
                ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return activate(state, level, pos, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY, hit.getDirection())
                ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be != null && !level.isClientSide) onBroken(level, pos, be);
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
