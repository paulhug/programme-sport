# Reçu LOT 2 — L-CL-35 guides complets (Grokbot)

**Branche :** `grokbot/croquis-20261025`  
**Base :** `cac04f18` (claude/ux-refonte-20261025) + lot 1 `10bfdef3`  
**Date :** 2026-10-25 (Europe/Paris)  
**Périmètre :** `guides/*.json` + test `src/test` + ce reçu / note Code. Aucun kotlin moteur.

## Sélection (comptage)

Les 6 `templates` de `content/src/main/resources/base-fr.json` sont des séances fondation (walk, ankle, breathing, wall_slide, dead_bug, squat, pushup, pullup…).  
**Apparitions dans les modèles de séance (`steps[].exercise`) pour les candidats force : 0.**

Comptage élargi (occurrences de l’id dans tout `base-fr.json`, y compris catalogue) :

| id | templates | pack (chaînes) | retenus |
|---|---:|---:|---|
| strict_press | 0 | 4 | oui (développé militaire) |
| front_plank | 0 | 4 | oui (gainage) |
| dips | 0 | 3 | oui |
| reverse_lunge | 0 | 2 | oui (fente) |
| bar_row | 0 | 2 | oui (rowing) |
| hip_thrust | 0 | 2 | oui |
| bar_rdl | 0 | 2 | oui (SDT jambes tendues) |
| leg_press | 0 | 2 | oui (presse) |
| lat_pulldown | 0 | 2 | oui (tirage vertical) |
| goblet_squat | 0 | 1 | oui |

Aligné sur la liste probable du mandat. Tous ont déjà une posture `poses2027/*.json`.

## Admis (guides JSON)

| id | SHA-256 du fichier guide |
|---|---|
| reverse_lunge | `1860d3c2fb8bb6c1b8d711904e6b6cc2b43a5db471fa4e6659bbb79f8218adfa` |
| bar_row | `faaa203e2ba888f3ba7b0b63a961b0f3c03c1ce5a65b307a21227bae8bf90fae` |
| strict_press | `62d0bba8d4faf583e75d31aee30c9b3ff54a1c478fd8b5435b8fb969e438098b` |
| hip_thrust | `4d7eb2076831a3dea3bb4e8f6354d7dfaaf98c412925b98577dc09cdbf76699e` |
| bar_rdl | `05ed4a80d02744484da4e688ae1e54a9efee17d6fa2e49b48d668072023743ae` |
| front_plank | `817709e82c58e50942986c70de604690c60b4917926f6a1f2d976b197e2946a9` |
| dips | `8aa5c20093ea7bebcbe65d92122433f06c7b68b735a5f088b981e5896c807efc` |
| leg_press | `2760f715db8678e71cabe0c9736a619445e0e48f3a7c3ef7380cf06c9a12f17e` |
| lat_pulldown | `6b779a40a5d7ccf292eccb8666f76ab00c015c097c81077984cd9fc0c0628241` |
| goblet_squat | `0d8293cb6665614813bbcf1eff2acf1ed84bc3d12e35db9283b743b8aebb1646` |

Provenance partout : `SYNTHESIS_UNREVIEWED` — **non relu par un professionnel**.

## Refusés

Aucun guide refusé. (Les essais `side_plank` / `cable_crunch` du lot 1 restent refusés côté postures.)

## Branchement Code

Voir `NOTE-CODE-LCL35.md`. `Guides.IDS` et `GuideThumbnails` restent à 5 ids tant que Code n’a pas branché.  
Pas de `illustration-admissions-lcl35.json` pose (pack guides, pas de nouvelles AUTHORED).

## Tests exécutés

Commande (JDK 21 harness) :

```bash
export JAVA_HOME=/home/box/tools/jdk21 SPORT_TEST_JAVA_HOME=$HOME/tools/jdk21 ANDROID_HOME=/home/box/android-sdk
tools/v2/harness.sh test --tests com.programmesport.visual.guide.ExtendedGuidesLot35DiskTest
```

Résultat **réel** (2026-10-25, Europe/Paris) : `OK (3 tests)` via JUnitCore `com.programmesport.visual.guide.ExtendedGuidesLot35DiskTest` (classpath harness V2, JDK 21).

Note : le harness `test` global a aussi remonté un échec préexistant `MediaFactoryTest.theSnapshotComesFromWorkAndCoversTheCatalogue` (snapshot media hors périmètre Grokbot) ; hors lot 2.

Les 5 guides historiques restent validés par `ExerciseGuideTest` (non régressés par l’ajout de fichiers JSON hors IDS).
