package com.newreactors.gui;

import com.newreactors.block.MachineTile;
import com.newreactors.init.ModMenus;
import com.newreactors.sim.chem.MachineType;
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
 * Menu d'une machine : slot 0 entrée, slots 1..3 sorties (non alimentables).
 * Positions issues de GuiLayouts (charte GUI) : les slots inutilisés par la machine sont placés hors écran.
 */
public class ContainerMachine extends NRMenu {

    public static final int PROP_PROGRESS = 0, PROP_ENERGY = 1, PROP_ENERGY_MAX = 2,
            PROP_TANK_IN = 3, PROP_TANK_OUT = 4, PROP_TANK_TAILS = 5,
            PROP_FACE_IN = 6, PROP_FACE_OUT = 7,
            PROP_STATUS = 8, PROP_REMAINING = 9, PROP_FLUID_IN = 10, PROP_FLUID_OUT = 11, PROP_FLUID_TAILS = 12;
    public static final int BTN_FACE_IN = 0, BTN_FACE_OUT = 1;
    private static final int COUNT = 13;
    private static final int PROGRESS_SCALE = 10000;

    @Nullable private final MachineTile tile;
    private final MachineType type;
    private final GuiLayouts.Machine layout;

    public ContainerMachine(int id, Inventory inv, BlockPos pos, @Nullable MachineTile tile) {
        super(ModMenus.MACHINE, id, pos, tile, COUNT, 8.0);
        this.tile = tile;
        this.type = tile != null ? tile.getMachineType() : MachineType.CRUSHER;
        this.layout = GuiLayouts.machine(type.id);
        IItemHandler items = tile != null ? tile.getItemHandler() : new ItemStackHandler(4);
        int[][] s = layout.slots;
        addSlot(new SlotItemHandler(items, 0, s[0][0], s[0][1]));
        // sorties 1..3 : on n'insère pas à la main
        for (int i = 1; i <= 3; i++) {
            addSlot(new SlotItemHandler(items, i, s[i][0], s[i][1]) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
            });
        }
        addPlayerInventory(inv, "purex".equals(type.id) ? GuiLayouts.P_INV_TOP : GuiLayouts.INV_TOP);
        for (int k : new int[] {PROP_FACE_IN, PROP_FACE_OUT, PROP_REMAINING, PROP_FLUID_IN, PROP_FLUID_OUT, PROP_FLUID_TAILS}) init(k, -1);
    }

    @Override
    protected void collect(int[] v) {
        MachineTile t = tile;
        v[PROP_PROGRESS] = (int) Math.round(t.getProgressFraction() * PROGRESS_SCALE);
        v[PROP_ENERGY] = t.getEnergyStored(); // MK3 : 250 000 RF
        v[PROP_ENERGY_MAX] = t.getEnergyCapacity();
        v[PROP_TANK_IN] = t.getTankInAmount();
        v[PROP_TANK_OUT] = t.getTankOutAmount();
        v[PROP_TANK_TAILS] = t.getTankTailsAmount();
        v[PROP_FACE_IN] = t.getFaceIn();
        v[PROP_FACE_OUT] = t.getFaceOut();
        v[PROP_STATUS] = t.getStatus().ordinal();
        v[PROP_REMAINING] = t.getRemainingTicks();
        v[PROP_FLUID_IN] = t.getTankFluidId(0);
        v[PROP_FLUID_OUT] = t.getTankFluidId(1);
        v[PROP_FLUID_TAILS] = t.getTankFluidId(2);
    }

    @Nullable public MachineTile getTile() { return tile; }
    public MachineType getMachineType() { return type; }
    public GuiLayouts.Machine getLayout() { return layout; }
    public double getProgressFraction() { return get(PROP_PROGRESS) / (double) PROGRESS_SCALE; }
    public int getEnergy() { return get(PROP_ENERGY); }
    public int getEnergyMax() { return get(PROP_ENERGY_MAX); }
    public int getTankIn() { return get(PROP_TANK_IN); }
    public int getTankOut() { return get(PROP_TANK_OUT); }
    public int getTankTails() { return get(PROP_TANK_TAILS); }
    public int getFaceIn() { return get(PROP_FACE_IN); }
    public int getFaceOut() { return get(PROP_FACE_OUT); }
    public int getStatusOrdinal() { return get(PROP_STATUS); }
    /** Ticks restants du cycle, -1 si aucun. */
    public int getRemainingTicks() { return get(PROP_REMAINING); }
    /** Quantité (mB) d'une source de jauge GuiLayouts.SRC_*. */
    public int getTankAmount(int src) {
        return src == GuiLayouts.SRC_IN ? getTankIn() : src == GuiLayouts.SRC_OUT ? getTankOut() : getTankTails();
    }
    /** Id de registre du fluide d'une source de jauge, -1 si vide. */
    public int getFluidId(int src) {
        return get(src == GuiLayouts.SRC_IN ? PROP_FLUID_IN : src == GuiLayouts.SRC_OUT ? PROP_FLUID_OUT : PROP_FLUID_TAILS);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (tile != null && (id == BTN_FACE_IN || id == BTN_FACE_OUT)) { tile.handleButton(id); return true; }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (index < 4) {
            if (!moveItemStackTo(stack, 4, slots.size(), true)) return ItemStack.EMPTY;
        } else if (layout.slots[0][0] == GuiLayouts.HIDDEN || !moveItemStackTo(stack, 0, 1, false)) {
            return ItemStack.EMPTY; // machine sans slot d'entrée visible (centrifugeuse) : pas de transfert
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }
}
