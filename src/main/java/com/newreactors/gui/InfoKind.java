package com.newreactors.gui;

/** Type de GUI d'information (commun client/serveur ; les index de valeurs sont dans GuiInfo). */
public enum InfoKind {
    TURBINE(8), CONDENSER(9), POWER(4),
    PRESSURIZER(10, "pressurizer"), SEPARATOR(7, "steam_separator"), NEBRIUM(9, "reactor_nebrium_port");

    public final int count;
    /** Titre fixe (GUI d'équipement ouverte sur le contrôleur), null = nom du bloc. */
    public final String titleKey;

    InfoKind(int count) { this(count, null); }

    InfoKind(int count, String block) {
        this.count = count;
        this.titleKey = block == null ? null : "block.newreactors." + block;
    }
}
