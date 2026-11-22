# HELPER-NARRATION-PLANNING — partie 0 (décisions Claude), narration, instabilités de planification

**Base.** `origin/claude/sharp-knuth-ox64hf` = `384978f84` (vérifié le 15/11 après `git fetch`). Elle contient bien
la fusion de `helper/creation-drafts` (`5153f0761`, jusqu'à `34ead5d00`) ; le seul commit de `helper/creation-drafts`
absent (`2cad98215`) ne touche qu'une ligne de `HELPER-CREATION-DRAFTS.md`. La branche part donc directement de la base,
sans avance rapide. Poussée uniquement sur `helper/narration-planning`.

Règles : code produit uniquement (exception autorisée : AJOUT de cas au corpus `ProgramSheetCorpusTest`), aucun test
affaibli/ignoré/ralenti/supprimé ; aucun stockage chiffré, schéma, sauvegarde, permission, signature ; aucun fichier épinglé
par `tools/v2/quality` (Ask2027, Brief2027, Chapters2027, Health2027, Surfaces2027) ; données SYNTHETIC des tests uniquement.

Commande (une seule exécution Gradle à la fois) :
`./gradlew -q :app-ui:testDebugUnitTest --tests '*<Classe>' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`

## Partie 0.1 — CreationNavigation `threeSkippedQuestions` — CORRIGÉ (`e17a1b872`)

- **Cause** (voir HELPER-CREATION-DRAFTS) : « courir 10 km en 45 minutes » n'était lu ni comme allure (pas de « /km »)
  ni relié à `run` ; « … et perdre 5 kg » n'était pas découpé. Plus d'objectif course, donc pas de question `start-run`.
- **Correctif** (`engine-core/.../ProgramSheet.kt`, décision Claude) :
  (a) « et <verbe d'objectif> » (améliorer, faire, passer, perdre, soulever, courir, atteindre, gagner) sépare deux
  propositions comme la virgule ; (b) « courir/course D km en T » (T en min ou « 1h45 ») donne un objectif `PACE` sans
  départ, cible T/D arrondie à la seconde par km (bornes 2:30–15:00/km), `exercise = run`. La question `start-run`
  existante s'applique. La phrase du test donne : expérience → `start-pullup` → `start-run`, puis plus rien.
- **Corpus** `ProgramSheetCorpusTest` : 7 cas AJOUTÉS (10 km en 45 min → 270 s/km ; 5 km en 30 min → 360 ; 21,1 km en
  1h45 → 299 ; la phrase du test pour la course et pour les tractions ; « soulever 100 kg au squat et perdre du poids »
  pour le poids et le squat, qui montre le découpage). Aucun cas existant retiré ni modifié.
- **Résultats** : CreationNavigationApplicationJourneyTest 6/7 → **7/7** ; `:engine-core:test` complet **3180/3180**
  (dont ProgramSheetCorpusTest, ProgramReferencesTest).

## Partie 0.2 — Brouillon du bilan (B6 FinishedCorrection, B7 test 2) — CORRIGÉ (`8aa70d0c0`)

- **Cause** : le contenu du `Dialog` de `TrainingRecapHost` utilisait le registre de sauvegarde de la fenêtre du Dialog.
  Ce registre meurt avec le Dialog (fermer puis rouvrir le même bilan perdait le brouillon : B6) et n'est pas celui que
  `StateRestorationTester` sauvegarde (B7 test 2 : éditeur et conflit perdus après restauration).
- **Correctif** (décision Claude) : `TrainingRecapHost` reçoit `dialogUiState` (par défaut
  `viewModel<CentralNavigationMemory>().sessionUiState("recap-dialog", s.id)`) et enveloppe le contenu du Dialog dans
  son propre `VolatileUiStateHost`. Rien n'entre dans un Bundle (le fournisseur de l'hôte renvoie `null`). « Annuler »
  explicite (`training-correct-cancel`) appelle `discardCorrectionDraft` → `dialogUiState.clear()`.
  `VolatileUiStateHost` n'est pas modifié (le correctif de boucle de frames `d457f431c` reste intact).
- **Résultats** : FinishedCorrectionJourneyTest 2/3 → **3/3** ; RecapCorrectionRevisionTest 1/2 → **2/2** ;
  voisins TrainingRecapReadJourneyTest 2/2, RetiredCorrectionDraftsMainJourneyTest 1/1, CorrectionTimerLifecycleJourneyTest 1/1.

## Partie 1 — NarrationPayloadPrivacyTest (B5, 2 tests) — ARRÊTÉ : le test doit changer (aucun correctif produit propre)

