# Reçu Grok : qualification de #106 au SHA exact `82461af4`

Qualifié le 19/10/2026 entre 00:45 et 00:48 (heure de Paris), sur la branche `grok/qualif-codex-pr106-82461af4`, depuis un arbre propre au SHA distant vérifié `82461af4a587ba1b3bebe72b944c81dd36d7b124` (`codex/convergence-android-sport54-experience-20261018`), revérifié avant la compilation, avant les tests et après. Campagne sérialisée derrière les campagnes #107 en cours (attente jusqu'à 00:45). Aucune branche Codex, Claude ou laboratoire modifiée ; aucune APK utilisateur, signature, Release ni fusion.

## Périmètre (diff `85aca20f..82461af4`, deux commits)
`b8855496` : `SportPlanner.kt` (déplacements entrants, créneaux passés), nouveau `SportPlannerHorizonPastSlotsTest`, tri des occurrences déplacées dans `PlanningAgenda.kt`, nouveau cas `PlanningDstBoundaryTest`. `82461af4` : assertions de fragment de `PlanningCivilCorrectionJourneyTest:40` et `SportConvergenceJourneyTest:114/118`. `data-local` et `androidTest` inchangés.

Note : `b8855496` n'a pas de reçu qualifiant. Sa campagne automatique a lancé app-ui sans `SPORT_TEST_JAVA_HOME` (« Android SDK 36 requires Java 21 »), erreur d'environnement de mon côté ; elle est remplacée par celle-ci.

## Résultats
| Niveau | Résultat |
|---|---|
| Compilé (strict, `--dependency-verification=strict`) | **OK** : domain-model, engine-core, experience-2027, exercise-visual-2027, data-local (principal, unitaire, androidTest), app-ui (principal, unitaire, androidTest). EXIT 0. |
| JVM | **87/87** : engine-core 70/70 (SportPlannerHorizonPastSlotsTest 14, SportPlannerTest 13, SportPlannerDstTest 17, SportPlannerCivilTimePolicyTest 8, SportReceptionLoopTest 10, SportIntegrationReadinessTest 8) ; experience-2027 17/17 (OutdoorPlanningTest 12, OutdoorPlanningBindingTest 5). |
| Robolectric (app-ui, JVM de test Java 21) | **25/26** : SportConvergenceJourneyTest 3/3, PlanningDstBoundaryTest 6/6, PlanningJourneyTest 4/4, OutdoorPlanning2027JourneyTest 12/12 ; PlanningCivilCorrectionJourneyTest 0/1 (D-824-01 et D-824-02). |
| Instrumenté Android | **Non exécuté** : `data-local` et `androidTest` inchangés depuis `85aca20f` ; aucun test instrumenté ne couvre ce diff. |
| Galaxy physique | **Non testé.** |

## Défauts relayés précédemment
- D-85A-01 (`PlanningCivilCorrectionJourneyTest:40`) : **corrigé**, la ligne 40 passe.
- D-85A-02 (`SportConvergenceJourneyTest:114/118`) : **corrigé**, 3/3.

## Nouveaux défauts démontrés (propriétaire : Codex)
La correction de la ligne 40 laisse enfin le parcours avancer, ce qui révèle deux défauts jusque-là masqués.

- **D-824-01 (test)** `PlanningCivilCorrectionJourneyTest.kt:45-46` : `performScrollTo()` sur `planning-form-time` et `planning-form-submit`, qui sont dans le `ModalBottomSheet` du formulaire (`EngagementForm2027` est une `Column` sans défilement). Échec : « Semantic Node has no parent layout with a Scroll SemanticsAction ».
- **D-824-02 (production)** `SportPlanningScreen.kt` : les états `remember` (`form`, `receipt`, `undoBefore`, `undoAfter`, `rowKey`, `move`…) sont déclarés **après** les deux retours anticipés (`current == null`, puis `ready == null`). Après chaque écriture, `current.revision` change, `computed(...)` repart de `Computed()` (valeur nulle), l'écran passe par « Calcul du planning… » et sort de la composition les états situés plus bas. Quand le calcul revient, ils sont recréés vides. L'écriture est bien faite (le cours apparaît à 03:30), mais le reçu « planning-receipt » et le bouton « Annuler la modification » disparaissent aussitôt. Pour l'utilisateur, aucune confirmation ni annulation après un ajout, une modification, un déplacement ou une fin de cours.

Témoins (branche de diagnostic `grok/diag-codex-pr106-82461af4-planning-state`, **ne qualifie pas 82461af4**) :
- `9488498f` (test seul, D-824-01 retiré) : échec à la ligne 47, « correction engagée, aucune occurrence ambiguë : toujours faux après 15000 ms ». L'arbre montre la feuille fermée et « 03:30 – 04:30, SYNTHETIC », sans reçu.
- `63d91d33` (= `9488498f` + états déclarés avant les retours anticipés, aucun autre changement) : PlanningCivilCorrectionJourneyTest 1/1, PlanningDstBoundaryTest 6/6, PlanningJourneyTest 4/4, OutdoorPlanning2027JourneyTest 12/12.

Relais reproductible :
```sh
git checkout 82461af4a587ba1b3bebe72b944c81dd36d7b124
export ANDROID_HOME=… JAVA_HOME=<jdk17> SPORT_TEST_JAVA_HOME=<jdk21>
gradle --dependency-verification=strict --no-daemon :app-ui:testDebugUnitTest --tests '*PlanningCivilCorrectionJourneyTest'
# échec ligne 45 (D-824-01) ; puis sur 9488498f échec ligne 47 (D-824-02) ; sur 63d91d33 vert
```
Correction proposée : dans les tests, retirer `performScrollTo()` des nœuds du `ModalBottomSheet` (ou rendre le formulaire défilant si c'est un choix UX, à valider avec Claude) ; dans `SportPlanningScreen`, déclarer les états d'interface avant les retours anticipés, ou garder la projection précédente pendant le recalcul. Le patch de diagnostic n'est qu'un témoin de cause.

## Non couvert
`NativeSportJournalTest` (inchangé), instrumentation du planning, #107, Galaxy physique.
