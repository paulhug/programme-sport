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
| Outdoor | fait (241 s) | 518 | 1 (limite d'environnement connue) |
| Planning + Training (33 classes) | fait (301 s) | 109 | 4 (relance seule non encore faite) |
| Training | inclus dans le lot Planning | | |
| Ambition (54 classes) | fait (242 s) | 178 | 2 |
| Assistant (94 classes) | fait (346 s) | 459 | 4 |
| Goal | en cours (session 2) | | |
| Program | à faire | | |
| Reste | à faire | | |

## Constat préalable important
La base `384978f84` **ne contient pas** `helper/narration-planning` (`e7bcefb33`), ni `helper/p9-progress` (`097d5f053`), ni le dernier doc de `helper/creation-drafts` (`2cad98215`), bien qu'annoncés fusionnés. Ils ne sont pas réintégrés ici (mission : partir du HEAD). Les échecs correspondants (Narration B5, P9, instabilités Planning) sont donc attendus sur cette base.

## Échecs relevés (au fil de l'eau)
| Module | Classe | Test | Message | Relance seule | Statut |
|---|---|---|---|---|---|
| app-ui | HealthBackfillV2PersistenceTest | aConfirmedPartialImportStillDoesNotClaimItsWholePeriod | IllegalStateException: HEALTH_IMPORT_NO_COMPLETE_FAMILY | échoue | stable — P2, confié à GLM (helper/glm-health), non traité |
| app-ui | HealthArchiveBackfillTest | interruptedPageResumesItsPersistedCursorInsteadOfRepeatingThePeriod | expected:<PAUSED> but was:<REVIEW> | échoue | stable — P1 (HELPER-HEALTH.md), en cours d'analyse |
| app-ui | HealthPlatformStoreTest | unchangedHeadsKeepTheirProjectionButUncachedLegacyHeadsStillBuild | IllegalArgumentException: Required value was null (dashboardProjection null) | échoue | stable sous TZ=Europe/Paris — **environnement (fuseau)**, 25/25 avec TZ=UTC |
| app-ui | HealthPlatformStoreTest | importedUpdatesAndPersonalCorrectionsRebuildOnlyTheirKnownDay | Required value was null | échoue | idem, environnement (fuseau) |
| app-ui | HealthPlatformStoreTest | committedFineSamplesRetainTheirDiscoverableMetricSourceAndDateAfterReopen | Required value was null | échoue | idem, environnement (fuseau) |
| app-ui | HealthPlatformStoreTest | oldCompactSleepIsRebuiltOnceAndWarmReadUsesNoRawChunks | expected:<1> but was:<2> | échoue | idem, environnement (fuseau) |
| app-ui | HealthPlatformStoreTest | anIncoherentSessionCannotPublishAFineGraphRejectedByTheExistingTimeAudit | Required value was null | échoue | idem, environnement (fuseau) |
| app-ui | HealthPlatformStoreTest | completePersistedIntervalsAndBoundedRawSearchKeepDifferentCompletenessProofs | expected:<0> but was:<455> (lectures brutes) | échoue | idem, environnement (fuseau) |
| app-ui | HealthFactsReadingTest | nineDaysTwoProducersSleepWeightStepsStayExact | AssertionError | échoue | stable — P4, hors périmètre (GLM) |
| app-ui | HealthFactsReadingTest | excludedWeightStaysVisibleAndNeverLatest | NullPointerException | échoue | stable — P4, hors périmètre |
| app-ui | HealthFactsReadingTest | overlappingSameProducerStepsInvalidateDayTotalHonestly | NullPointerException | échoue | stable — P4, hors périmètre |
| app-ui | HealthHistoryCatchUpJourneyTest | manualPreparationNeverReplaysTheOldAutomaticChoiceOrActiveTicket | « deux familles manuelles lues sans confirmation » faux après 30 s (relance : SQLiteDatabase already-closed) | échoue | stable — P5, confié à GLM, non traité |

| app-ui | OutdoorTraceRestoreJourneyTest | restoredReceiptOpensTheExistingCanonicalActivityAndObservesItsRemoval | IllegalStateException: Restauration atomique non disponible sur cet hôte. | — | limite d'environnement connue, non traitée |

**HealthPlatformStoreTest — cause trouvée (pas de régression produit).** `HealthDashboardProjectionStore.ensure()` enregistre la projection pour `ZoneId.systemDefault()` ; les tests lisent avec `ZoneId.of("UTC")`. Sur un hôte en Europe/Paris, aucune projection n'existe pour UTC → `dashboardProjection` renvoie null (« Required value was null ») ou la lecture repart dans l'archive brute (455 lectures). Relance `TZ=UTC` de `HealthPlatformStoreTest` + `HealthArchiveBackfillTest` : **25/25** et 4/5. En production, la zone lue est la zone système : pas de bug produit. Le 25/25 de health-dense avait été mesuré sous TZ=UTC. Aucun correctif (il faudrait changer le test ou forcer TZ dans la config Gradle, ce qui touche la config de test) → décision : faire tourner la suite app-ui en `TZ=UTC` (comme samsungTest) ou rendre le test indépendant du fuseau.
HealthArchiveBackfillTest reste rouge sous UTC : P1 (attribué à Claude dans HELPER-HEALTH.md), non traité ici.

| app-ui | PlanningSourceReturnJourneyTest | courseDateMoveUsesTheVenueWallTime…AfterRotation | planning-move-time introuvable | à faire | instabilité connue — corrigée par `c818ed2b2` sur helper/narration-planning, **non fusionné** dans la base |
| app-ui | PlanningSourceReturnJourneyTest | cancellingOneOccurrenceHasOneExplicitConfirmation…SurvivesRotation | planning-cancel-keep introuvable | à faire | idem |
| app-ui | PlanningSourceReturnJourneyTest | aChangedCourseCannotRebaseAnOpenMoveTargetOntoTheNewSource | planning-move-submit introuvable | à faire | idem |
| app-ui | PlanningCardOwnershipJourneyTest | movingTheGoalToAHomonymousParent… | planning-goal-selection-stale introuvable | à faire | idem |

Note HealthPlatformStoreTest (historique) : entre `1f57d37e5` (health-dense, 25/25) et la base, **aucun** fichier de `data-local`, ni `HealthDashboardReading.kt`, ni le test n'a changé (`git diff --stat 1f57d37e5 HEAD` : seul Santé touché = `HealthConnectDurableImport.kt`, constante sans effet à `false`). La régression ne vient donc pas d'une fusion de code ; piste à vérifier : dépendance à l'environnement ou à l'ordre/état partagé.

## Point d'arrêt (session 1, ~21:25 CET)
Faits : core, Health, Outdoor, Planning+Training. Restent : Ambition (54 classes), Assistant (94), Goal (35), Program (24), Reste (565, à découper), relance seule des 4 échecs Planning. Aucun correctif produit à ce stade : tous les échecs stables relevés sont soit hors périmètre (P2/P4/P5 GLM, P1 Claude), soit d'environnement (fuseau, restauration atomique), soit déjà corrigés sur une branche non fusionnée.

## Session 2 (21:02 CET →)
Relances seules des 4 échecs Planning : 3 PlanningSourceReturn **instables** (verts seuls), PlanningCardOwnership#movingTheGoalToAHomonymousParent… **stable**.
Nouveaux échecs Ambition/Assistant en cours de tri (relances seules et correctifs en préparation, voir tableau final).

## Tableau final
_(en cours)_
