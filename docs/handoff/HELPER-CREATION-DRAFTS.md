# HELPER-CREATION-DRAFTS — brouillons de création (branche helper/creation-drafts)

Base : `origin/claude/sharp-knuth-ox64hf` = `ea79e991d`. Règles : code produit uniquement, aucun test modifié,
aucun stockage chiffré / schéma / sauvegarde / permission / signature, aucun fichier épinglé par
`tools/v2/quality` (Ask2027, Brief2027, Chapters2027, Health2027, Surfaces2027). Données : jeux SYNTHETIC des tests.

Commande (une classe à la fois) :
`./gradlew -q :app-ui:testDebugUnitTest --tests '*<Classe>' --max-workers=2 -Dorg.gradle.jvmargs=-Xmx5g -Pkotlin.compiler.execution.strategy=in-process`

## 1. État exact sur la base (`ea79e991d`), chaque classe lancée seule

Les classes en `@Config(sdk=[34,36])` comptent chaque test deux fois.

| Classe | Tests | Échecs | Test(s) en échec et message |
|---|---|---|---|
| CreationNavigationApplicationJourneyTest | 7 | 1 | `threeSkippedQuestionsStaySkippedAfterClosingAndActivityRecreation` : `performScrollTo()` — aucun nœud « Passer cette question » (l. 141) |
| GoalDraftFormsJourneyTest | 8 (2 SDK) | 2 | `free distance can return change distance restore and save the retained target once` (SDK 34 et 36) : « Nom de l’objectif » vaut `Course libre · 8 km` au lieu de `Course personnelle` après restauration (l. 105) |
| FinishedCorrectionJourneyTest | 3 | 1 | `leavingAndReopeningTheSameRecapKeepsUnsubmittedValuesButExplicitCancelStartsAgainFromTheSource` : « brouillon retrouvé dans le même bilan : toujours faux après 30000 ms » |
| AmbitionDeclarationCreationApplicationJourneyTest | 3 | 1 | `theFirstDeclarationIsCreatedEditedDeletedUndoneThenExplicitlyChosenAndAdoptedWithoutAProfileGoal` : « source draft restored without its P4 review : toujours faux après 20000 ms » |
| AmbitionDeclarations2027Test | 1 | 0 | (vert) |
| AmbitionDeclarationReferenceApplicationJourneyTest | 1 | 0 | (vert) |
| CalibrationJourneyTest | 3 | 1 | `loadedReferenceRequiresExplicitAvailableChargesAndRetainsTotalBarConvention` : `assertExists` — aucun nœud « 60 kg au total, barre comprise » |
| CalibrationIntegrationTest | 1 | 0 | (vert) |
| RecapCorrectionRevisionTest | 2 | 2 | `anOlderRenderedCorrectionCannotOverwriteANewerRecordedCorrection` : « ancienne révision refusée : toujours faux après 15000 ms » ; `aPublishedConcurrentCorrectionPreservesTheDraftThroughRecreationAndReloadRequiresAChoice` : aucun nœud `training-correction-conflict` |
| SessionRecoveryJourneyTest | 3 | 1 | `anUnknownRunningRestNeverRestartsOrAdvancesUntilThePersonChoosesTheCanonicalNextAction` : `assertDoesNotExist` — un nœud `training-extend` (« +30 s ») est présent |

## 2. Causes et correctifs

### SessionRecoveryJourneyTest — « +30 s » sur un repos au temps inconnu — CORRIGÉ (`d3632ed74`)

- **Constaté** : après le changement d'origine (BOOT_COUNT 41 → 42), la carte de reprise affiche
  « Repos restant inconnu » mais le bouton `training-extend` (« +30 s ») reste proposé.
- **Cause** : `Training2027Host.kt` mémorisait la scène sur `remember(s, restrictions)` avec une sonde
  `ProbeClock(System.currentTimeMillis(), SystemClock.elapsedRealtime(), vm.boot())` lue au premier rendu.
  Le redémarrage ne change pas la séance : la scène n'était pas recalculée et la garde de `577fbd4d0`
  (`LiveSessions.scene`, extend seulement si le restant est connu) lisait l'ancienne origine 41, alors que
  la carte de reprise lit `runtime.clock` sondé toutes les 250 ms (origine 42). Deux horloges pour un même écran.
- **Correctif** : la sonde de la scène vient de `runtime.clock.now()` (la même horloge que la carte de reprise)
  et la scène est recalculée quand `clock.boot` change (`remember(s, restrictions, probeOrigin)`). Aucun test modifié.
