# Relais Codex — objectifs de course libres à l'écran (après #113)

Branche `grokbot3/free-run-goals-ui`, empilée sur #113 (`f74c5762`). À recevoir **après** #113 (qui apporte
`RunningGoals.realizedObservations` et la série `GoalProgress` `realized:run`).

## Fichiers à recevoir
- `app-ui/src/main/kotlin/com/programmesport/adaptive/RunningGoalRealizedRuns.kt` (nouveau, lecture pure)
- `app-ui/src/main/kotlin/com/programmesport/adaptive/RunningGoalsScreen.kt` (bloc `RunningGoalRealizedFacts`,
  message « distance libre », message réconcilié sur les résultats libres)
- `app-ui/src/test/kotlin/com/programmesport/adaptive/RunningGoalRealizedRunsTest.kt` (10 contre-épreuves, JVM)
- `app-ui/src/test/kotlin/com/programmesport/adaptive/FreeRunGoalJourneyTest.kt` (parcours Robolectric)

## Ce qui ne change pas
Aucun stockage, journal, Coach, base, sérialisation ni règle (VMA/Cooper/Léger/récupération/éligibilité).
`RunningGoalFacts` garde sa signature (aussi utilisé par l'écran Progrès).

## Points d'attention
- Chaînes provisoires, à faire relire par Claude (tags de test : `running-goal-realized-<goalId>`).
- L'écran Progrès (`Screens.kt`) n'affiche pas encore le bloc des courses réalisées : non touché ici.
