// GÉNÉRÉ par tools/gen_content.py — ne pas éditer à la main.

package com.newreactors.init;

import com.newreactors.core.NRFluid;
import net.minecraft.world.level.material.Fluid;

public final class ModFluids {
    public static Fluid UF6_NATURAL;
    public static Fluid UF6_ENRICHED;
    public static Fluid UF6_DEPLETED;
    public static Fluid SULFURIC_ACID;
    public static Fluid HYDROFLUORIC_ACID;
    public static Fluid TBP_SOLVENT;
    public static Fluid BORIC_ACID;
    public static Fluid DEMINERALIZED_WATER;
    public static Fluid CLEAN_STEAM;
    public static Fluid CONTAMINATED_STEAM;
    public static Fluid EXHAUST_STEAM;
    public static Fluid MOLTEN_NEBRIUM;
    public static Fluid ENRICHED_NEBRIUM;
    public static Fluid DEPLETED_NEBRIUM;

    /** Définitions dans l'ordre (nom, gaz, densité, couleur). */
    public static final NRFluid[] DEFS = {
        new NRFluid("uf6_natural", true, -1, 0xC8E678),
        new NRFluid("uf6_enriched", true, -1, 0xB4DC5A),
        new NRFluid("uf6_depleted", true, -1, 0xA0C86E),
        new NRFluid("sulfuric_acid", false, 1, 0xE6D23C),
        new NRFluid("hydrofluoric_acid", true, -1, 0xA0E6E6),
        new NRFluid("tbp_solvent", false, 1, 0xC8B478),
        new NRFluid("boric_acid", false, 1, 0xE6F0FA),
        new NRFluid("demineralized_water", false, 1, 0x3C78E6),
        new NRFluid("clean_steam", true, -1, 0xE6F0FA),
        new NRFluid("contaminated_steam", true, -1, 0xB4E678),
        new NRFluid("exhaust_steam", true, -1, 0xCDD2D7),
        new NRFluid("molten_nebrium", false, 3000, 0xDC1E1E),
        new NRFluid("enriched_nebrium", false, 3000, 0xFF4632),
        new NRFluid("depleted_nebrium", false, 3000, 0x783C2D),
    };

    private ModFluids() {}

    /** Appelé après l'enregistrement des fluides : remplit les champs. */
    public static void bind() {
        UF6_NATURAL = DEFS[0].source;
        UF6_ENRICHED = DEFS[1].source;
        UF6_DEPLETED = DEFS[2].source;
        SULFURIC_ACID = DEFS[3].source;
        HYDROFLUORIC_ACID = DEFS[4].source;
        TBP_SOLVENT = DEFS[5].source;
        BORIC_ACID = DEFS[6].source;
        DEMINERALIZED_WATER = DEFS[7].source;
        CLEAN_STEAM = DEFS[8].source;
        CONTAMINATED_STEAM = DEFS[9].source;
        EXHAUST_STEAM = DEFS[10].source;
        MOLTEN_NEBRIUM = DEFS[11].source;
        ENRICHED_NEBRIUM = DEFS[12].source;
        DEPLETED_NEBRIUM = DEFS[13].source;
        ALL = new Fluid[DEFS.length];
        for (int i = 0; i < DEFS.length; i++) ALL[i] = DEFS[i].source;
    }

    public static Fluid[] ALL = new Fluid[0];
    public static int count() { return DEFS.length; }
}
