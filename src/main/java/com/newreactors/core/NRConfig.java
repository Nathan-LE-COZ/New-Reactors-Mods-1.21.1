package com.newreactors.core;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Config commune : config/newreactors-common.toml. Le worldgen des minerais est dans le datapack. */
public final class NRConfig {

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue GIVE_MANUAL;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        GIVE_MANUAL = b.comment("Donne le Manuel de l'ingénieur à la première connexion")
                .define("general.giveManualOnFirstJoin", true);
        SPEC = b.build();
    }

    private NRConfig() {}

    public static boolean giveManualOnFirstJoin() {
        return SPEC.isLoaded() ? GIVE_MANUAL.get() : GIVE_MANUAL.getDefault();
    }
}
