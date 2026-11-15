# HELPER-FULL-SWEEP — relance complète de la suite unitaire avant APK

Branche : `helper/full-sweep`, **rebasée** (21:27 CET) sur `origin/claude/sharp-knuth-ox64hf` @ `6e7ebda5d`
(contient `53b602b54` : narration-planning, P9 `e2355b136`, creation-drafts, glm-health P2/P4, P1/P2/P5 de Claude).
Toutes les exécutions Gradle sont préfixées `TZ=UTC`. Un test qui n'échoue qu'hors UTC est classé « défaut fuseau, non bloquant APK ».
Règles : code produit seulement, aucun test modifié ; une exécution Gradle à la fois (< 40 min) ; INTERDITS inchangés.

## Lots (nouvelle base)
Chaque classe app-ui est affectée au premier préfixe qu'elle contient (Health, Outdoor, Planning, Training, Ambition, Assistant, Goal, Program), le reste (565 classes) en 4 sous-lots.

| Lot | Statut | Tests | Échecs |
|---|---|---|---|
| domain/engine/data-local | fait (213 s) | 3356 | 0 |
| Health (91 classes) | fait (1392 s, recompilation complète) | 371 (3 @Ignore existants) | 0 |
| Outdoor (122 classes) | fait (235 s) | 518 | 2 |
| Planning + Training (33 classes) | fait (285 s) | 109 | 0 |
| Ambition (54 classes) | fait (214 s) | 178 | 2 |
| Assistant (94 classes) | fait (324 s) | 459 | 5 |
| Goal (35 classes) | fait (249 s) | 148 | 0 |
| Program (24 classes) | fait (171 s) | 91 | 0 |
| Reste 00 (145 classes) | fait (801 s) | 651 | 3 |
| Reste 01 (140 classes) | fait (631 s) | 567 (7 @Ignore existants) | 1 |
| Reste 02 (140 classes) | fait (624 s) | 565 | 0 |
| Reste 03 | en cours (relancé 22:46 CET : le 1er essai a lancé par erreur toute la suite app-ui faute de fichier de lot, arrêté à 30 min sans résultat exploitable) | | |

## Défauts fuseau (non bloquants APK)
- HealthPlatformStoreTest (6 tests, ancienne base) : `HealthDashboardProjectionStore.ensure()` enregistre la projection pour `ZoneId.systemDefault()`, le test lit en `ZoneId.of("UTC")`. Hors UTC : projection absente (« Required value was null », 455 lectures brutes). 25/25 sous `TZ=UTC`.

## Note — ancienne base `384978f84` (obsolète)
core 3356/0 ; Health 371/12 (P1, P2, P4, P5 + 6 fuseau) ; Outdoor 518/1 (OutdoorTraceRestore, env.) ; Planning+Training 109/4 (3 instables, 1 stable, corrigés par narration-planning absent) ; Ambition 178/2 ; Assistant 459/4 ; Goal 148/0.
Pistes relevées alors, à revérifier sur la nouvelle base :
- AssistantPlannedOccurrenceP4Test / AssistantDurableIntentJourneyTest « Cette proposition a déjà été confirmée ou retirée » : `interpretAssistant` date la demande avec `System.currentTimeMillis()` au lieu de l'horloge du Repository ; le 15/11 au soir, « déplace au 15 novembre à 18 h » est déjà passé → aucune revue proposée (bombe de date).
- AmbitionAssistantPhraseGuardTest : `AmbitionAtelierController.publish()` publie `creationInputReady` avant la scène restaurée (course entre fils).

