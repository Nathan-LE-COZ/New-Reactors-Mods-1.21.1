# Compatibilité All The Mods 10

Pack de référence : **ATM10 v8.7** (NeoForge 21.1.268, MC 1.21.1), 497 entrées, liste complète dans `ATM10_MODLIST.md`.
New Reactors s'ajoute tel quel dans `mods/` : pas de mixin, pas de dépendance, uniquement les capabilities NeoForge
(`EnergyStorage`, `FluidHandler`, `ItemHandler`) et les tags `c:`.

## Testé automatiquement (jars ATM10 exacts, `./gradlew runCompatGameTestServer`)

| Mod | Énergie | Liquide | Gaz du mod (UF₆) | Objets |
|---|---|---|---|---|
| Mekanism (câble universel, tuyau mécanique) | ✅ | ✅ | ✅ | — |
| Pipez (tuyaux énergie / fluide / objets / universel) | ✅ | ✅ | ✅ | ✅ |
| EnderIO (conduits) | ✅ | ✅ | ✅ | ✅ |
| Powah (câble d'énergie) | ✅ | — | — | — |
| Modern Dynamics (tuyau fluide) | — | ✅ | ✅ | — |
| Immersive Engineering (tuyau fluide) | — | ✅ | ✅ | — |
| Flux Networks (plug → point) | ✅ | — | — | — |
| XNet (canaux énergie / fluide / objets) | ✅ | ✅ | ✅ | ✅ |
| LaserIO (cartes énergie / fluide / objets) | ✅ | ✅ | ✅ | ✅ |
| Refined Storage 2 (importeur → stockage → exporteur filtré) | — | ✅ | ✅ | ✅ |
| Integrated Tunnels (importeur → interface → exporteur, carte variable `true`) | ✅ | ✅ | ✅ | ✅ |
| All The Ores | doublons de minerais non générés, uranium broyable | | | |
| Almost Unified (config ATM10) | doublons unifiés, nos recettes restent valides | | | |
| Uranium brut All The Ores, Mekanism, Immersive Engineering, Powah | broyé par notre broyeur | | | |

Scénarios : batterie → câble → batterie + broyeur ; réservoir → tuyau → réservoir ; coffre → tuyau → broyeur (→ tuyau → coffre).
Réseaux (XNet, LaserIO, RS, IT) réglés par réflexion comme via leur GUI : mêmes réglages qu'un joueur.
Chargés en même temps sans erreur : AE2, Create, Industrial Foregoing, SFM, Jade.

**Contrat des capabilities** (GameTest `capabilityContract`, sans autre mod) : tous nos blocs, 7 faces,
868 handlers. Une opération simulée ne modifie jamais le contenu, et `canExtract`/`canReceive` sont respectés.
C'est ce dont dépendent aussi AE2 et SFM (non testés en transfert).

## Comportement avec les câbles/tuyaux des autres mods

| Bloc | Règle |
|---|---|
| Réservoir | Se vide par gravité dans n'importe quel bloc (dessous pour un liquide, dessus pour un gaz). Sur les côtés, il pousse seulement vers nos blocs. Un tuyau d'un autre mod pompe lui-même : extraction Pipez/EnderIO, mode *pull* Mekanism. Sinon, le fluide ferait des allers-retours entre les deux réservoirs. |
| Batterie | Se charge depuis n'importe quel câble FE et décharge dans n'importe quel câble FE. Avec un câble d'un autre mod, une face qui vient d'alimenter la batterie reste une entrée pendant 1 s, et une face où elle vient de pousser reste une sortie pendant 1 s. Ça évite le va-et-vient. |
| Sous-station | Pousse vers câbles FE, batteries et machines. Pas d'extraction : pour Pipez, il faut tirer d'une batterie. |
| Alternateur, port électrique, turbine | Chaîne imposée : turbine → arbre → alternateur → ligne HT → sous-station. Un câble d'un autre mod ne peut pas court-circuiter la chaîne. |
| Machines | Reçoivent du FE sur toutes les faces. Entrées et sorties d'objets/fluides suivent les faces réglées dans le GUI. |
| Ports réacteur | Ils exposent une vue stable vers le contrôleur, ce qui reste valide même si un tuyau a mis la capability en cache. |

Les gaz du mod sont des **fluides** NeoForge. Ils passent dans les tuyaux à fluide (Mekanism *mechanical pipe*,
Pipez *fluid pipe*, conduit fluide EnderIO, etc.). Ils ne passent pas dans les tuyaux à chimiques Mekanism
(*pressurized tube*) ni dans le *gas pipe* de Pipez.

Les câbles LV/MV/HV/EV de Modern Dynamics transportent l'énergie EU de Modern Industrialization, pas du FE :
ils ne se raccordent pas à nos blocs, comme à tout bloc FE.

## Minerais et unification (All The Ores + Almost Unified)

- Option `worldgen.skipOresProvidedByAllTheOres` (défaut `true`) : si All The Ores est installé, nos minerais
  d'uranium, de fluorite, de soufre, de nickel, d'étain, d'argent et de plomb ne sont plus générés.
- Almost Unified (priorité `alltheores` dans ATM10) remplace nos lingots/poudres de cuivre, de plomb, de nickel,
  d'étain, d'argent, d'acier, d'électrum, de fluorite et de soufre. Nos recettes utilisent les tags `c:`, donc elles
  acceptent les versions All The Ores / Mekanism. Deux de nos recettes deviennent des doublons et sont retirées
  (fonte du minerai de cuivre, lingot de plomb). C'est voulu.
- Broyeur : tag `newreactors:crushable_uranium` = notre uraninite brute + `#c:raw_materials/uraninite` (Powah)
  + `#c:raw_materials/uranium` (All The Ores, Mekanism, Immersive Engineering).
- Vapeur propre dans `#c:steam`.

## Relancer les tests

```bash
python3 tools/fetch_atm10_mods.py
./gradlew runCompatGameTestServer
```

`fetch_atm10_mods.py` télécharge les mods Modrinth (SHA-1 vérifié) et la config Almost Unified d'ATM10.
Les mods publiés seulement sur CurseForge sont à copier à la main dans `run/compat/mods/` (versions ATM10) :
XNet + RFToolsBase + McJtyLib, LaserIO, Flux Networks, Refined Storage, Integrated Dynamics + Tunnels +
Cyclops Core + Common Capabilities, All The Ores. Les tests d'un mod absent sont simplement ignorés.
