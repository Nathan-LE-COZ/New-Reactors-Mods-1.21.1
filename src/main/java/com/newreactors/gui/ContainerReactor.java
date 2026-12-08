package com.newreactors.gui;

import com.newreactors.block.ReactorTile;
import com.newreactors.core.FuelItem;
import com.newreactors.init.ModMenus;
import com.newreactors.sim.material.MaterialData;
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
 * Menu du contrôleur. Synchronisation via propriétés entières (heat×100, rods×100, ...).
 * Boutons : clickMenuButton(id) côté serveur — 0 SCRAM, 1 réarmer, 2 barres −10 %, 3 barres +10 %…
 */
public class ContainerReactor extends NRMenu {

    public static final int PROP_HEAT = 0, PROP_RODS = 1, PROP_SCRAM = 2, PROP_OUTPUT = 3, PROP_VALID = 4, PROP_ALERT = 5;
    public static final int PROP_FACE_COOLANT = 6, PROP_FACE_BORON = 7, PROP_FACE_STEAM = 8, PROP_BORON = 9;
    public static final int BTN_SCRAM = 0, BTN_RESET = 1, BTN_RODS_DOWN = 2, BTN_RODS_UP = 3;
    public static final int BTN_FACE_COOLANT = 4, BTN_FACE_BORON = 5, BTN_FACE_STEAM = 6;
    public static final int BTN_RUN = 7, BTN_PRIMARY = 8, BTN_SECONDARY = 9, BTN_PRESSURIZER = 10;
    /** Télémétrie : entiers mis à l'échelle (k_eff ×1000, MWth ×100, °C ×10, bar ×10, pureté ×10000, % ×100, GWj/t ×100, mSv/h ×10). */
    public static final int PROP_FLAGS = 10, PROP_KEFF = 11, PROP_MWTH = 12, PROP_TEMP = 13, PROP_PRESSURE = 14,
            PROP_PURITY = 15, PROP_ENRICH = 16, PROP_BURNUP = 17, PROP_DOSE = 18,
            PROP_COOLANT = 19, PROP_STEAM = 20, PROP_STEAM_CAP = 21;
    /** Nébrium (MK3) : enrichi et appauvri en mB, boost ×100, port Nébrium présent (0/1). */
    public static final int PROP_NEB_ENR = 22, PROP_NEB_DEP = 23, PROP_BOOST = 24, PROP_NEB_PORT = 25;
    private static final int COUNT = 26;

    @Nullable private final ReactorTile tile;
    private final int slotsCount;

    public ContainerReactor(int id, Inventory inv, BlockPos pos, @Nullable ReactorTile tile) {
        super(ModMenus.REACTOR, id, pos, tile, COUNT, 32.0); // 32 blocs : GUI ouvert aussi depuis un port
        this.tile = tile;
        IItemHandler fuel = tile != null ? tile.getFuelHandler() : new ItemStackHandler(8);
        this.slotsCount = fuel.getSlots();
        for (int i = 0; i < slotsCount; i++) {
            addSlot(new SlotItemHandler(fuel, i, GuiLayouts.R_FUEL_X + 18 * i, GuiLayouts.R_FUEL_Y));
        }
        addPlayerInventory(inv, GuiLayouts.R_INV_TOP);
        init(PROP_FACE_COOLANT, -1);
        init(PROP_FACE_BORON, -1);
        init(PROP_FACE_STEAM, -1);
        init(PROP_STEAM_CAP, 1);
        init(PROP_BOOST, 100);
        init(PROP_FLAGS, -1);
        init(PROP_PURITY, -1);
        init(PROP_ENRICH, -1);
        init(PROP_BURNUP, -1);
    }

