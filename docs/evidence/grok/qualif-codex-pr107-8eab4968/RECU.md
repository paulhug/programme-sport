# Reçu de qualification Grok : PR #107 au SHA exact 8eab4968

Qualification indépendante de la tête #107 (`codex/first-pullup-assessment-20261018`), le 19/10/2026 entre 01:06 et 01:15 (heure de Paris). Déclenchée par le push de Codex qui corrige GK-107-01.

## SHA vérifiés à distance

| Objet | SHA |
|---|---|
| #107 `refs/pull/107/head`, avant la compilation (01:08) et après les tests (01:11) | `8eab4968ee14b1dfc4b4ce64618a8166c06fe003` |
| Socle #106 `refs/pull/106/head` (ancêtre) | `82461af4a587ba1b3bebe72b944c81dd36d7b124` |
| Branche de qualification (preuves seulement, aucun code modifié) | `grok/qualif-codex-pr107-8eab4968` |

Pas de branche de diagnostic pour ce SHA : tous les résultats ci-dessous viennent du SHA exact.

## Résumé

| Niveau | Résultat au SHA exact 8eab4968 |
|---|---|
| Compilé | **Oui.** Compilation stricte (`--dependency-verification=strict`) des 13 tâches domain-model, engine-core, experience-2027, exercise-visual-2027, data-local (principal, unitaire, androidTest) et app-ui (principal, unitaire, androidTest) : `EXIT 0`. |
| JVM validé | **Non.** engine-core ciblé : **59/60**. Échec : GK-107-02. |
| Robolectric validé | **Non.** app-ui ciblé : **26/28**. Échecs : GK-107-03 (#107) et D-824-01 (hérité de #106). |
| Instrumenté Android validé | **Non exécuté.** Par rapport au socle #106 @ 82461af4, #107 ne modifie ni `data-local` ni aucun test androidTest ; le diff porte sur app-ui (principal et tests unitaires), engine-core et le pack. Aucune suite instrumentée ne couvre ce parcours, et la PR n'est pas qualifiable en JVM/Robolectric. |
| Galaxy physique | **Non testé.** |

**Verdict : #107 @ 8eab4968 n'est pas qualifiée.** GK-107-01 est corrigé ; deux défauts propres à #107 restent ouverts, plus un défaut hérité du socle.

## Défauts déjà relayés : état

- **GK-107-01 (empreinte du pack) : corrigé.** `base-fr.sha256` = SHA-256 réel de `base-fr.json` = `f3a3723e…dc39` ([témoin](temoin-empreinte-gk10701.txt)). `ContentPack.load()` charge le pack : les 88 tests ciblés s'exécutent (0/88 auparavant).
- **assertTextContains sans `substring = true`** : corrigé (reçu via #106 @ 82461af4). `PlanningCivilCorrectionJourneyTest:40` passe désormais cette assertion ; `SportConvergenceJourneyTest` 3/3.
- **GK-107-04 (openPullup instable)** : pas reproduit sur cette exécution unique (FirstPullupProgramJourneyTest : les deux tests qui utilisent `openPullup` passent). Un passage ne prouve pas la stabilité ; le relais reste valable.

## Échecs au SHA exact, classés un par un

1. **GK-107-02 (#107, test non aligné sur le code, toujours ouvert)** : `FirstTrainingTest.first pullup markers build without any history and accept simple grip categories`, `FirstTrainingTest.kt:160`.
   - Témoin : `sh docs/evidence/grok/qualif-codex-pr107-8eab4968/temoin-gk10702.sh` ([sortie](temoin-gk10702.txt)).
   - Cause racine : le test attend `"N'EST PAS un test maximal"` ; `FirstAssessment.kt:118` (5a20352b) écrit `"Ce n'est pas un test maximal : …"`. Le commit de #107 a aligné l'assertion de la ligne 211 mais pas celle de la ligne 160.
   - Relais : Codex, aligner l'assertion de la ligne 160 (ou le texte, selon l'intention).
2. **GK-107-03 (#107, parcours bloqué, 3e reproduction sur 3)** : `FirstPullupProgramJourneyTest.completedAssessmentShowsActualReferenceThenReturnsToItsTestAndPrograms`, `act()` ligne 90 appelée ligne 95 : `engagement de VALIDATE : toujours faux après 15000 ms`, écran « Séance en cours », série **3/8** cette fois (1/8 puis 2/8 à 47dc6e61). `onSaved` n'est jamais appelé pour ce VALIDATE.
   - La position variable du blocage indique une course plutôt qu'une donnée du plan. Piste à vérifier, pas une conclusion : `act()` lance l'action dans `runOnIdle` et n'attend que `committed`, sans attendre que `vm.state.value.live` reflète la révision engagée ; une révision périmée serait refusée par `commitSessionCommand` sans appeler `onSaved`.
   - Relais : Codex (propriétaire du test et du runtime).
3. **D-824-01 (hérité du socle #106 @ 82461af4, pas de #107)** : `PlanningCivilCorrectionJourneyTest.existingAmbiguousCourseCanBeCorrectedWithoutChoosingAnOffsetOrCreatingAnActivity`, ligne 45 : `performScrollTo()` sur un nœud dans une `ModalBottomSheet` sans parent défilable. Fichiers de planning identiques à 82461af4 ; déjà relayé sur #106 avec son témoin.

## Commandes exécutées

Environnement : `JAVA_HOME=/home/box/tools/jdk21` (OpenJDK 21.0.12.1, exigé par Robolectric SDK 36), Gradle 9.6.0, `ANDROID_HOME=/home/box/android-sdk`, `--dependency-verification=strict --no-daemon`, aucun réglage de chiffrement modifié, une seule exécution.

- [`production/run.sh`](production/run.sh) : compilation stricte, puis `:engine-core:test` (FirstTraining, SportPlanner, SportPlannerDst, CivilTimePolicy, HorizonPastSlots) et `:app-ui:testDebugUnitTest` (4 FirstPullup, SportLab46Persistence, Programs2027PlatformJourney, PlanningDstBoundary, PlanningCivilCorrectionJourney, SportConvergenceJourney), soit la liste de `docs/evidence/codex/first-pullup-20261018/CHECKPOINT.md` plus Planning DST et convergence.
- Journaux : [`gradle-compile.log`](production/gradle-compile.log), [`gradle-tests.log`](production/gradle-tests.log), XML dans `production/xml/`.

Détail : SportPlannerDst 17/17, CivilTimePolicy 8/8, HorizonPastSlots 14/14, SportPlanner 13/13, FirstTraining 7/8 ; PlanningDstBoundary 6/6, FirstPullupAssessmentUi 3/3, FirstPullupFeedback 7/7, FirstPullupJournal 1/1, FirstPullupProgramJourney 2/3, Programs2027PlatformJourney 2/2, SportConvergenceJourney 3/3, SportLab46Persistence 2/2, PlanningCivilCorrectionJourney 0/1.

## Hors champ et limites

- Aucune APK utilisateur, signature Preview ou Release, ni fusion. Aucune branche Codex, Claude ou laboratoire modifiée.
- SQLCipher réel (NativeSportJournalTest) non relancé : `data-local` inchangé depuis le socle.