- **État** : 2/4 sur la base et sur cette branche (les deux tests visés, `ComposeTimeoutException` après 5000 ms).
- **Constat** (traces temporaires dans `rememberScopedNarration`, retirées) : identique à Claude. Test 1 : une
  recomposition après le retrait Santé (`allowed=false`, rev r2), puis plus aucune après `facts = …`. Test 2 : r2 est
  composé, r3 jamais.
- **Cause : le harnais, pas la composition.** `compose.waitUntil` (ui-test 1.12.1, vérifié au `javap` de
  `AndroidComposeUiTestEnvironment$AndroidComposeUiTestImpl.waitUntil`) ne fait que `mainClock.advanceTimeByFrame()`
  puis `Thread.sleep(10)` en boucle : il ne vide ni la file principale Robolectric (mode PAUSED) ni les notifications
  d'application du snapshot global. Une écriture faite depuis le fil du test (`runOnIdle { facts = … }`) n'est donc
  signalée au Recomposer que par le prochain `waitForIdle` (ou la prochaine reprise d'une continuation sur le
  répartiteur de test). Après le retrait, plus rien n'attend de frame : la recomposition n'arrive jamais pendant le
  `waitUntil`. La première écriture passe parce que l'appel suivant (`assertCountEquals`, ou le `runOnIdle` suivant
  dans le test 2) attend l'inactivité avant de s'exécuter — exactement le motif « une recomposition, puis plus rien ».
  Le test « pause » passe, lui, parce que son changement arrive par un `StateFlow` dont la continuation reprend sur le
  répartiteur de test (qui envoie alors les notifications).
- **Preuve** (classe de sonde temporaire, jamais commitée, supprimée) : une copie mot pour mot du test 1, et une du
  test 2, passent dès qu'on ajoute un seul `compose.waitForIdle()` après l'écriture d'état ; toutes les assertions
  restent identiques (l'ancienne réponse reste bien confinée à son ancien emplacement, la nouvelle s'affiche).
  Les pistes `collectAsState`, fin du `LaunchedEffect(slot)`, lecture dans `CompositionLocalProvider` et `61e49f3ce`
  (qui a ajouté test et code ensemble) sont écartées : le code produit se recompose correctement dès que la
  notification est envoyée. Sur appareil (fil principal réel), le test passerait tel quel.
- **Pourquoi arrêté** : la seule façon produit de faire passer le test serait une boucle de frames ou de sondage
  permanente dans `rememberScopedNarration` (réveil à chaque vsync, le défaut corrigé par `d457f431c`) : refusé.
  **Proposition à valider** : dans les deux tests, ajouter `compose.waitForIdle()` juste après `runOnIdle { facts = … }`
  (test 1) et après le `runOnIdle { policy = … r3 }` (test 2). Aucun assouplissement : mêmes assertions, même délai.

## Cause commune des parties 2 et 3 : les fenêtres hors du « Calcul… »

`SportPlanningScreen` et `ProgramsHost` calculent leur scène avec `computed()` sur `Dispatchers.Default`, puis font un
**retour anticipé** (« Calcul du planning… », « Lecture de tes objectifs… ») tant que le résultat manque. Tout ce qui est
composé après ce retour (fiches, éditeurs) **quitte la composition** à chaque nouveau calcul : après une recréation
(première composition), après chaque écriture (nouvelle révision), et même au changement de minute (`now / 60_000`).
Ce calcul de fond n'est observé par aucun signal d'inactivité de Compose : un test (ou une personne) peut agir pendant
ce trou. Le résultat dépend donc du moment exact : c'est l'instabilité.

## Partie 2 — instabilités après rotation (PlanningSourceReturn, PlanningCardOwnership) — `c818ed2b2`