- **Résultat** : SessionRecoveryJourneyTest 2/3 → **3/3**.

### GoalDraftFormsJourneyTest — nom de l'objectif perdu après restauration — CORRIGÉ (`42df2054f`)

- **Constaté** (traces temporaires, retirées) : avant la restauration, `RunningGoalEditor` tient bien
  « Course personnelle » / « 40:00 » ; après `emulateSavedInstanceStateRestore()`, l'étape 2 repart de zéro
  (`name = Course libre · 8 km`, cible vide). L'instantané RAM de `session.fields` restauré contenait la distance
  (8 km) mais pas l'entrée du `rememberSaveableStateHolder` « custom-running-target ».
- **Cause** : `VolatileUiStateHost` capture via `snapshotFlow { registry.performSave() }`. Le changement `chosen`
  relance la lecture AVANT la composition de l'enfant du holder ; l'enfant revient ensuite sans qu'aucun état
  lu ne change, donc aucune nouvelle capture, et la lecture faite à la destruction est déjà vide (`{}`), donc ignorée.
  L'instantané gardait la version antérieure, sans l'étape 2.
- **Correctif** (`VolatileUiStateHost.kt`, aucun test modifié) :
  1. après chaque émission, attente d'une frame puis relecture unique (compteur interne) : les champs montés par
     ce changement sont capturés et désormais observés ; une relecture identique n'émet rien (pas de boucle) ;
  2. un fournisseur dans le registre englobant capture ce registre au moment de la sauvegarde englobante
     (Activity, hôte volatil parent, StateRestorationTester), quand les champs sont encore attachés. Il renvoie
     `null` : aucune valeur n'entre dans le registre parent ni dans un Bundle (contrat « RAM uniquement » conservé).
- **Résultat** : GoalDraftFormsJourneyTest 6/8 → **8/8** (SDK 34 et 36). Une exécution intermédiaire (fournisseur
  seul) avait eu un `AppNotIdleException` isolé sur SDK 34 d'un autre test ; non reproduit avec le correctif final.

### FinishedCorrectionJourneyTest (B6) — brouillon de correction non retrouvé en rouvrant le bilan — NON CORRIGÉ (arrêt au budget)

- **Constaté** : `leavingAndReopeningTheSameRecapKeepsUnsubmittedValuesButExplicitCancelStartsAgainFromTheSource` :
  après « Fermer » puis réouverture par `training-home-recent-<id>`, le bilan s'affiche sans l'éditeur
  `training-correct-load-input` (30 s). Les deux autres tests de la classe sont verts.
- **Investigation** (traces temporaires dans `VolatileUiStateHost` / `TrainingRecap2027`, retirées) :
  le bilan est bien hébergé dans `VolatileUiStateHost(navigationMemory.sessionUiState("recap", id))` et la mémoire
  RAM n'est pas effacée à la fermeture (aucun `clear()` entre fermeture et réouverture) ; la réouverture restaure
  un instantané de 9 entrées. Le correctif `42df2054f` (capture des champs montés après la dernière lecture) ne suffit
  pas : la classe reste à 2/3 après lui. Piste restante : l'éditeur (`editing` = `rememberSaveable(report.sessionId)`
  et les champs `ownedSetInputSaver`) vit dans le contenu d'un `Dialog` (`TrainingRecapHost` → `Dialog`) ; la
  clé positionnelle restaurée à la réouverture ne correspond peut-être plus à celle de l'éditeur, ou la valeur
  `editing` capturée est celle d'avant l'ouverture. Non tranché dans le budget de ~25 min par cas.
- **Aucun changement produit** pour ce cas. À reprendre avec une trace des clés `editing` capturées/restaurées.

### AmbitionDeclarationCreationApplicationJourneyTest (B5) — brouillon de déclaration non restauré — CORRIGÉ (`84a23a4ec`)

- **Constaté** : après `scenario.recreate()`, la feuille revient à « 1 · AMBITION » (phrase) au lieu de
  l'éditeur de déclaration : `ambition-declaration-prepare` absent (« source draft restored without its P4 review »).
