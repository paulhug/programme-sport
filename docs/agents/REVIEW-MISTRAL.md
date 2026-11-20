# Revue GLM du travail de Mistral (lots 2 à 6)

**Mistral lot 2 à 6 : VALIDÉ par GLM, commit ad9956882fe9c366c2c0be83e01d7f0bb0827248 ; Claude n'a qu'à fusionner origin/mistral/lot2.**

Chaque tour remplace le précédent. Verdict en dernière ligne de la section du tour.

## TOUR 2 — 20/11/2026, 19 h 15 (UTC+1)

Commit relu : `origin/mistral/lot2` = `ad9956882` (corrections du tour 1 dans `83a338373`,
plus deux mises à jour du rapport), fusionné sans conflit (fast-forward) depuis
`origin/claude/sharp-knuth-ox64hf` = `9b0a3c025`.

### Compilation et tests (sorties réelles)

- `:engine-core:compileKotlin :app-ui:compileDebugKotlin` → **BUILD SUCCESSFUL**.
- `:engine-core:test --tests '*GhostSplits*' … '*GhostRace*'` → **BUILD SUCCESSFUL** :
  11 classes, **65 tests, 0 échec, 0 erreur** (DaylightMargin 5, HikingDifficultyFr 3,
  IntervalTrackPlan 4, OsmOpeningHours 10, OsmPathSurface 7, GhostRace 6, GhostSplits 4,
  PaceFormat 10, RouteDifficulty 6, TrekPackingList 4, WaterNeed 6).
- Lot 6 : `:app-ui:testDebugUnitTest --tests '*Trek*' --tests '*CloudAssistant*' --tests '*AssistantRoute*'`
  → **BUILD SUCCESSFUL** : 5 classes, **36 tests, 0 échec** (AssistantRouteMemory 3,
  AssistantRouteSelection 3, CloudAssistant 21, OutdoorAssistantRouteContinuity 4, TrekTool 5).
- `python3 tools/v2/quality/gate.py --strict` → « 0 erreur(s), 0 avertissement(s) », **code de sortie 0**.
- `git diff a7bed9bc9..ad9956882 --stat` : uniquement les 3 fichiers corrigés + REPORT-MISTRAL.md ;
  `git diff origin/claude/sharp-knuth-ox64hf...origin/mistral/lot2 --stat` : toujours exactement les
  fichiers autorisés (10 fichiers engine-core + 10 tests + CloudAssistant.kt,
  AssistantRouteCards2027.kt, REPORT-MISTRAL.md). Aucun test existant modifié ni affaibli.

### Corrections du tour 1 — vérifiées dans `83a338373`

1. ✅ `OsmOpeningHoursTest.kt:11` : `` `24/7 is always open` `` → `` `24-7 is always open` `` ;
   `:engine-core:compileTestKotlin` passe et les 65 tests des lots 2-4 tournent.
2. ✅ `TrekTool` : `TrekFacts(days - 1, …)` et `if (near == null && n < days) withoutLodging++` —
   exactement la sémantique « nombre de nuits / nuits sans hébergement trouvé » demandée.
3. ✅ `routeDurationFr` supprimée d'`AssistantRouteCards2027.kt` ; `git grep` confirme zéro
   référence restante dans tout le projet.

### Corrections à faire

Aucune.

### Exigences conformes (vérifiées une à une)

- Lot 2 : GhostSplits.kt + TrekPackingList.kt + RouteDifficulty.kt + IntervalTrackPlan.kt créés seuls,
  4 messages de commit exacts ; corrections Fil 1 appliquées (nom sans « : » ; kilomètres complets +
  reste partiel avec sa distance réelle, test 4,4 km) ; tests verts.
- Lot 3 : OsmOpeningHours (signature exacte, sous-ensemble complet, null si incompris, 10 tests dont
  les 8 cas demandés) ; OsmPathSurface (listes exactes, règles null/track/footway/cycleway/residential,
  labelFr, 7 tests) ; HikingDifficultyFr (6 correspondances mot pour mot, null si inconnu, 3 tests) ;
  3 commits exacts.
- Lot 4 : WaterNeed (0,5 L/h, +0,25 >25 °C et +0,5 >32 °C cumulés — verrouillé par test à 35 °C,
  +0,1 L par 300 m de D+, arrondi au 0,25 L supérieur, require, 6 tests) ; DaylightMargin (signatures
  exactes, 3 textes mot pour mot, 5 tests) ; PaceFormat (« 5:42/km », « 18,5 km/h », « 1 h 05 »,
  « 45 min », « 2 j 3 h », « — », 10 tests) ; 3 commits exacts.
- Lot 5 : annulé — rien fait, conforme.
- Lot 6 : TrekTool « Eau à prévoir : X L » par étape (WaterNeed.liters(minutes/60.0, null, D+)) et
  « Matériel conseillé : … » (TrekPackingList.build(TrekFacts(days − 1, sans-hébergement, plus long
  tronçon sans eau, altitude max ou null, null, false)).joinToString(", ")) ; RouteTool
  PaceFormat.perKm/duration sans changer aucune valeur (les « min » restants sont hors classes
  indiquées : OutingTool, écho « Demandé : … ») ; AssistantRouteCards2027 remplacement exact ; 3
  commits exacts ; tests lot 6 verts.
- Transverse : fusion sans conflit, aucun fichier interdit touché, aucune APK, gate strict 0,
  draft PR #371 reste sans effet (aucune fusion ; décision d'intégration à Claude).

### Verdict

VALIDÉ : prêt à intégrer.