    @Override
    protected void collect(int[] v) {
        ReactorTile t = tile;
        v[PROP_HEAT] = (int) Math.round(t.getThermal().getHeat() * 100);
        v[PROP_RODS] = (int) Math.round(t.getThermal().getRodInsertion() * 100);
        v[PROP_SCRAM] = t.getThermal().isScrammed() ? 1 : 0;
        v[PROP_OUTPUT] = t.getLastOutput(); // MK3 : jusqu'à 10 M RF/t
        v[PROP_VALID] = t.isValid() ? 1 : 0;
        v[PROP_ALERT] = t.getThermal().alert().ordinal();
        v[PROP_FACE_COOLANT] = t.getFaceCoolant();
        v[PROP_FACE_BORON] = t.getFaceBoron();
        v[PROP_FACE_STEAM] = t.getFaceSteam();
        v[PROP_BORON] = t.getBoronMb();
        v[PROP_FLAGS] = t.getControlFlags();
        v[PROP_KEFF] = (int) Math.round(t.getKEff() * 1000);
        v[PROP_MWTH] = (int) Math.round(t.getThermalMw() * 100);
        v[PROP_TEMP] = (int) Math.round(t.getCoreTemperature() * 10);
        v[PROP_PRESSURE] = (int) Math.round(t.getPressure() * 10);
        MaterialData d = t.getActiveFuelData();
        v[PROP_PURITY] = d == null ? -1 : (int) Math.round(d.getPurity() * 10000);
        v[PROP_ENRICH] = d == null ? -1 : (int) Math.round(d.getEnrichment() * 100);
        v[PROP_BURNUP] = d == null ? -1 : (int) Math.round(d.getBurnup() * 100);
        v[PROP_COOLANT] = t.getCoolantMb();
        v[PROP_STEAM] = t.getSteamMb();
        v[PROP_STEAM_CAP] = t.getSteamCapacity();
        v[PROP_NEB_ENR] = t.getNebriumEnrichedMb();
        v[PROP_NEB_DEP] = t.getNebriumDepletedMb();
        v[PROP_BOOST] = (int) Math.round(t.getLastBoost() * 100);
        v[PROP_NEB_PORT] = t.hasNebriumPort() ? 1 : 0;
        v[PROP_DOSE] = (int) Math.min(Integer.MAX_VALUE, Math.round(t.getDoseRate() * 10));
    }

    public int getCoolantMb() { return get(PROP_COOLANT); }
    public int getSteamMb() { return get(PROP_STEAM); }
    public int getSteamCapacity() { return Math.max(1, get(PROP_STEAM_CAP)); }
    public int getNebriumEnrichedMb() { return get(PROP_NEB_ENR); }
    public int getNebriumDepletedMb() { return get(PROP_NEB_DEP); }
    public double getBoost() { return get(PROP_BOOST) / 100.0; }
    public boolean hasNebriumPort() { return get(PROP_NEB_PORT) != 0; }

    private int flags() { return get(PROP_FLAGS); }
    public boolean isRunning() { return (flags() & ReactorTile.FLAG_RUNNING) != 0; }
    public boolean isPrimaryPump() { return (flags() & ReactorTile.FLAG_PRIMARY) != 0; }
    public boolean isSecondaryPump() { return (flags() & ReactorTile.FLAG_SECONDARY) != 0; }
    public boolean isPressurizerOn() { return (flags() & ReactorTile.FLAG_PRESSURIZER) != 0; }
    public boolean isContained() { return flags() >= 0 && (flags() & ReactorTile.FLAG_CONTAINED) != 0; }
    public double getKEff() { return get(PROP_KEFF) / 1000.0; }
    public double getThermalMw() { return get(PROP_MWTH) / 100.0; }
    public double getCoreTemperature() { return get(PROP_TEMP) / 10.0; }
    public double getPressure() { return get(PROP_PRESSURE) / 10.0; }
    /** Données combustible : négatif = aucun assemblage actif. */
    public double getPurityPercent() { int p = get(PROP_PURITY); return p < 0 ? -1 : p / 100.0; }
    public double getEnrichment() { int e = get(PROP_ENRICH); return e < 0 ? -1 : e / 100.0; }
    public double getBurnup() { int b = get(PROP_BURNUP); return b < 0 ? -1 : b / 100.0; }
    public double getDoseRate() { return get(PROP_DOSE) / 10.0; }

    public int getFaceCoolant() { return get(PROP_FACE_COOLANT); }
    public int getFaceBoron() { return get(PROP_FACE_BORON); }
    public int getFaceSteam() { return get(PROP_FACE_STEAM); }
    public int getBoronMb() { return get(PROP_BORON); }

    @Nullable public ReactorTile getTile() { return tile; }
    public int getHeatPercent100() { return get(PROP_HEAT); }
    public int getRodsPercent100() { return get(PROP_RODS); }
    public boolean isScrammed() { return get(PROP_SCRAM) != 0; }
    public int getOutput() { return get(PROP_OUTPUT); }
    public boolean isValid() { return get(PROP_VALID) != 0; }
    public int getAlertOrdinal() { return get(PROP_ALERT); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (tile == null || id < BTN_SCRAM || id > BTN_PRESSURIZER) return false;
        tile.handleButton(id);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (index < slotsCount) {
            if (!moveItemStackTo(stack, slotsCount, slots.size(), true)) return ItemStack.EMPTY;
        } else if (stack.getItem() instanceof FuelItem) {
            if (!moveItemStackTo(stack, 0, slotsCount, false)) return ItemStack.EMPTY;
        } else {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        return result;
    }
}
