# HELPER-FULL-SWEEP — relance complète de la suite unitaire avant APK

Branche : `helper/full-sweep`, créée depuis `origin/claude/sharp-knuth-ox64hf` @ `384978f84`.
Règles : code produit seulement, aucun test modifié ; une exécution Gradle à la fois (< 40 min) ;
pas de stockage chiffré / schéma d'archive / sauvegardes / permissions / signature ; pas de fichier épinglé
par `tools/v2/quality` ; données SYNTHETIC uniquement. Hors périmètre : P4 (HealthFactsReadingTest), P6 (HealthMeasuresCaptureTest).

## Plan
1. `:domain-model:test :engine-core:test :data-local:test`
2. `:app-ui:testDebugUnitTest` par lots (chaque classe affectée au premier préfixe qui la contient) :
   Health (91 classes), Outdoor (122), Planning (19), Training (14), Ambition (54), Assistant (94), Goal (35), Program (24), Reste (565, découpé en sous-lots).
3. Chaque échec relancé seul une fois → stable / instable.
4. Échecs stables : correctif produit (budget ~25 min/cas) ou cause documentée.

## Avancement
| Lot | Statut | Tests | Échecs |
|---|---|---|---|
| domain/engine/data-local | fait (262 s) | 3356 | 0 |
| Health | fait (780 s) ; relance seule faite | 371 (3 ignorés par @Ignore existants) | 12, tous stables |
| Outdoor | en cours | | |
| Planning | à faire | | |
| Training | à faire | | |
| Ambition | à faire | | |
| Assistant | à faire | | |
| Goal | à faire | | |
| Program | à faire | | |
| Reste | à faire | | |

## Constat préalable important
La base `384978f84` **ne contient pas** `helper/narration-planning` (`e7bcefb33`), ni `helper/p9-progress` (`097d5f053`), ni le dernier doc de `helper/creation-drafts` (`2cad98215`), bien qu'annoncés fusionnés. Ils ne sont pas réintégrés ici (mission : partir du HEAD). Les échecs correspondants (Narration B5, P9, instabilités Planning) sont donc attendus sur cette base.

## Échecs relevés (au fil de l'eau)
| Module | Classe | Test | Message | Relance seule | Statut |
|---|---|---|---|---|---|
| app-ui | HealthBackfillV2PersistenceTest | aConfirmedPartialImportStillDoesNotClaimItsWholePeriod | IllegalStateException: HEALTH_IMPORT_NO_COMPLETE_FAMILY | échoue | stable — P2, confié à GLM (helper/glm-health), non traité |
| app-ui | HealthArchiveBackfillTest | interruptedPageResumesItsPersistedCursorInsteadOfRepeatingThePeriod | expected:<PAUSED> but was:<REVIEW> | échoue | stable — P1 (HELPER-HEALTH.md), en cours d'analyse |
| app-ui | HealthPlatformStoreTest | unchangedHeadsKeepTheirProjectionButUncachedLegacyHeadsStillBuild | IllegalArgumentException: Required value was null (dashboardProjection null) | échoue | stable — en cours d'analyse |
| app-ui | HealthPlatformStoreTest | importedUpdatesAndPersonalCorrectionsRebuildOnlyTheirKnownDay | Required value was null | échoue | stable — idem |
| app-ui | HealthPlatformStoreTest | committedFineSamplesRetainTheirDiscoverableMetricSourceAndDateAfterReopen | Required value was null | échoue | stable — idem |
| app-ui | HealthPlatformStoreTest | oldCompactSleepIsRebuiltOnceAndWarmReadUsesNoRawChunks | expected:<1> but was:<2> | échoue | stable — idem |
| app-ui | HealthPlatformStoreTest | anIncoherentSessionCannotPublishAFineGraphRejectedByTheExistingTimeAudit | Required value was null | échoue | stable — idem |
| app-ui | HealthPlatformStoreTest | completePersistedIntervalsAndBoundedRawSearchKeepDifferentCompletenessProofs | expected:<0> but was:<455> (lectures brutes) | échoue | stable — idem |
| app-ui | HealthFactsReadingTest | nineDaysTwoProducersSleepWeightStepsStayExact | AssertionError | échoue | stable — P4, hors périmètre (GLM) |
| app-ui | HealthFactsReadingTest | excludedWeightStaysVisibleAndNeverLatest | NullPointerException | échoue | stable — P4, hors périmètre |
| app-ui | HealthFactsReadingTest | overlappingSameProducerStepsInvalidateDayTotalHonestly | NullPointerException | échoue | stable — P4, hors périmètre |
| app-ui | HealthHistoryCatchUpJourneyTest | manualPreparationNeverReplaysTheOldAutomaticChoiceOrActiveTicket | « deux familles manuelles lues sans confirmation » faux après 30 s (relance : SQLiteDatabase already-closed) | échoue | stable — P5, confié à GLM, non traité |

Note HealthPlatformStoreTest : entre `1f57d37e5` (health-dense, 25/25) et la base, **aucun** fichier de `data-local`, ni `HealthDashboardReading.kt`, ni le test n'a changé (`git diff --stat 1f57d37e5 HEAD` : seul Santé touché = `HealthConnectDurableImport.kt`, constante sans effet à `false`). La régression ne vient donc pas d'une fusion de code ; piste à vérifier : dépendance à l'environnement ou à l'ordre/état partagé.

## Tableau final
_(en cours)_
