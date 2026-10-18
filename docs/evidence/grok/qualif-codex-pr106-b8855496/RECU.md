# Reçu de qualification — PR #106 @ b8855496

SHA testé : `b8855496fb32f990a96d20981aea28d1422291c3` (tête distante vérifiée par `git ls-remote` à 00:06 et à 00:32, Europe/Paris), arbre propre, aucune modification du code Codex.
Statut : **remplacé** par `82461af4` (tête de la #106 à 00:45), qualifié séparément. Ce reçu ne qualifie pas `82461af4`.

Diff par rapport à `85aca20f` : `SportPlanner.kt` (report labo #28, déplacements entrants et créneaux passés), `SportPlannerHorizonPastSlotsTest.kt` (nouveau), `PlanningAgenda.kt` (tri par `movedTo?.startAt`), `PlanningDstBoundaryTest.kt` (+1 test), une note de preuves.

| Niveau | Résultat |
|---|---|
| Compilé (strict, `--dependency-verification=strict`, JDK 17) | OK, 13 tâches de compilation main/test/androidTest |
| JVM `engine-core` (6 classes SportPlanner/réception) | 70/70, dont SportPlannerHorizonPastSlotsTest 14/14 |
| JVM `experience-2027` (OutdoorPlanning*) | 17/17 |
| Robolectric `app-ui` (JDK 17) | PlanningDstBoundaryTest 6/6 (dont le nouveau test), OutdoorPlanning2027JourneyTest 12/12 ; PlanningCivilCorrectionJourneyTest 0/1 ; PlanningJourneyTest et SportConvergenceJourneyTest non exécutés (environnement : Robolectric SDK 36 exige Java 21) |
| Instrumenté Android | non exécuté (SHA remplacé avant cette étape) |
| Galaxy physique | non testé |

## Classement de l'échec
- `PlanningCivilCorrectionJourneyTest.existingAmbiguousCourseCanBeCorrectedWithoutChoosingAnOffsetOrCreatingAnActivity` : **hérité** de `85aca20f` (même échec dans la campagne 85aca20f), non introduit par `b8855496`. Le texte affiché contient bien « heure répétée », mais `assertTextContains` sans `substring = true` exige l'égalité. Défaut d'assertion du test, déjà traité par Codex dans `82461af4` (« Corriger les assertions de fragments Compose »).
- `PlanningJourneyTest`, `SportConvergenceJourneyTest` : erreur d'environnement (JDK 17), pas un défaut produit. Non relancés sous JDK 21 sur ce SHA, puisque `82461af4` les couvre.

Aucun nouveau défaut démontré sur `b8855496`.
