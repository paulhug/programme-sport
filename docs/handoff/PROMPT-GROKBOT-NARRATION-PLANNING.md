Décisions Claude sur ta mission helper/creation-drafts (fusionnée dans claude/sharp-knuth-ox64hf) :
1. CreationNavigation, threeSkippedQuestions : proposition validée. (a) Découpe aussi « et <verbe d'objectif> » comme une virgule ; (b) lis « courir/course D km en T » comme un objectif PACE sans départ, cible T/D, exercise = run ; la question start-run existante s'applique. Mets à jour le corpus ProgramSheetCorpusTest seulement en AJOUTANT les nouveaux cas, sans retirer ni assouplir les cas existants.
2. Brouillon du bilan (B6 FinishedCorrection et B7 test 2) : le brouillon vit en mémoire vive, jamais dans un Bundle. Donne au contenu du Dialog de TrainingRecapHost son propre VolatileUiStateHost, adossé à navigationMemory.sessionUiState("recap-dialog", id) ou équivalent, pour que rotation, recréation et réouverture du même bilan retrouvent le brouillon. « Annuler » explicite efface ce brouillon. Vérifie FinishedCorrectionJourneyTest 3/3, RecapCorrectionRevisionTest 2/2 et les voisins (TrainingRecapReadJourneyTest, RetiredCorrectionDraftsMainJourneyTest, CorrectionTimerLifecycleJourneyTest).

Fais ces deux points en PARTIE 0, sur la branche helper/narration-planning, avant la suite.

Mission (repo paulhug/programme-sport).

Pars de origin/claude/sharp-knuth-ox64hf (HEAD actuel) et crée la branche helper/narration-planning. Pousse régulièrement sur cette branche, et sur aucune autre. Tu corriges le code produit, jamais les tests : aucun test affaibli, ignoré, ralenti ou supprimé.

PARTIE 1 — NarrationPayloadPrivacyTest (2 tests, B5)
- withdrawingHealthRemovesAPublicSceneBodyNarrativeAndStillAllowsPublicBarbellFacts
- aLateOldRequestCannotFillTheNewSlotAfterWithdrawalAndReopening
Constat de Claude, avec des traces System.err dans rememberScopedNarration (ScopedNarrationHost.kt) : après le retrait Santé, le composant se recompose une fois (allowed=false). Ensuite, le changement de « facts » fait dans runOnIdle ne provoque plus AUCUNE recomposition : rememberScopedNarration n'est même plus appelé, et calls reste à 1. Trouve pourquoi la composition cesse de se recomposer. Pistes : lifecycle.currentStateFlow.collectAsState, LaunchedEffect(slot) qui se termine quand allowed=false, état de lecture dans CompositionLocalProvider. Suspect historique : 61e49f3ce (clés slot/lifecycle).

PARTIE 2 — instabilités de planification après rotation
PlanningSourceReturnJourneyTest et PlanningCardOwnershipJourneyTest échouent au hasard, un ou deux tests à chaque passage, y compris sur une base ancienne. Échecs typiques après restoration.emulateSavedInstanceStateRestore() : planning-move-time, planning-move-submit, planning-cancel-keep, planning-goal-selection-stale ou planning-selection-stale introuvables. Les fiches de SportPlanningScreen.kt s'ouvrent maintenant entièrement dépliées (skipPartiallyExpanded=true) : CardOwnership est passé à 5/5, et SourceReturn n'a plus qu'un échec par passage au lieu de deux. Rends la restauration de ces fiches déterministe côté produit (état rememberSaveable de move, moveSelection, la confirmation d'annulation et les sélections de ligne ou d'objectif, réapparition de la fiche après recréation). Valide en lançant chaque classe 3 fois de suite : 0 échec attendu.

PARTIE 3 — autres instabilités relevées en CI (run 173)
- PlanningJournalCourseJourneyTest#explicitCourseChoicePersistsThenCorrectionAndDeletionRestoreBothCourses : après « Enregistrer » une activité, le reçu garde activityEditor=true. changeWeek (SportPlanningScreen.kt) ignore alors en silence « Semaine suivante », et la semaine reste « Du 9 nov. au 15 nov. ». Le test passe ou échoue selon le moment où le reçu se ferme. Rends l'état déterministe côté produit.
- PlanningMoveDraftOwnershipJourneyTest#aCompletedMoveCannotCloseTheNewerDateAndTimeDraft : rouge en CI, vert en local.
- OutdoorTraceConsultationRaceTest#aNewRecordingStartedAfterHistoryIoBeforeItsMainCallbackCannotBeReplacedByThatHistorySelection : « Synthetic caller continuation was not dispatched », intermittent.
- Programs2027PlatformJourneyTest#catalogSeedsTheRealGoalAndRequestsTheExactBenchmarkWithAContextualReturn : rouge en CI, vert en local.

Commande, une seule exécution Gradle à la fois :
./gradlew -q :app-ui:testDebugUnitTest --tests '*NomDeLaClasse' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process

Relance aussi PlanningUndoReceiptJourneyTest, PlanningJournalCourseJourneyTest et NarrationSettingsRevocationTest pour vérifier qu'ils restent verts. Documente dans docs/handoff/HELPER-NARRATION-PLANNING.md : la cause, le correctif, les tests relancés et le résultat.

INTERDITS :
- toucher au stockage chiffré, aux schémas, aux sauvegardes, aux permissions ou à la signature ;
- modifier les fichiers épinglés par tools/v2/quality (Brief2027, Chapters2027, Health2027, Ask2027, Surfaces2027) ;
- mettre des données de santé personnelles dans les sorties ;
- pousser ailleurs que sur helper/narration-planning.

Préviens quand c'est terminé.