- **Correctif** : `retainedComputed()` (nouveau `RetainedComputed.kt`) garde en RAM, par `AppModel`, le dernier résultat
  de chaque calcul nommé (une entrée par calcul, jamais dans un Bundle). Exactement les mêmes clés (époque des données,
  révision, minute, fuseau, rafraîchissement, recalcul demandé) rendent exactement le même résultat dès la première
  composition ; toute autre clé recalcule comme avant. `SportPlanningScreen` l'utilise pour la projection et la semaine :
  après `emulateSavedInstanceStateRestore()` ou une rotation, les fiches (déplacement, confirmation d'annulation,
  sélections de ligne ou d'objectif) sont composées dès la restauration, avec leurs `rememberSaveable` existants.
- Complément (`9a4ca1e1e`) : la fiche de déplacement est elle aussi composée avant le retour « Calcul… » (voir
  MoveDraftOwnership plus bas).
- **Validation (code final, `--rerun`)** : 3 passages de suite de `PlanningSourceReturnJourneyTest` + `PlanningCardOwnershipJourneyTest` :
  passage 1 : 6/6 + 5/5 ; passage 2 : 6/6 + 5/5 ; passage 3 : 6/6 + 5/5 → **0 échec**.

## Partie 3 — instabilités CI (run 173)

### PlanningJournalCourseJourneyTest#explicitCourseChoice… — CORRIGÉ (`c818ed2b2`)
- **Cause** : l'éditeur d'activité était composé après le retour anticipé. L'écriture « Enregistrer » change la
  révision : l'éditeur quittait la composition avant que son reçu (`LaunchedEffect(accepted)`) ne le ferme, perdait son
  jeton de propriétaire (`rememberVolatileEditorOwner`) et revenait comme un formulaire vide avec `activityEditor=true` ;
  `changeWeek` ignorait alors « Semaine suivante ». En CI 173, la même cause donne « Enregistrer … no longer in the tree »
  (l. 111) : le changement de minute du temps réel relance le calcul pendant la saisie.
- **Correctif** : l'éditeur (qui ne dépend que de l'instantané du journal) est composé avant le calcul.
- Résultat : 2/2 (classe complète) sur la branche.

