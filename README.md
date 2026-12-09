# New Reactors — NeoForge 1.21.1

Portage 1.21.1 du mod [minecraft-reactor-mods](https://github.com/Nathan-LE-COZ/minecraft-reactor-mods) (Forge 1.10.2).
Cycle du combustible nucléaire complet et réacteurs multiblocs MK1 → MK3, physique simplifiée mais réaliste.

| | |
|---|---|
| Loader / version | NeoForge **21.1.268**, Minecraft **1.21.1**, Java 21 |
| Toolchain | ModDevGradle 2.0.149, Parchment |
| Version du mod | `0.2.0` |
| Énergie | NeoForge Energy (affichée en RF/t) |
| Langues | fr_fr, en_us |

## Contenu

- **Minerais et matériaux** : 14 minerais (uranium, zircon, fluorite, soufre, bore, plomb, cuivre, nickel, étain, chrome, argent, ilménite, baryte, Nébrium), alliages (acier, acier allié, acier HP, Zircaloy, Inconel, électrum), béton baryté.
- **Cycle du combustible** (10 machines × MK1/MK2/MK3) : concasseur, lixiviation, conversion UF₆, centrifugeuse, frittage, piscine de refroidissement, PUREX, distillateur, mélangeur, fonderie à induction. Données matière suivies (pureté, enrichissement, burnup), faces d'entrée/sortie configurables.
- **Réacteurs multiblocs** : MK1 graphite-eau, MK2 REB, MK3 EPR (gabarits 9 / 15 / 30 blocs par axe). k_eff, barres de contrôle, SCRAM, pompes, pressuriseur et injection de bore (MK3), télémétrie complète.
- **Nébrium** (matériau fictif) : minerai rare de l'End (dans la pierre de l'End), fonderie → Nébrium fondu → centrifugeuse MK3 → enrichi + appauvri (retraité en acide borique). Ports Nébrium MK3 (entrée d'enrichi, sortie d'appauvri ; 5 mB/s) : production jusqu'à ×3 (chaleur et usure en plus), boost et jauge d'enrichi affichés sur le contrôleur. Outils niveau 4 et armure booster (effets par pièce + bonus de set, invisibles : ni particules ni icônes).
- **Logistique** : ports combustible entrée (neufs seulement) / sortie (usés + corium éjectés), câble d'objets, extracteur à filtre (petit embout entre l'inventaire et le câble). Réservoirs vitrés (acier 16 000 mB, Nébrium 64 000 mB) où l'on voit le fluide monter, sortie par le fond puis par les côtés vers tuyaux/machines/ports, vanne redstone. Les deux réservoirs acceptent tous les fluides ; le Nébrium ronge le tuyau acier : tuyau Nébrium obligatoire. Eau, bulles et vapeur visibles dans la cuve. Les 14 fluides posés sont animés (ondulation au repos, écoulement qui défile, `tools/fluid_animation.py`) ; eau, acides clairs, solvant et vapeurs translucides.
- **Accidents** : seuils de chaleur, fusion du cœur → corium, explosion et zone contaminée (MK1/MK2), core catcher (MK3) : le corium y tombe, récupérable sous 30 % de chaleur. Pressuriseur MK3 alimenté en RF.
- **Chaîne électrique** : réacteur → turbine (MK1–3) → alternateur (cuivre / électrum / supraconducteur) → sous-station → câbles. Condenseur + tour aéroréfrigérante, prise d'eau par sources ou tuyau. Eau déminéralisée consommée proportionnellement à la puissance (= condensat rendu : boucle fermée).
- **Raccordements (à la Big Reactors)** : ports d'eau / vapeur / accès / électrique dans la coque, tuyau, arbre de transmission, ligne HT, câble BT. Plus besoin de coller les blocs. Coque « formée » quand la structure est valide : cadre sur les arêtes, teinte selon le palier MK1/MK2/MK3. Verre de réacteur (hublot) : on voit les barres de combustible et de contrôle à l'intérieur. Cadre en casing obligatoire. Les machines poussent leurs fluides dans les tuyaux ; le distillateur pompe l'eau d'une source collée. GUI pour turbine, condenseur, alternateur, sous-station ; les ports ouvrent le GUI du réacteur. Batterie (vide à la pose) et batterie créative (source infinie, sans recette).
- **Radioprotection** : dose (mSv/h), blindage plomb/béton par raycast, masque NRBC (chaque pièce protège un peu, tenue complète ×0,1, + HEPA ×0,02), nausées qui passent vite hors zone, message de chat qui donne la source quand elles commencent, barre d'action avec le temps restant, dose bornée à 2 000 mSv et remise à zéro à la mort. Le réacteur en marche n'irradie pas : ce sont les assemblages usés dans l'inventaire.
- **GUI** : charte commune (jauges graduées, écran de valeurs, LED d'état, boutons plats), générée par script.
- **Manuel de l'ingénieur** : livre in-game, recettes lues en direct.

## Portage 1.10.2 → 1.21.1

| Domaine | 1.10.2 | 1.21.1 |
|---|---|---|
| Enregistrement | `GameRegistry` | `RegisterEvent` (`core/Registration`) |
| Capabilities | `getCapability` sur la TE | `RegisterCapabilitiesEvent`, interface `CapHolder` |
| NBT d'objet | tag `NRMaterial` | data components `newreactors:material`, `newreactors:fluid` |
| GUI | `IGuiHandler` | `MenuType` + `openMenu` (`gui/GuiHandler`, `init/ModMenus`), écrans `NRScreen` |
| Recettes | `ModRecipes.java` (OreDict) | JSON `data/newreactors/recipe/` (tags `c:`), type `newreactors:fuel_assembly` |
| Worldgen | `IWorldGenerator` | datapack `data/newreactors/worldgen` + biome modifiers |
| Rendus | TESR + GL direct | `BlockEntityRenderer` + `RenderType` |
| Palettes vanilla | `TextureStitchEvent` | `SpriteSource` `newreactors:vanilla_palettes` (`assets/minecraft/atlases/blocks.json`) |
| Lang | `.lang` | `.json` ; `msg.*` / `tooltip.*` en `%s` uniquement (Component) |

| Gaz | `BlockFluidClassic` densité < 0 | `core/GasFluid` : écoulement inversé (colonne montante, nappe sous plafond) ; rendu `client/GasRenderer` (nappe collée au plafond) |
| Config minerais | `Configuration` Forge | `NRConfig` (`config/newreactors-common.toml`, `worldgen.<minerai>.veinsPerChunk/veinSize/minY/maxY`) lue par `worldgen/ConfigOreFeature` + `ConfigOrePlacement` |

Écarts connus : le ramassage au seau est géré par vanilla ; connexions des conduits stockées dans l'état du bloc ;
outils Nébrium : tag `newreactors:incorrect_for_nebrium_tool`.

## Statut

- [x] Compilation, 134 tests JUnit verts, chargement du mod (run `data`) sans erreur
- [x] Audit statique assets/data (`tools/check_assets.py`) : 0 erreur (modèles, textures, lang, sons, tags, recettes, loot)
- [x] 10 GameTests verts (`./gradlew runGameTestServer`) : recettes/tags, contrat des capabilities (868 handlers, toutes faces), pose des 84 blocs, gaz (colonne + nappe, rien au sol), minerais via config (veine + placement), MK1 formé puis cassé, broyeur, réservoir qui garde son fluide, liquide
- [x] Client (Xvfb) : chargement sans erreur de modèle/texture, 173 icônes rendues ; MK1/2/3 formés, gaz, verre/réservoirs transparents, toutes les GUI ouvertes au clic droit, manuel — captures `docs/captures_1_21_1/`
- [x] Blocs, BE, menus, écrans, renderers, manuel, radioprotection, équipement Nébrium, 132 recettes
- [x] **Compatibilité ATM10** : 48 GameTests verts avec les jars exacts du pack (`./gradlew runCompatGameTestServer`) — câbles/tuyaux Mekanism, Pipez, EnderIO, Powah, Modern Dynamics, Immersive Engineering ; réseaux Flux Networks, XNet, LaserIO, Refined Storage, Integrated Tunnels ; All The Ores + Almost Unified (config ATM10) ; uranium des autres mods — `docs/compat/ATM10.md`
- [ ] **Validation en jeu manuelle** (réacteur en marche avec combustible, chaîne vapeur/électricité) — checklist `docs/TESTS_EN_JEU.md`
- [ ] Équilibrage après tests

## Build

```bash
./gradlew test build
```

Jar : `build/libs/`. Lancer : `./gradlew runClient` / `./gradlew runServer` (dossier `run/`, EULA à accepter dans `run/eula.txt`).

Vérifications sans lancer le jeu :

```bash
python3 tools/check_assets.py
./gradlew runGameTestServer
```

Compatibilité ATM10 (télécharge 15 jars Modrinth du pack, vérifiés par SHA-1, + config Almost Unified ATM10 ; mods CurseForge à copier à la main, cf. `docs/compat/ATM10.md`) :

```bash
python3 tools/fetch_atm10_mods.py
./gradlew runCompatGameTestServer
```

Contenu généré (lang, modèles, blockstates, loot, tags, worldgen, `ModItems`/`ModBlocks`/`ModFluids`) :

```bash
python3 tools/gen_content.py
```

Ne pas éditer à la main les fichiers générés : modifier `tools/gen_content.py` / `tools/gui_layouts.py`.

## Documentation

| Fichier | Contenu |
|---|---|
| `docs/DESIGN.md` | Game design : cycle, réacteurs, thermique, chaîne électrique, crafts, état d'implémentation |
| `docs/ARCHITECTURE.md` | Architecture du code |
| `docs/GUI_STYLE.md` | Charte GUI (palette, grille, composants, réacteur) |
| `docs/gui/mockups/` | Maquettes générées (`tools/gui_mockup.py`) |
| `docs/TESTS_EN_JEU.md` | Checklist de validation en jeu, étape par étape |
| `docs/compat/ATM10.md` | Compatibilité All The Mods 10 : câbles/tuyaux testés, règles, unification |
| `docs/compat/ATM10_MODLIST.md` | Liste des 497 mods d'ATM10 v8.7 (+ `atm10_modlist.json` brut) |
| [Notes pour ChatGPT et Claude](docs/NOTE_MODIFICATIONS_IA.md) | Historique des modifications et vérifications à reprendre |
| `textures_ia/` + `tools/import_folder.py` | Dépôt des images IA et import en lot |
| `docs/TEXTURES_PROMPTS.md` | Prompts d'images pour les 155 textures + import (`tools/import_texture.py`) |
