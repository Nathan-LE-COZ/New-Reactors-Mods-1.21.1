package com.newreactors.rad;

import com.newreactors.sim.rad.RadiationModel;
import net.minecraft.world.item.Item;

/** Cartouche filtrante (HEPA ou iode) : s'use à chaque seconde où elle sert, dans l'inventaire du joueur. */
public class FilterItem extends Item {

    public enum Kind { HEPA, IODINE }

    private final Kind kind;

    public FilterItem(Kind kind) {
        super(new Item.Properties().durability(RadiationModel.FILTER_DURABILITY));
        this.kind = kind;
    }

    public Kind getKind() { return kind; }
}
