package com.newreactors.gui;

import com.newreactors.init.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.block.entity.BlockEntity;

import javax.annotation.Nullable;

/** Menu générique sans slot : envoie les valeurs d'un InfoTile au GUI (2 × 16 bits par valeur). */
public class ContainerInfo extends NRMenu {

    private final InfoKind kind;

    public ContainerInfo(int id, Inventory inv, BlockPos pos, @Nullable BlockEntity tile, InfoKind kind) {
        super(ModMenus.INFO, id, pos, tile, kind.count, 8.0);
        this.kind = kind;
    }

    public InfoKind getKind() { return kind; }

    @Override
    protected void collect(int[] v) {
        if (!(be instanceof InfoTile t)) return;
        int[] vals = t.guiValues(kind);
        System.arraycopy(vals, 0, v, 0, Math.min(vals.length, v.length));
    }
}
