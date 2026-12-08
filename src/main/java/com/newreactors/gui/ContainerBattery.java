package com.newreactors.gui;

import com.newreactors.block.BatteryTile;
import com.newreactors.init.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import javax.annotation.Nullable;

/** Batterie : pas de slot, synchro de la charge et des flux (RF/t) vers le GUI. */
public class ContainerBattery extends NRMenu {

    private static final int PROP_ENERGY = 0, PROP_IN = 1, PROP_OUT = 2, PROP_CREATIVE = 3;

    @Nullable private final BatteryTile tile;

    public ContainerBattery(int id, Inventory inv, BlockPos pos, @Nullable BatteryTile tile) {
        super(ModMenus.BATTERY, id, pos, tile, 4, 8.0);
        this.tile = tile;
    }

    @Override
    protected void collect(int[] v) {
        v[PROP_ENERGY] = tile.getEnergy();
        v[PROP_IN] = tile.getLastIn();
        v[PROP_OUT] = tile.getLastOut();
        v[PROP_CREATIVE] = tile.isCreative() ? 1 : 0;
    }

    public int getEnergy() { return get(PROP_ENERGY); }
    public int getIn() { return get(PROP_IN); }
    public int getOut() { return get(PROP_OUT); }
    public boolean isCreative() { return get(PROP_CREATIVE) != 0; }
}
