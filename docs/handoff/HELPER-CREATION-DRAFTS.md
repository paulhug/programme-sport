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
