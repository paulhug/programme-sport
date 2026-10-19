# Checkpoint L-CL-21 — Accueil Santé terminé (14 octobre 2026)

## Mission et périmètre

- Terminer en un lot l'accueil Santé de la bêta 0.46 : H6 à H11 du [diagnostic §5 ter](../../design/DIAGNOSTIC-BETA-046-REEL.md).
- Garder H1 à H5 (L-CL-20, `3bacf32`).
- Vérifier que la tête ne dit « attend » que lorsqu'un aperçu attend vraiment.
- Vérifier la cohérence entre l'accueil, le détail et Progrès.
- Hors périmètre : connecteurs, politiques de synchronisation, stockage, branches Android de Cursor. Aucun de ces éléments n'est modifié.

## Travail produit (implémentation Experience, pas d'intégration Android)

Détail et raisons : [diagnostic §5 quater](../../design/DIAGNOSTIC-BETA-046-REEL.md). Raccords : [HANDOFF §2 quater](../../cursor/HANDOFF-CLAUDE-BETA-REELLE.md).

| Point | Réponse |
| --- | --- |
| H1 (reprise) | État de lecture typé (`SourceRead`) ; « attend » seulement pour `REVIEW` ; inconnu = silence daté, sans cause |
| H6 | Lignes datées sans source ; source une fois par groupe, et sous le titre du détail |
| H7 | « Température cutanée minimale / maximale fournie » |
| H8 | Courbe du poids arrêtée 3 jours après sa dernière pesée si elle a plus de 7 jours ; note : source, « aucune pesée depuis… », origine de la valeur plus récente |
| H9 | « N mesures sans nouvelles » ; mention médicale unique en bas de page |
| H10 | « Tout voir » par groupe ; « Autres familles » seulement pour les familles absentes |
| H11 | Surtitre du détail = famille ; source neutre |

## Tests exécutés

| Contrôle | Niveau | Résultat |
| --- | --- | --- |
| Santé `:experience-2027` (`HealthEngineTest` 27, `HealthBriefTest` 5, `HealthSyncTest` 8, `HealthUniverseTest` 18, `HealthHistoryTest` 9) | JVM (Gradle) | 67 / 67 |
| dont nouveaux : `theHeadlineNamesOnlyTheReadCauseThatIsKnown` (8 états + inconnu, texte libre, aucun, mixte, données du jour), `theWeightCurveStopsAtItsLastWeighInAndSaysSo`, `aHomeLineAndTheDetailItOpensTellTheSameFact`, `catalogueLabelsSpeakToThePerson`, `theBasisCountsQuietMeasuresNotTheReadNote` | JVM | verts |
| `Health2027JourneyTest` + `HealthSync2027JourneyTest`, dont 3 nouveaux parcours : accueil réel (silence daté, source une fois, courbe arrêtée, mention unique, « Tout voir », même valeur et même source dans le détail), 320 dp × 200 %, accueil vide | banc desktop (`compose-check.sh journeys`) | 21 / 21 |
| Compilation Android `:app-ui:compileDebugUnitTestKotlin` | Gradle | OK |
| `harness.sh test` (`CLEAN=1`, deux passages) | JVM | 388 / 388 |
| `:experience-2027` complet | JVM (Gradle) | 200 / 200 |
| Non-régression Robolectric `*Health*`, `*2027*`, `*Today*`, `*Sync*`, `*Capacit*`, `*Observation*` | Robolectric SDK 34 | 231 cas, 37 ignorés, 1 échec : `ProductChartGapsTest`, **préexistant** (rouge sur la base `d843a02` et aux lots L-CL-18 à L-CL-20) |
| Banc complet `compose-check.sh journeys` | banc desktop | 63 / 63 (60 + 3 nouveaux) |
| Rendus `compose-check.sh render` (archive de démonstration très fournie) : 430 dp clair et sombre, 320 dp × 200 % | banc desktop | relus. Quatre défauts trouvés et corrigés (en-tête, brief, grande valeur, majuscule après deux-points) : [diagnostic §5 quater](../../design/DIAGNOSTIC-BETA-046-REEL.md). Captures non versionnées |
| Robolectric de `Health2027JourneyTest` | — | **non exécuté** : `samsungTest`, compilé seulement avec le SDK Samsung |
| Galaxy, police Samsung, TalkBack parlé | — | **non exécuté** |

## Branches de Cursor relues (sans fusion)

- `cursor/health-home-restore-bf5f` (`5e253f9`) et son admission `cursor/admit-ux-76-77-bf5f` (`cb42826`) ajoutent `HealthHomeRestorationTest`.
  - Ce test n'emploie que `health-home-fine-heart`, `health-metric-title`, `health-back` et `health-home-headline`, tous gardés.
- `cursor/session-change-bf5f` (`2aab24c`) raccorde « Changer ma séance ». Ses fichiers ne recoupent pas ceux de ce lot.
- Aucun commit Cursor depuis `a5a76cb` ne touche `HealthHome.kt`, `Health2027.kt`, `HealthBrief2027.kt`, `HealthReading2027.kt` ni `Health2027JourneyTest.kt`.

## Restes et dépendances

- Cursor :
  - `PERMISSION` depuis `SyncFacts` ;
  - `syncGlance` (N3) ;
  - vérifications Galaxy (HANDOFF §2 quater).
- P2 : un seul nom par famille (« Cœur » sur l'accueil, « Cardio » sur la page de famille).
- Progrès lit le journal confirmé, Santé l'archive reçue : règle *lue / confirmée* (S2), à dire à l'écran par Cursor.
