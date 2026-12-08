package com.newreactors.gui;

import com.newreactors.block.FuelPortHandler;
import com.newreactors.block.ReactorPortBlock;
import com.newreactors.block.ReactorPortTile;
import com.newreactors.block.ReactorTile;
import com.newreactors.init.ModItems;
import com.newreactors.init.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

import javax.annotation.Nullable;

/**
 * Ports combustible (entrée / sortie) : les 8 emplacements du contrôleur relié (neufs seulement à l'insertion),
 * état du réacteur, inventaire du joueur.
 */
public class ContainerFuelPort extends NRMenu {

    public static final int SLOTS = 8, INV_TOP = 84;
    /** Coin haut gauche de l'objet, 2 rangées de 4. */
    public static int slotX(int i) { return 11 + 18 * (i % 4); }
    public static int slotY(int i) { return 26 + 18 * (i / 4); }
    private static final int PROP_LINKED = 0, PROP_TIER = 1, PROP_RUNNING = 2, PROP_HEAT10 = 3;

    @Nullable private final ReactorPortTile tile;
    private final boolean output;

    public ContainerFuelPort(int id, Inventory inv, BlockPos pos, @Nullable ReactorPortTile tile) {
        super(ModMenus.FUEL_PORT, id, pos, tile, 4, 8.0);
        this.tile = tile;
        this.output = tile != null && tile.getKind() == ReactorPortBlock.Kind.FUEL_OUT;
        // client : stockage local synchronisé (le lien port → contrôleur n'existe que côté serveur)
        IItemHandler h = inv.player.level().isClientSide || tile == null ? new ItemStackHandler(SLOTS) : tile.getGuiHandler();
        for (int i = 0; i < SLOTS; i++) {
            addSlot(new SlotItemHandler(h, i, slotX(i), slotY(i)) {
                @Override public boolean mayPlace(ItemStack stack) { return FuelPortHandler.isFresh(stack); }
            });
        }
        addPlayerInventory(inv, INV_TOP);
    }

    public boolean isOutput() { return output; }

    @Override
    protected void collect(int[] v) {
        ReactorTile r = tile.reactor();
        v[PROP_LINKED] = r != null ? 1 : 0;
        v[PROP_TIER] = r == null ? 0 : r.getTier().ordinal();
        v[PROP_RUNNING] = r != null && r.getLastOutput() > 0 ? 1 : 0;
        v[PROP_HEAT10] = r == null ? 0 : (int) Math.round(r.getThermal().getHeat() * 10);
    }

    public boolean isLinked() { return get(PROP_LINKED) != 0; }
    public int getTier() { return get(PROP_TIER); }
    public boolean isRunning() { return get(PROP_RUNNING) != 0; }
    public int getHeat10() { return get(PROP_HEAT10); }

    /** Nombre d'objets dans les emplacements du contrôleur répondant au filtre (0 neufs, 1 usés, 2 corium). */
    public int count(int what) {
        int n = 0;
        for (int i = 0; i < SLOTS; i++) {
            ItemStack s = slots.get(i).getItem();
            if (s.isEmpty()) continue;
            boolean corium = s.getItem() == ModItems.CORIUM;
            boolean ok = what == 0 ? FuelPortHandler.isFresh(s) : what == 2 ? corium : FuelPortHandler.isWaste(s) && !corium;
            if (ok) n += s.getCount();
        }
        return n;
    }

    @Override
    public boolean stillValid(Player player) {
        return super.stillValid(player) && tile.reactor() != null;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < SLOTS) {
            ItemStack moving = copy.copy();
            if (!moveItemStackTo(moving, SLOTS, slots.size(), true)) return ItemStack.EMPTY;
            slot.remove(copy.getCount() - moving.getCount());
            return ItemStack.EMPTY;
        }
        if (!FuelPortHandler.isFresh(stack) || !moveItemStackTo(stack, 0, SLOTS, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }
}
