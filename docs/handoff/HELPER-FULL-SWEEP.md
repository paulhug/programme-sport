# HELPER-FULL-SWEEP — relance complète (TERMINÉ, 16/11 00:05 CET) de la suite unitaire avant APK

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
| app-ui | WeekReviewJourneyTest | copilotAdoptionOpensTheCanonicalPlannedActivityAndItsStartPreview | texte « Préparer la semaine proposée » introuvable (relance : open-week-review non affiché) | échoue | stable le dimanche soir — **dépendance au jour de la semaine**, vert lundi 00:01 CET ; non corrigé (décision produit) |

## Correctifs et voisins
- `4f000f801` fix(ambition) et `504ffa4fe` fix(outdoor) : cibles vertes (OutdoorProviderContinuity 1/1, AmbitionAssistantPhraseGuard 2/2) ; voisins = lots complets Outdoor + Ambition relancés sous TZ=UTC : 696 tests, 1 échec = OutdoorTraceRestore (limite d'environnement connue).
- Relances seules des cas GLM (pour information) : AssistantDurableIntent, AssistantPlannedOccurrenceP4 ×2, AssistantEntityClarification, AssistantManualHandoff **stables** ; D37PlacementTransaction **instable** (vert seul).

## Dépendance au jour de la semaine (non bloquant APK, décision produit)
`WeekReviewJourneyTest#copilotAdoption…` : le test date tout avec `System.currentTimeMillis()` (semaine civile Europe/Paris). Relancé seul 3 fois le dimanche 15/11 entre 23:10 et 23:58 CET : rouge (la réponse du Copilote n'offre pas « Préparer la semaine proposée », ou l'entrée de revue n'est pas affichée). Relancé seul lundi 16/11 à 00:01 CET, code identique : **vert**. Le dernier soir de la semaine, la revue de la semaine en cours ne propose pas (ou plus) de semaine à préparer. Décision à prendre : le dimanche soir, la revue doit-elle proposer la semaine suivante ? (sinon le test doit fixer son horloge, ce qui est hors de cette mission). `sourceAndRecreation…` (même classe) a échoué une fois dans le lot (dimanche 23:10) puis passé seul : instable, probablement la même cause.

## Tableau final
Base `6e7ebda5d`, toutes exécutions sous `TZ=UTC`, relances seules une fois chacune.

| Module | Classe | Test | Stable / instable | Corrigé (commit) ou cause |
|---|---|---|---|---|
| app-ui | OutdoorProviderContinuityJourneyTest | disabledProviderAndPermissionLossCutTheRealTrace… | stable | **corrigé `504ffa4fe`** — position publiée après le compteur d'échantillons (course visible depuis la voie IO dédiée 318d56c32) |
| app-ui | AmbitionAssistantPhraseGuardTest | exactDraftAndInteractiveScopeGuard… | stable | **corrigé `4f000f801`** — creationInputReady publié avant la scène restaurée |
| app-ui | AmbitionMeasuredMethodsApplicationJourneyTest | aDeclaredNonTechnicalRunningDescent…AfterReopening | instable | vert seul et dans les voisins (696 tests) ; non reproduit |
| app-ui | FirstGripReferenceApplicationJourneyTest | missingGripChoosesActualProtocolAndConditions… | instable | vert seul ; non reproduit |
| app-ui | WeekReviewJourneyTest | sourceAndRecreationRetainReview… | instable | vert seul ; voir dépendance au jour de la semaine |
| app-ui | WeekReviewJourneyTest | copilotAdoptionOpensTheCanonicalPlannedActivity… | stable (dimanche soir) | dépendance au jour de la semaine, vert lundi ; décision produit |
| app-ui | AssistantDurableIntentJourneyTest | moveReplaysTheRealPlanner… | stable | attribué GLM (helper/glm-assistant) ; piste : `interpretAssistant` date la demande avec `System.currentTimeMillis()` et non l'horloge du Repository → « 15 nov. 18 h » déjà passé le 15 au soir |
| app-ui | AssistantPlannedOccurrenceP4Test | moveReplaysTheRealPlanner… | stable | attribué GLM ; même piste |
| app-ui | AssistantPlannedOccurrenceP4Test | ownMoveReceiptAllowsFreshCancellation… | stable | attribué GLM ; même piste |
| app-ui | AssistantEntityClarificationMainJourneyTest | eachAmbiguousClauseNeedsItsOwnChoice… | stable | attribué GLM |
| app-ui | AssistantManualHandoffJourneyTest | oldNavigationCannotCrossLifecycleAppLock… | stable | attribué GLM |
| app-ui | D37PlacementTransactionTest | realConditionsAndC7AdoptionReopen… | instable | attribué GLM ; « connection pool has been closed » : la surveillance d'AmbitionPlacementController survit à la fermeture de la base |
| app-ui | OutdoorTraceRestoreJourneyTest | restoredReceiptOpensTheExistingCanonicalActivity… | — | limite d'environnement connue (restauration atomique) |
| app-ui | BodyImageGenerationJourneyTest | anOldDrawFunctionCannotReport… | — | limite d'environnement connue (rendu) |
| app-ui | DigitalBodyGeometryReadinessTest | actualSilhouetteAndKnownReadings… | — | limite d'environnement connue (rendu) |

Totaux (nouvelle base, TZ=UTC) : domain/engine/data-local 3356/0 ; app-ui 4196 tests (Health 371, Outdoor 518, Planning+Training 109, Ambition 178, Assistant 459, Goal 148, Program 91, Reste 651+567+565+539), 15 échecs avant correctifs ; après correctifs : 13, dont 3 limites d'environnement, 6 attribués GLM, 3 instables, 1 dépendance au jour de la semaine.
Hors périmètre P4/P6 : verts sur cette base (lot Health 371/0).
