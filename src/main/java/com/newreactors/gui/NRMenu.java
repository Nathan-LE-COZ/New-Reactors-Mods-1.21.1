package com.newreactors.gui;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;

/**
 * Menu de base. Valeurs entières synchronisées serveur → client en deux moitiés de 16 bits
 * (le paquet de propriété de fenêtre transporte un short), cf. {@link IntSync}.
 * Côté serveur, {@link #collect} remplit les valeurs avant chaque envoi.
 */
public abstract class NRMenu extends AbstractContainerMenu {

    protected final BlockPos pos;
    @Nullable protected final BlockEntity be;
    private final int[] values;
    private final double range2;

    protected NRMenu(MenuType<?> type, int id, BlockPos pos, @Nullable BlockEntity be, int count, double range) {
        super(type, id);
        this.pos = pos;
        this.be = be;
        this.values = new int[count];
        this.range2 = range * range;
        for (int i = 0; i < count; i++) {
            final int k = i;
            addDataSlot(new DataSlot() {
                @Override public int get() { return values[k] & 0xFFFF; }
                @Override public void set(int v) { values[k] = IntSync.receive(values[k], 0, v); }
            });
            addDataSlot(new DataSlot() {
                @Override public int get() { return (values[k] >>> 16) & 0xFFFF; }
                @Override public void set(int v) { values[k] = IntSync.receive(values[k], 1, v); }
            });
        }
    }

    /** Serveur : valeurs à envoyer (index = PROP_*). */
    protected abstract void collect(int[] v);

    /** Valeur synchronisée (client) ou dernière calculée (serveur). */
    public int get(int i) { return i >= 0 && i < values.length ? values[i] : 0; }

    /** Valeur initiale côté client avant la première synchro. */
    protected void init(int i, int v) { values[i] = v; }

    @Override
    public void broadcastChanges() {
        if (be != null && be.getLevel() != null && !be.getLevel().isClientSide) collect(values);
        super.broadcastChanges();
    }

    @Override
    public void broadcastFullState() {
        if (be != null && be.getLevel() != null && !be.getLevel().isClientSide) collect(values);
        super.broadcastFullState();
    }

    @Override
    public boolean stillValid(Player player) {
        return be != null && !be.isRemoved() && be.getLevel() != null && be.getLevel().getBlockEntity(pos) == be
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= range2;
    }

    protected void addPlayerInventory(Inventory inv, int top) {
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++)
                addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, top + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, top + 58));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
