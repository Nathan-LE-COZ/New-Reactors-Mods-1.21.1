package com.newreactors.core;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Config commune : config/newreactors-common.toml (mêmes clés qu'en 1.10.2).
 * Les minerais sont lus au moment de la génération ({@code worldgen/ConfigOreFeature}, {@code ConfigOrePlacement}) :
 * une modification s'applique aux nouveaux chunks après redémarrage.
 */
public final class NRConfig {

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue GIVE_MANUAL;
    private static final ModConfigSpec.BooleanValue SKIP_ALLTHEORES;
    /** Minerais que All The Ores (ATM10) génère déjà : les nôtres sont alors coupés par défaut (cf. Almost Unified). */
    static final java.util.Set<String> ALLTHEORES_DUPLICATES =
            java.util.Set.of("uranium_ore", "fluorite_ore", "sulfur_ore", "nickel_ore", "tin_ore", "silver_ore", "lead_ore");
    private static final Map<String, Ore> ORES = new LinkedHashMap<>();

    /** Réglage d'un minerai : filons par chunk, taille d'un filon, Y min, Y max. */
    public record Ore(String key, ModConfigSpec.IntValue veins, ModConfigSpec.IntValue size,
                      ModConfigSpec.IntValue minY, ModConfigSpec.IntValue maxY) {
        private static int v(ModConfigSpec.IntValue c) { return SPEC.isLoaded() ? c.get() : c.getDefault(); }
        public int veinsPerChunk() { return skippedForAllTheOres(key) ? 0 : v(veins); }
        public int veinSize() { return v(size); }
        public int min() { return Math.min(v(minY), v(maxY)); }
        public int max() { return Math.max(v(minY), v(maxY)); }
    }

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        GIVE_MANUAL = b.comment("Donne le Manuel de l'ingénieur à la première connexion")
                .define("general.giveManualOnFirstJoin", true);
        b.comment("Génération des minerais (nouveaux chunks seulement)").push("worldgen");
        SKIP_ALLTHEORES = b.comment("Si All The Ores est installé (ATM10) : ne pas générer nos minerais qu'il fournit déjà",
                        "(uranium, fluorite, soufre, nickel, étain, argent, plomb). Leurs produits passent par les tags c:.")
                .define("skipOresProvidedByAllTheOres", true);
        ore(b, "uranium_ore", 4, 6, 5, 40);
        ore(b, "zircon_ore", 6, 8, 0, 64);
        ore(b, "fluorite_ore", 6, 9, 5, 60);
        ore(b, "sulfur_ore", 5, 8, 0, 50);
        ore(b, "boron_ore", 4, 7, 10, 60);
        ore(b, "copper_ore", 6, 8, 0, 64);
        ore(b, "nickel_ore", 5, 8, 0, 50);
        ore(b, "tin_ore", 6, 8, 0, 64);
        ore(b, "chromium_ore", 5, 8, 0, 50);
        ore(b, "silver_ore", 4, 8, 0, 40);
        ore(b, "titanium_ore", 4, 6, 0, 48);
        ore(b, "baryte_ore", 5, 8, 10, 64);
        ore(b, "lead_ore", 8, 8, 0, 60);
        ore(b, "nebrium_ore_end", 6, 4, 10, 75); // End seulement, dans la pierre de l'End
        b.pop();
        SPEC = b.build();
    }

    private NRConfig() {}

    private static void ore(ModConfigSpec.Builder b, String name, int veins, int size, int minY, int maxY) {
        b.push(name);
        ORES.put(name, new Ore(name,
                b.comment("Filons par chunk").defineInRange("veinsPerChunk", veins, 0, 64),
                b.comment("Taille d'un filon").defineInRange("veinSize", size, 1, 64),
                b.comment("Y minimum").defineInRange("minY", minY, -64, 319),
                b.comment("Y maximum").defineInRange("maxY", maxY, -64, 319)));
        b.pop();
    }

    static boolean skippedForAllTheOres(String key) {
        if (!ALLTHEORES_DUPLICATES.contains(key)) return false;
        boolean skip = SPEC.isLoaded() ? SKIP_ALLTHEORES.get() : SKIP_ALLTHEORES.getDefault();
        return skip && net.neoforged.fml.ModList.get() != null && net.neoforged.fml.ModList.get().isLoaded("alltheores");
    }

    public static boolean giveManualOnFirstJoin() {
        return SPEC.isLoaded() ? GIVE_MANUAL.get() : GIVE_MANUAL.getDefault();
    }

    /** Réglage par clé de config ; clé inconnue : IllegalArgumentException (erreur de datapack visible au chargement). */
    public static Ore ore(String key) {
        Ore o = ORES.get(key);
        if (o == null) throw new IllegalArgumentException("Minerai inconnu dans la config : " + key);
        return o;
    }

    public static boolean hasOre(String key) {
        return ORES.containsKey(key);
    }

    /** Clé de config d'un bloc minerai (le Nébrium de l'End garde sa clé 1.10.2 nebrium_ore_end). */
    public static String oreKey(Block block) {
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        return ORES.containsKey(path) ? path : path + "_end";
    }
}
