# Revue GLM du lot 4 de Grok (repris par Mistral) — branche grok/lot4

Une section `## TOUR N` par cycle. Verdict en dernière ligne de chaque section.

## TOUR 1 — 21/11/2026

Commit relu : `origin/grok/lot4` = `0a7f987eb` (« Vérification finale lot 4 : TOUS LES LOTS TERMINÉS »),
fusionné par fast-forward sans conflit depuis `origin/claude/sharp-knuth-ox64hf` = `9b0a3c025`.

### Compilation et tests (sorties réelles)

- `:engine-core:compileKotlin` → **BUILD SUCCESSFUL** ; `:app-ui:compileDebugKotlin` → **ÉCHEC**, erreur
  exacte du compilateur :
  `e: file:///...app-ui/src/main/kotlin/com/programmesport/adaptive/Today2027.kt:749:80 Unresolved reference 'actionFr' on receiver of type 'Hero.Session'.`
  → **les tests app-ui du lot n'ont pas pu être lancés** (la compilation précède l'exécution).
- `:engine-core:test` (suite entière) → 3 293 tests, **12 échecs, tous préexistants et étrangers au lot**
  (le lot ne modifie aucun fichier engine-core/connectors — diff ci-dessous) :
  - 4 échecs régionaux connus de cet environnement Windows (privilège symlink), re-prouvés identiques
    sur le commit de base le 20/11 (RegionalMapTest, RegionalOfflineStyleTest, RegionalOpenMapTilesTest,
    RegionalVectorDownloadTest) ;
  - 8 échecs du stockage chiffré « Fichier temporaire privé indisponible » (IllegalStateException
    d'environnement) : BackupBundleTest ×1, StagedEntriesReadTest ×4, StreamingBackupTest ×3.
- `:connectors:testDebugUnitTest` → **BUILD SUCCESSFUL, 0 échec**.
- `python3 tools/v2/quality/gate.py --strict` → « 0 erreur(s), 0 avertissement(s) », **code de sortie 0**.
- **Java disponible : OpenJDK 17.0.20 (Temurin) — Java 21 absent.** Robolectric SDK 36 exige Java 21 :
  sans contournement, `NavigationRoutesTest` et `RecetteGalaxyRegressionTest` (tous deux `@Config(sdk=[36])`)
  **ne peuvent pas être exécutés dans cet environnement** ; à lancer sur CI. Les autres classes ciblées du
  lot sont `sdk=[34]` et s'exécuteront ici dès que la compilation sera réparée.
- `git diff origin/claude/sharp-knuth-ox64hf...origin/grok/lot4 --stat` : 11 fichiers — Today2027.kt,
  DigitalBody2027.kt, RoutePlanner.kt, SettingsScreen.kt, Health2027.kt, TrainingHome2027.kt,
  3 nouveaux tests (TodaySessionCardCollapseTest, DigitalBodyHalfSheetTest, SortieLibrePlannerTest),
  OutdoorDepartureRetentionTest (1 ligne, mise à jour autorisée par la tâche 16), REPORT-GROK.md.
  Rien sous tools/v2, docs/evidence, AndroidManifest, stockage chiffré, schémas, signature. Aucun hôte
  réseau ajouté.

### Corrections à faire (une par ligne)

1. **[BLOQUANT — la compilation d'app-ui échoue]** `app-ui/src/main/kotlin/com/programmesport/adaptive/Today2027.kt`
   ligne 749 : le bouton replié fait `Text(hero.actionFr)`, mais `Hero.Session`
   (`experience-2027/src/main/kotlin/com/programmesport/experience/today/TodayModel.kt`, lignes 213-228)
   **n'a pas de propriété `actionFr`** (seul `Hero.Start` en a une) — message exact :
   `Unresolved reference 'actionFr' on receiver of type 'Hero.Session'`. Remplace ligne 749
   `Text(hero.actionFr)` par `Text(if (hero.live != null) "Reprendre la séance" else "Démarrer")` :
   « Démarrer » est le libellé exigé par la recette (tâche 14 : « bouton Démarrer ») et par
   `TodaySessionCardCollapseTest` (`assertTextContains("Démarrer")`), et le cas « séance en cours » garde
   le libellé déjà utilisé par le bouton déplié (ligne 768).

Après correction, commit « Correction revue tour 1 : point 1 » puis push sur `grok/lot4` : je relancerai
la compilation, la sélection de tests app-ui demandée (8 classes + les classes des fichiers modifiés
`*Today*`, `*RoutePlanner*`, `*Settings*`, `*Training*`, `*DigitalBody*`), connectors, engine-core et le gate.

### Exigences conformes (vérifiées une à une)

- Tâche 14 : carte de séance repliable ; repliée = titre (`today-session-title`) + durée
  (`today-session-duration`) + bouton principal + « Voir le détail » ; dépliée = détail complet +
  « Replier » ; état mémorisé pendant la session par séance (`TodaySessionCardMemory`, RAM seule, clé
  planId, dépliée par défaut = comportement d'avant) ; test Robolectric dédié présent — seul le libellé
  du bouton replié casse la compilation (point 1).
- Tâche 15 : fiche région à mi-hauteur (`fillMaxHeight` retiré du LazyColumn, feuille
  `skipPartiallyExpanded = false`) ; la surbrillance reste tant que la fiche est ouverte ET après sa
  fermeture jusqu'à un autre toucher (`closeSheet = { closedFor = region }` ne remet pas la sélection à
  zéro ; seule l'ouverture d'une autre région la change) ; test `DigitalBodyHalfSheetTest` présent.
- Tâche 16 : sans parcours, le bouton `recording-start` devient « Sortie libre » (OutdoorStart.
  FREE_TITLE_FR) **actif** et démarre l'enregistrement sans itinéraire (`enterOuting()`), « Commencer »
  (et le libellé de reprise) gardés quand un parcours existe ; phrase d'aide mise à jour ;
  `OutdoorDepartureRetentionTest` mis à jour « Commencer » → « Sortie libre » **sans retirer la
  vérification d'accès à l'enregistrement** (assertExists conservé) ; `SortieLibrePlannerTest` vérifie
  bouton actif + ouverture de l'écran de démarrage d'enregistrement.
- Tâche 17 : 3 écrans relus (Réglages, Entraînement, Santé) ; constats (> 3 gestes / jargon) et les
  5 corrections avant → après listés dans REPORT-GROK.md ; chaînes assertées par des tests vérifiées
  non modifiées (« Test brut du modèle » explicitement préservé pour RecetteGalaxyRegressionTest) ;
  les testTags des libellés changés sont inchangés.
- Rapport Mistral honnête : suites Gradle explicitement déléguées à GLM/CI (pas de JDK chez lui) ;
  la vérification finale le confirme.
- Aucun test existant affaibli ni assertion retirée (le seul test existant modifié est celui que la
  tâche 16 autorise, à une ligne près).

### Verdict

À CORRIGER : 1 point.
