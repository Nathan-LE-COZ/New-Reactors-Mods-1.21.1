package com.newreactors.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * BlockEntity de base : tick des deux côtés (ancien ITickable), capabilities via {@link CapHolder},
 * synchro client optionnelle ({@link #syncTag}).
 */
public abstract class NRTile extends BlockEntity implements CapHolder {

    protected NRTile(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    /** Appelé à chaque tick, client et serveur, si le bloc le demande. */
    public void tick() {}

    public void markDirty() { setChanged(); }

    /** Données envoyées au client (chunk + {@link #sync}) ; null = aucune synchro. */
    protected CompoundTag syncTag(HolderLookup.Provider reg) { return null; }

    /** Réception côté client de {@link #syncTag}. */
    protected void readSync(CompoundTag tag, HolderLookup.Provider reg) {}

    /** Renvoie {@link #syncTag} aux clients qui voient le bloc. */
    public void sync() {
        if (level != null && !level.isClientSide) {
            BlockState s = getBlockState();
            level.sendBlockUpdated(worldPosition, s, s, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag t = syncTag(reg);
        return t != null ? t : super.getUpdateTag(reg);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider reg) {
        readSync(tag, reg);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, ClientboundBlockEntityDataPacket pkt, HolderLookup.Provider reg) {
        readSync(pkt.getTag(), reg);
    }
}