## Échecs (nouvelle base)
| Module | Classe | Test | Message | Relance seule | Statut |
|---|---|---|---|---|---|
| app-ui | OutdoorProviderContinuityJourneyTest | disabledProviderAndPermissionLossCutTheRealTrace… | NullPointerException (l. 91, position vide) | échoue | stable — **corrigé `504ffa4fe`** (position publiée avant le compteur d'échantillons ; course révélée par la voie IO dédiée de 318d56c32) |
| app-ui | OutdoorTraceRestoreJourneyTest | restoredReceiptOpensTheExistingCanonicalActivity… | Restauration atomique non disponible sur cet hôte | — | limite d'environnement connue |
| app-ui | AmbitionMeasuredMethodsApplicationJourneyTest | aDeclaredNonTechnicalRunningDescent…AfterReopening | assertion d'un nœud ambition-… | passe | instable (vert seul et dans le lot de voisins Outdoor+Ambition) |
| app-ui | AmbitionAssistantPhraseGuardTest | exactDraftAndInteractiveScopeGuard… | expected « Je veux faire 20 tractions » but was « » | échoue | stable — **corrigé `4f000f801`** (scène restaurée publiée avant creationInputReady) |
| app-ui | AssistantDurableIntentJourneyTest | moveReplaysTheRealPlanner… | « Cette proposition a déjà été confirmée ou retirée. » | — | attribué GLM (helper/glm-assistant) ; piste transmise : bombe de date, voir note |
| app-ui | AssistantPlannedOccurrenceP4Test | moveReplaysTheRealPlanner… | idem | — | attribué GLM (helper/glm-assistant) ; piste transmise : bombe de date, voir note |
| app-ui | AssistantPlannedOccurrenceP4Test | ownMoveReceiptAllowsFreshCancellation… | idem | — | attribué GLM (helper/glm-assistant) ; piste transmise : bombe de date, voir note |
| app-ui | AssistantEntityClarificationMainJourneyTest | eachAmbiguousClauseNeedsItsOwnChoice… | action-card-prepared faux après 30 s | — | attribué GLM (helper/glm-assistant) |
| app-ui | AssistantManualHandoffJourneyTest | oldNavigationCannotCrossLifecycleAppLock… | AssertionError | — | attribué GLM (helper/glm-assistant) |
| app-ui | D37PlacementTransactionTest | realConditionsAndC7AdoptionReopenThenPlaceOneExactActivityAndUndo | IllegalStateException: connection pool has been closed | — | attribué GLM (helper/glm-assistant) |
| app-ui | BodyImageGenerationJourneyTest | anOldDrawFunctionCannotReportIntoAnEqualButDistinctSource… | « current source software commit » faux après 15 s | — | limite d'environnement connue (rendu BodyImage) |
| app-ui | DigitalBodyGeometryReadinessTest | actualSilhouetteAndKnownReadingsAreDrawnBeforeAtlasWork… | « raster really drawn while atlas work is held » faux après 20 s | — | limite d'environnement connue (rendu DigitalBody) |
| app-ui | FirstGripReferenceApplicationJourneyTest | missingGripChoosesActualProtocolAndConditions… | performScrollTo : nœud ambition-… introuvable | passe | instable (vert seul) |
| app-ui | WeekReviewJourneyTest | sourceAndRecreationRetainReviewAndJournalCorrectionReplacesDisplayedFacts | open-week-review non affiché | passe | instable (vert seul) |
| app-ui | WeekReviewJourneyTest | copilotAdoptionOpensTheCanonicalPlannedActivityAndItsStartPreview | texte « Préparer la semaine … » introuvable | échoue | stable — analyse en cours |

## Correctifs et voisins
- `4f000f801` fix(ambition) et `504ffa4fe` fix(outdoor) : cibles vertes (OutdoorProviderContinuity 1/1, AmbitionAssistantPhraseGuard 2/2) ; voisins = lots complets Outdoor + Ambition relancés sous TZ=UTC : 696 tests, 1 échec = OutdoorTraceRestore (limite d'environnement connue).
- Relances seules des cas GLM (pour information) : AssistantDurableIntent, AssistantPlannedOccurrenceP4 ×2, AssistantEntityClarification, AssistantManualHandoff **stables** ; D37PlacementTransaction **instable** (vert seul).

## Tableau final
_(en cours)_
