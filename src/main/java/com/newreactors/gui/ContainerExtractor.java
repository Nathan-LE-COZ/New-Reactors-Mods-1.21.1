package com.newreactors.gui;

import com.newreactors.block.ItemExtractorTile;
import com.newreactors.init.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nullable;

/** Extracteur : 9 emplacements fantômes de filtre (copie de l'objet tenu, clic main vide = vider), mode liste. */
public class ContainerExtractor extends NRMenu {

    public static final int INV_TOP = 92, BTN_MODE = 0;
    public static int slotX(int i) { return 12 + 18 * (i % 3); }
    public static int slotY(int i) { return 24 + 18 * (i / 3); }
    private static final int PROP_WHITE = 0, PROP_MOVED = 1, PROP_FACE = 2;

    @Nullable private final ItemExtractorTile tile;
    private final ItemStackHandler filter;

    public ContainerExtractor(int id, Inventory inv, BlockPos pos, @Nullable ItemExtractorTile tile) {
        super(ModMenus.EXTRACTOR, id, pos, tile, 3, 8.0);
        this.tile = tile;
        this.filter = tile != null ? tile.getFilter() : new ItemStackHandler(ItemExtractorTile.FILTER_SLOTS);
        for (int i = 0; i < ItemExtractorTile.FILTER_SLOTS; i++) {
            addSlot(new SlotItemHandler(filter, i, slotX(i), slotY(i)) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player p) { return false; }
            });
        }
        addPlayerInventory(inv, INV_TOP);
    }

    /** Emplacement fantôme : copie (×1) de l'objet tenu, ou vidé si la main est vide. */
    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= 0 && slotId < ItemExtractorTile.FILTER_SLOTS) {
            ItemStack held = getCarried();
            filter.setStackInSlot(slotId, held.isEmpty() ? ItemStack.EMPTY : held.copyWithCount(1));
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return slot.index >= ItemExtractorTile.FILTER_SLOTS; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BTN_MODE && tile != null) { tile.toggleWhitelist(); return true; }
        return false;
    }

    @Override
    protected void collect(int[] v) {
        v[PROP_WHITE] = tile.isWhitelist() ? 1 : 0;
        v[PROP_MOVED] = tile.getLastMoved();
        v[PROP_FACE] = tile.front().get3DDataValue();
    }

    public boolean isWhitelist() { return get(PROP_WHITE) != 0; }
    public int getMoved() { return get(PROP_MOVED); }
    public int getFace() { return get(PROP_FACE); }

    /** Shift-clic depuis l'inventaire : ajoute l'objet au premier emplacement de filtre libre. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < ItemExtractorTile.FILTER_SLOTS) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack ghost = slot.getItem().copyWithCount(1);
        for (int i = 0; i < ItemExtractorTile.FILTER_SLOTS; i++) {
            ItemStack f = filter.getStackInSlot(i);
            if (!f.isEmpty() && ItemStack.isSameItem(f, ghost)) return ItemStack.EMPTY;
        }
        for (int i = 0; i < ItemExtractorTile.FILTER_SLOTS; i++) {
            if (filter.getStackInSlot(i).isEmpty()) { filter.setStackInSlot(i, ghost); break; }
        }
        return ItemStack.EMPTY;
    }
}