- **Cause** : `AmbitionAtelier2027` remet `detailedCreation = false` dans un `LaunchedEffect(compactCreation,
  phraseEditable, currentStep, confirmed)`, relancé à CHAQUE nouvelle composition. Ce garde-fou (« une nouvelle
  ouverture de Créer n'est pas redirigée par un ancien onglet avancé restauré ») s'appliquait aussi à la recréation
  d'Activity de la même ouverture : la vue détaillée restaurée était refermée.
- **Correctif** : `MainActivity` compte les ouvertures réelles (`ambitionOpening`, `ambitionOpenSeen` en
  `rememberSaveable` : une recréation garde la même ouverture) et le passe en `openingId` ; l'atelier mémorise
  l'ouverture et l'étape déjà traitées et ne remet la vue compacte que sur une nouvelle ouverture ou un vrai
  changement d'étape. `openingId = null` (appelants de test directs) garde l'ancien comportement. Fichiers non épinglés.
- **Résultat** : AmbitionDeclarationCreationApplicationJourneyTest 2/3 → **3/3**.

### CreationNavigationApplicationJourneyTest — `threeSkippedQuestions` — ARRÊTÉ : décision produit requise

- **Constaté** : avec la phrase SYNTHETIC du test « Je veux faire 20 tractions, courir 10 km en 45 minutes et perdre 5 kg »,
  le test clique trois fois « Passer cette question » ; la 3ᵉ question n'existe pas (l. 141, aucun nœud).
- **Cause** (lecture du code, `engine-core` `ProgramSheet.parse` / `CatalogMatch` / `ProgramReferences.questions`) :
  1. les questions proposées sont : expérience (phrase sans niveau) → `start-pullup` (20 tractions sans départ) →
     rien d'autre. « perdre 5 kg » donne un objectif Poids sans cible (le motif n'accepte que 2–3 chiffres), donc
     sans question ;
  2. l'objectif course est perdu : « courir 10 km en 45 minutes » n'a pas d'allure « /km » (seul cas `PACE`), et
     `CatalogMatch` ne relie pas « courir » à l'exercice `run` (« Course facile » : « course » est dans `VAGUE`,
     les autres clés sont `run`/`easy run`). En plus, « … et perdre 5 kg » n'est pas découpé (seules les virgules
     devant un verbe le sont) : si `run` était trouvé, « 5 kg » ferait de la course un objectif `LIFT` en kg ;
  3. même lue comme `DISTANCE`/`TIME` (exercice `run`), la course ne produit aucune question : `ProgramReferences.questions`
     n'en pose que pour `LIFT`, `REPS`, `PACE` et `BODY_WEIGHT` avec cible.
- **Pourquoi arrêté** : faire passer le test impose de décider comment l'app lit « courir D km en T min » : objectif
  d'allure (`PACE`, cible T/D = 4:30/km, question « Course : quelle est ton allure habituelle ? »), ou objectif
  distance/temps avec une NOUVELLE question de départ. C'est un choix de lecture et de libellé (moteur `engine-core`,
  corpus `ProgramSheetCorpusTest`), pas une restauration de brouillon. Aucun changement produit fait pour ce cas.
- **Proposition** à valider : (a) découper aussi « et <verbe d'objectif> » ; (b) lire « courir/course D km en T » comme
  `PACE` sans départ, cible T/D, `exercise = run` ; la question `start-run` existante s'applique alors.

### CalibrationJourneyTest (B1) — charges disponibles perdues après « Modifier les charges disponibles » — CORRIGÉ (`70376e4ad`)

- **Constaté** (traces temporaires, retirées) : les charges saisies (60 kg / 20 kg) sont bien dans le formulaire ;
  après l'aller-retour vers le matériel, `CalibrationForm` est recomposé avec un état neuf (autre identifiant
  `rememberSaveable`, exercice par défaut, charges vides). Le retour depuis la fiche d'exercice, lui, fonctionne.
- **Cause** : le matériel ouvert depuis la calibration change le propriétaire modal (`calibration:` → `equipment:bar20`).
  `LaunchedEffect(modalOwner)` appelle alors `modalUiState.clear()`, qui incrémente la révision de `VolatileUiStateHost`.
  Cette révision est dans `key(memory, owner)`, donc dans la clé de hachage composite de **chaque** `rememberSaveable`
  descendant. L'enfant `screenStates.SaveableStateProvider("calibration")` avait bien sauvegardé ses champs, mais sous
  les clés de l'ancienne révision : au retour, plus rien ne correspond et le formulaire repart vide. Le chemin
  « fiche d'exercice » ne change pas de propriétaire, donc pas de révision, donc pas de perte.
