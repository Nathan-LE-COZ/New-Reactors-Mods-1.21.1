package com.newreactors.gui;

import com.newreactors.block.CoreCatcherTile;
import com.newreactors.block.ReactorTile;
import com.newreactors.init.ModMenus;
import com.newreactors.sim.reactor.ReactorAuxRules;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nullable;

/** Core catcher : 4 slots de corium (retrait seul, sous 30 % de chaleur), télémétrie du cœur au-dessus. */
public class ContainerCoreCatcher extends NRMenu {

    public static final int INV_TOP = 84;
    /** Slots 2×2 (coin haut gauche de l'objet). */
    public static final int[][] SLOTS = {{13, 29}, {31, 29}, {13, 47}, {31, 47}};
    private static final int PROP_HEAT10 = 0, PROP_TEMP = 1, PROP_CONTAINED = 2, PROP_EXTRACT = 3, PROP_LINKED = 4;

    @Nullable private final CoreCatcherTile tile;

    public ContainerCoreCatcher(int id, Inventory inv, BlockPos pos, @Nullable CoreCatcherTile tile) {
        super(ModMenus.CORE_CATCHER, id, pos, tile, 5, 8.0);
        this.tile = tile;
        boolean client = inv.player.level().isClientSide;
        // client : stockage local (les slots sont synchronisés) ; serveur : vue gardée du core catcher
        IItemHandler h = client || tile == null ? new ItemStackHandler(ReactorAuxRules.CATCHER_SLOTS) : tile.getGuardedHandler();
        for (int i = 0; i < ReactorAuxRules.CATCHER_SLOTS; i++) {
            addSlot(new SlotItemHandler(h, i, SLOTS[i][0], SLOTS[i][1]) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player p) {
                    return p.level().isClientSide ? canExtract() : tile != null && tile.canExtract();
                }
            });
        }
        addPlayerInventory(inv, INV_TOP);
    }

    @Override
    protected void collect(int[] v) {
        ReactorTile r = tile.reactor();
        v[PROP_HEAT10] = (int) Math.round(tile.reactorHeat() * 10);
        v[PROP_TEMP] = r == null ? 0 : (int) Math.round(r.getCoreTemperature());
        v[PROP_CONTAINED] = r != null && r.isContained() ? 1 : 0;
        v[PROP_EXTRACT] = tile.canExtract() ? 1 : 0;
        v[PROP_LINKED] = r != null ? 1 : 0;
    }

    public int getHeat10() { return get(PROP_HEAT10); }
    public int getTemp() { return get(PROP_TEMP); }
    public boolean isContained() { return get(PROP_CONTAINED) != 0; }
    public boolean canExtract() { return get(PROP_EXTRACT) != 0; }
    public boolean isLinked() { return get(PROP_LINKED) != 0; }

    public int coriumCount() {
        int n = 0;
        for (int i = 0; i < ReactorAuxRules.CATCHER_SLOTS; i++) n += slots.get(i).getItem().getCount();
        return n;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= ReactorAuxRules.CATCHER_SLOTS) return ItemStack.EMPTY;   // rien ne s'insère dans le core catcher
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack copy = slot.getItem().copy();
        ItemStack moving = copy.copy();
        if (!moveItemStackTo(moving, ReactorAuxRules.CATCHER_SLOTS, slots.size(), true)) return ItemStack.EMPTY;
        slot.remove(copy.getCount() - moving.getCount());   // retrait via le handler gardé
        return ItemStack.EMPTY;
    }
}
