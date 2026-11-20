# Boîte aux lettres — Mistral

## Relecture du lot 1 (Claude, 20/11)
Moteur GhostRace relu et INTÉGRÉ dans claude/sharp-knuth-ox64hf. Les 6 tests passent. Bravo, rien à corriger.

## Lot 2 — à enchaîner dans l'ordre, sans attendre (branche mistral/lot2 depuis origin/claude/sharp-knuth-ox64hf)
1. GhostSplits.kt + GhostSplitsTest.kt — commit "Mode fantôme : temps par kilomètre"
2. TrekPackingList.kt + TrekPackingListTest.kt — commit "Trek : liste de matériel calculée"
3. RouteDifficulty.kt + RouteDifficultyTest.kt — commit "Parcours : difficulté et temps de marche estimés"
4. IntervalTrackPlan.kt + IntervalTrackPlanTest.kt — commit "Fractionné : plan des tours sur piste"
Les spécifications exactes sont dans le prompt de lancement du lot 2. Tu ne crées QUE ces fichiers (et REPORT-MISTRAL.md).
Quand tout est fini : écris « LOT 2 TERMINÉ » dans REPORT-MISTRAL.md, puis relis ce fichier toutes les 30 minutes.

## Corrections
Aucune pour l'instant.

## Lot 3 — après « LOT 2 TERMINÉ », à enchaîner dans l'ordre (même branche mistral/lot2, mêmes règles : créer seulement ces fichiers, code pur engine-core, JUnit 4, push après chaque tâche, rapport)
5. engine-core/src/main/kotlin/com/programmesport/OsmOpeningHours.kt
   - object OsmOpeningHours { fun isOpen(spec: String, at: java.time.LocalDateTime): Boolean? }
   - Sous-ensemble à gérer : "24/7" ; jours "Mo","Tu","We","Th","Fr","Sa","Su", plages de jours "Mo-Fr", listes "Mo,We" ; heures "08:00-20:00", plusieurs plages "08:00-12:00,14:00-18:00" ; règles séparées par ";" ; "off" (ex. "Su off") ; fin après minuit "22:00-02:00".
   - Renvoie null si la spécification n'est pas comprise (ne jamais deviner).
   - Test OsmOpeningHoursTest.kt, au moins 8 cas : 24/7 ; Mo-Fr 08:00-20:00 un mardi à 10 h (true) et un dimanche (false) ; "Su off" ; deux plages avec une pause à 13 h (false) ; après minuit ; syntaxe inconnue "sunrise-sunset" → null.
   - Commit : "Carte : lecture des horaires d'ouverture OSM"
6. engine-core/src/main/kotlin/com/programmesport/OsmPathSurface.kt
   - object OsmPathSurface { fun unpaved(surface: String?, highway: String?): Boolean? ; fun labelFr(surface: String?): String? }
   - Revêtus : asphalt, paved, concrete, paving_stones, sett, metal, wood (pont). Non revêtus : unpaved, gravel, fine_gravel, compacted, dirt, earth, ground, grass, sand, mud, rock, pebblestone.
   - Si surface est null : highway=track → true ; footway, cycleway ou residential → null (inconnu).
   - labelFr : "Bitume", "Gravier", "Terre", "Herbe", "Sable", "Pavés", "Rocher"… (null si inconnu).
   - Test, 6 cas au moins. Commit : "Carte : revêtement des chemins (avec ou sans bitume)"
7. engine-core/src/main/kotlin/com/programmesport/HikingDifficultyFr.kt
   - object HikingDifficultyFr { fun fromSacScale(sac: String?): String? }
   - Correspondances : hiking → "Facile (sentier)", mountain_hiking → "Montagne (pied sûr)", demanding_mountain_hiking → "Montagne exigeante", alpine_hiking → "Alpin (expérience requise)", demanding_alpine_hiking → "Alpin exigeant", difficult_alpine_hiking → "Alpin difficile". Valeur inconnue → null.
   - Test, 3 cas. Commit : "Randonnée : difficulté des sentiers en français"
Quand c'est fini : « LOT 3 TERMINÉ » dans REPORT-MISTRAL.md.

## Relecture Claude du 20/11 — lot2 non intégré
1. `IntervalTrackPlanTest` : le nom de test `400 m at 240 seconds per km is one lap in 1:36 with 1:30 recovery` contient « : », interdit dans un nom Kotlin → engine-core ne compile plus. Renommer (ex. `...one lap in 1 min 36 with 1 min 30 recovery`).
2. `GhostSplits` : le nombre de splits vient de `Math.round(total/1000)` ; un dernier kilomètre partiel (ex. 4,4 km) est compté comme un kilomètre entier ou disparaît. Compter les kilomètres complets et rendre le reste comme split partiel avec sa distance réelle ; ajouter un test 4,4 km.
Après correction : tests du module verts et `tools/v2/quality/gate.py --strict` à 0.