### Programs2027PlatformJourneyTest#catalogSeedsTheRealGoal… — CORRIGÉ (`0d956341f`)
- **Cause** (CI 173 : attente de 20 s dépassée l. 53, « Objectif par exercice » toujours affiché après
  l'enregistrement) : même motif dans `ProgramsHost` : l'éditeur « Viser un objectif » (`aiming`) était composé après
  le retour « Lecture de tes objectifs… ». Enregistrer l'objectif ajoute des entrées, donc un nouveau calcul ; si le
  reçu arrive pendant le trou, l'éditeur revient vide au lieu de se fermer.
- **Correctif** : l'éditeur est composé avant le calcul. Non reproduit en local (vert avant/après) ; la cause est
  établie par lecture du code et par le même mécanisme que JournalCourse.

### OutdoorTraceConsultationRaceTest#aNewRecordingStartedAfterHistoryIo… — CORRIGÉ
- **Cause** : « Synthetic caller continuation was not dispatched » = la file synthétique du test attend 5 s une
  continuation que `OutdoorRecordingRuntime.io()` n'envoie jamais, parce que son travail attend un thread de
  `Dispatchers.IO` (64 threads partagés par toute la JVM). En CI (`forkEvery 40`, de nombreux tests dans la même JVM),
  des IO bloquées laissées par d'autres tests occupent ce pool : l'enregistrement et la lecture d'historique
  attendent leur tour. **Reproduit en local** avec un test brouillon (non versionné, supprimé) qui sature d'abord
  `Dispatchers.IO` avec 80 tâches bloquantes : échec identique avant le correctif, vert après.
- **Correctif** : le journal d'enregistrement a sa propre vue `Dispatchers.IO.limitedParallelism(1)` (coroutines 1.11 :
  une vue créée ainsi n'est pas comptée dans les 64 threads partagés). Une seule voie, comme le verrou existant : les
  commandes restent sérialisées dans le même ordre.
- **Tests** : `OutdoorTraceConsultationRaceTest` 5/5, tous les `OutdoorRecording*` (Runtime 10, Service 8, SourceRace 4,
  Journey 3, OpenJourney 3, ResetAdmission 3, Binding 3, Access 2, CommandGuard 2, CommandTarget 2, AcquisitionEpoch 1,
  DiagnosticSource 1, LiveMetrics 1, WithoutNativeMap 1) : 0 échec.

### PlanningMoveDraftOwnershipJourneyTest#aCompletedMoveCannotCloseTheNewerDateAndTimeDraft — CORRIGÉ
- **Échec CI 173** (l. 84) : après la 2ᵉ confirmation, `planning-move` est toujours affiché : la confirmation a été
  refusée sans écriture (`source.current(...)` faux), donc `settled` rend la main tout de suite.
- **Cause** : deux signaux indépendants terminent une écriture : le reçu (`writeState.accepted`, publié par la
  tâche d'écriture) et le nouvel instantané (`vm.sportState`, publié plus tard par l'observateur du dépôt).
  `LaunchedEffect(completion…)` traitait le reçu dès son arrivée ; si l'instantané n'était pas encore arrivé
  (`writtenRevision != current.revision`), la continuation du brouillon plus récent (21:00) n'était pas
  rebasée sur la tête acquittée, et le reçu était **consommé** quand même : la sélection restait sur l'ancienne
  révision et la confirmation explicite suivante était refusée. En local l'instantané arrive presque toujours
  d'abord ; sous charge CI, l'ordre s'inverse.
- **Correctif** (`PlanningWriteContinuity`, `SportPlanningScreen`) : le ticket garde la révision affichée au moment de
  la confirmation (`baseRevision`). Tant que l'écran montre encore cette révision et pas celle écrite, le reçu
  attend (l'effet est déjà relancé par `current.revision`) au lieu d'être consommé contre l'ancienne tête. Une
  écriture sans effet (révision inchangée) ou une révision externe différente sont traitées comme avant, donc
  pas de blocage. En plus, la fiche de déplacement est composée **avant** le retour anticipé « Calcul… »
  (même cause commune que la partie 3) : elle ne quitte plus la composition pendant un recalcul ; tant que les
  lignes courantes ne sont pas connues, une confirmation est refusée avec le message existant, sans écriture.
- **Tests** : toutes les classes `*Planning*` (84 tests, dont MoveDraftOwnership 1/1, SourceReturn 6/6,
  CardOwnership, UndoReceipt, JournalCourse, PendingWrite, MoveRefusal, SheetReachability) : 0 échec. Non reproduit
  en local avant correctif (comme indiqué « vert en local ») ; la cause est établie par lecture de l'ordre de
  publication et par la trace CI.

## Bilan final

| Cas | État | Commit |
|---|---|---|
| 0.1 CreationNavigation `threeSkippedQuestions` | corrigé, 7/7 + engine-core 3180/3180 | `e17a1b872` |
| 0.2 Brouillon du bilan (B6, B7 test 2) | corrigé, 3/3 + 2/2 + voisins | `8aa70d0c0` |
| 1 NarrationPayloadPrivacyTest (2 tests) | **arrêté : le test doit changer** (harnais, voir partie 1) | — |
| 2 PlanningSourceReturn / PlanningCardOwnership | corrigé, 3 passages de suite sans échec | `c818ed2b2`, `9a4ca1e1e` |
| 3 PlanningJournalCourse#explicitCourseChoice… | corrigé | `c818ed2b2` |
| 3 Programs2027Platform#catalogSeedsTheRealGoal… | corrigé (cause établie par le code, non reproduit en local) | `0d956341f` |
| 3 OutdoorTraceConsultationRace#aNewRecording… | corrigé, reproduit en local par saturation de l'IO | `318d56c32` |
| 3 PlanningMoveDraftOwnership#aCompletedMove… | corrigé (ordre reçu/instantané, non reproduit en local) | `9a4ca1e1e` |

**Relances finales sur le code final** :
- toutes les classes `*Planning*` : 84/84 (dont PlanningUndoReceiptJourneyTest, PlanningJournalCourseJourneyTest) ;
- 147 classes / 566 tests voisins (`--rerun`) : tous les `Outdoor*` et les autres utilisateurs de `OutdoorRecordingRuntime`
  (ActivityFileResetOwnership, ActivityRecordNavigationIntegrity, AmbitionDraftResetOwnership, AppModelOutdoorResetRefusal,
  HealthPreviewResetOwnership, RunningOpponent, TraceDeletionReception), NarrationSettingsRevocationTest, `Programs2027*`,
  FinishedCorrection, RecapCorrectionRevision, `TrainingRecap*`, RetiredCorrectionDraftsMain, CorrectionTimerLifecycle,
  `CreationNavigation*` : **3 échecs, tous attendus** :
  - NarrationPayloadPrivacyTest ×2 : partie 1 (le test doit changer) ;
  - OutdoorTraceRestoreJourneyTest#restoredReceiptOpensTheExistingCanonicalActivityAndObservesItsRemoval
    (« Restauration atomique non disponible sur cet hôte ») : **préexistant**, déjà relevé identique sur la base dans
    HELPER-OUTDOOR-FIXES ; il touche la restauration (zone interdite), non traité.
- Aucun fichier de test ajouté ni modifié dans les commits (les sondes et le test de saturation étaient des
  brouillons non versionnés, supprimés). Aucun fichier épinglé, stockage chiffré, schéma, sauvegarde, permission
  ou signature touché.

**Décision attendue** : valider l'ajout de `compose.waitForIdle()` dans les deux tests NarrationPayloadPrivacy (partie 1).
