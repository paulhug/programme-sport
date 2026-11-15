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