- **Correctif** (`MainActivity.kt`, non épinglé ; pas de nouvel hôte autour de la calibration) : le matériel ouvert
  depuis la calibration garde le propriétaire `calibration:` (pas de `clear()` à l'aller ni au retour) ; chaque
  ouverture de ce sous-formulaire est enveloppée dans `key(calibrationEquipmentOpening)` (compteur incrémenté à chaque
  ouverture) pour qu'une saisie de matériel abandonnée ne soit jamais restaurée dans l'ouverture suivante. Fermer
  la calibration change toujours de propriétaire et efface tout. Un premier essai qui ne sautait que le `clear()` du
  retour restait rouge (la révision avait déjà changé à l'aller), ce qui confirme la cause.
- **Résultat** : CalibrationJourneyTest 2/3 → **3/3**.

### RecapCorrectionRevisionTest (B7) — test 1 CORRIGÉ (`58a5fa95f`), test 2 ARRÊTÉ (choix de conception)

**Test 1 `anOlderRenderedCorrectionCannotOverwriteANewerRecordedCorrection`**
- **Cause** : le bilan affiché reste sur l'ancienne révision ; « Enregistrer » ne faisait **rien** car
  `CorrectionEditor.editable()` exige `sessionCurrent(session)`. Aucune écriture (correct), mais aucun message : le
  test attend un refus explicite (`vm.message != null`).
- **Correctif** (`TrainingPages2027.kt`, non épinglé) : paramètre optionnel `refuseStale` ; si l'éditeur est attaché,
  le geste courant, pas occupé, sans conflit, mais la source périmée, le bouton appelle `refuseStale(résultat)`.
  `TrainingRecap2027` le relie à `saveCorrection` ; l'hôte (`TrainingRecapHost`) revérifie `sourceCurrent(s)` et
  affiche « Cette série ou ce bilan a changé… » **sans écrire**. Le brouillon (9) reste affiché.
- **Résultat** : test 1 rouge → **vert** (run `dbg7`, puis confirmé dans les régressions ci-dessous).

**Test 2 `aPublishedConcurrentCorrectionPreservesTheDraftThroughRecreationAndReloadRequiresAChoice`**
- **Constaté** (traces temporaires, retirées) : avant la recréation, le conflit est bien affiché (`conflict=true`,
  brouillon 9, source 12). Après `StateRestorationTester.emulateSavedInstanceStateRestore()`, `editing` (l'éditeur
  ouvert) revient à `null` : l'éditeur n'est plus là, d'où l'absence de `training-correction-conflict` (l. 122).
- **Cause** : `TrainingRecapHost` affiche le bilan dans un `Dialog`. La fenêtre du Dialog fournit son **propre**
  `LocalSaveableStateRegistry` (identifiant différent de celui de l'hôte, tracé), adossé au SavedStateRegistry de la
  fenêtre, pas au registre englobant. Le testeur ne sauvegarde/restaure que le registre englobant ; le registre du
  Dialog repart vide.
- **Essai non retenu** : re-fournir le registre englobant dans le Dialog (`CompositionLocalProvider(LocalSaveableStateRegistry
  provides enclosingRegistry)` dans `TrainingRecapHost`). Résultat : FinishedCorrectionJourneyTest 2/3 → **0/3** (les
  rotations réelles d'Activity reposent sur le registre de la fenêtre du Dialog) et le test 1 B7 régresse (brouillon
  remis à 8). Annulé, rien n'est poussé.
- **Pourquoi arrêté** : faire passer ce test demande de décider où vit le brouillon du bilan : registre de la fenêtre
  du Dialog (actuel ; il passe par le Bundle de l'Activity, et contourne le `VolatileUiStateHost(sessionUiState("recap", …))`
  de `MainActivity`) ou mémoire RAM du `VolatileUiStateHost` (cohérent avec la règle « jamais dans un Bundle », mais il
  faut alors que l'hôte volatil capte aussi la sous-composition du Dialog pendant les rotations). C'est la même piste
  que **B6** (FinishedCorrection : brouillon perdu en rouvrant le même bilan : il vit dans le registre du Dialog, qui
  meurt avec lui). Décision produit/architecture requise ; pas de changement de test.

## 3. Non-régression (tête finale)

Fichiers produit modifiés depuis la base : `AmbitionAtelier2027.kt`, `MainActivity.kt`, `Training2027Host.kt`,
`TrainingPages2027.kt`, `VolatileUiStateHost.kt`. Classes voisines prévues :
- les 7 classes cibles, plus CalibrationIntegrationTest ;
- séance et bilan (`Training2027Host` / `TrainingPages2027`) : TrainingTimerOwnershipJourneyTest,
  CorrectionTimerLifecycleJourneyTest, RetiredCorrectionDraftsMainJourneyTest, TrainingRecapReadJourneyTest,
  CorrectionEffortInspectionJourneyTest ;
- ambition et création (`AmbitionAtelier2027` / `MainActivity`) : AmbitionAtelier2027JourneyTest,
  AmbitionAtelierDraftNavigationTest, AmbitionCreation2027JourneyTest, AmbitionAtelierReturnContinuityTest ;
- modale matériel depuis `MainActivity` : EquipmentRangeJourneyTest, LiveDraftEquipmentReturnJourneyTest ;
- hôtes `VolatileUiStateHost` (brouillons) : GoalEditorContinuityJourneyTest, GoalProgramComposerJourneyTest,
  PlanningMoveDraftOwnershipJourneyTest.

### Lot A, tête `7b36c5458`, une seule exécution Gradle pour 12 classes (`regA`)

| Classe | Résultat | Base |
|---|---|---|
| SessionRecoveryJourneyTest | 3/3 ✅ | 2/3 |
| GoalDraftFormsJourneyTest | 8/8 ✅ | 6/8 |
| FinishedCorrectionJourneyTest | 2/3 (même échec que la base, B6) | 2/3 |
| AmbitionDeclarationCreationApplicationJourneyTest | 3/3 ✅ | 2/3 |
| CreationNavigationApplicationJourneyTest | 5/7 : `threeSkippedQuestions` (attendu, décision produit) **+ `createGoesDirectlyToThePhrase…` AppNotIdle** (vert sur base) → à vérifier, voir ci-dessous | 6/7 |
| CalibrationJourneyTest | 3/3 ✅ | 2/3 |
| CalibrationIntegrationTest | 1/1 ✅ | 1/1 |
| RecapCorrectionRevisionTest | 1/2 (test 2 arrêté, décision) | 0/2 |
| TrainingTimerOwnershipJourneyTest | 2/2 ✅ | — |
| CorrectionTimerLifecycleJourneyTest | 1/1 ✅ | — |
| RetiredCorrectionDraftsMainJourneyTest | 1/1 ✅ | — |
| TrainingRecapReadJourneyTest | 2/2 ✅ | — |

#### Régression trouvée et corrigée : boucle de frames dans `VolatileUiStateHost` (`d457f431c`)
- `CreationNavigation.createGoesDirectlyToThePhraseAndManualCompositionRemainsAnExplicitAdvancedGesture` :
  AppNotIdle (« Compose did not get idle … 60 SECONDS »), **reproduit seul** sur la tête (`headCN`) ; vert seul sur la base
  (section 1) → **régression** introduite par `42df2054f`.
- Cause : la relecture « une frame après » incrémentait `structure`, lue par le même `snapshotFlow` ; comme
  `performSave()` n'est jamais égal à lui-même (`mutableStateSaver` crée un nouveau `MutableState` à chaque
  sauvegarde), chaque relecture réémettait : une frame à chaque vsync, sans fin.
- Correctif : la relecture déclenchée par `structure` capture puis s'arrête (une seule relecture par changement réel).
- Après correctif (`loopCN`) : CreationNavigation **6/7** (= base ; seul `threeSkippedQuestions`, décision produit) ;
  GoalDraftFormsJourneyTest **8/8** (le correctif d'origine tient).

### Tête finale `d457f431c` : les 7 cibles, chacune seule (`loopCN`, `fin`)

| Classe | Base | Tête finale |
|---|---|---|
| SessionRecoveryJourneyTest | 2/3 | **3/3** ✅ |
| GoalDraftFormsJourneyTest | 6/8 | **8/8** ✅ |
| FinishedCorrectionJourneyTest (B6) | 2/3 | 2/3 (inchangé, non corrigé) |
| AmbitionDeclarationCreationApplicationJourneyTest (B5) | 2/3 | **3/3** ✅ |
| CreationNavigationApplicationJourneyTest | 6/7 | 6/7 (inchangé, décision produit) |
| CalibrationJourneyTest (B1) | 2/3 | **3/3** ✅ |
| RecapCorrectionRevisionTest (B7) | 0/2 | **1/2** (test 2 : décision) |

### Classes voisines, chacune seule, tête finale
| Classe | Résultat |
|---|---|
| CalibrationIntegrationTest | 1/1 ✅ (`fin`) |
