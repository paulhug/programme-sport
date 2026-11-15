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

(en cours)
