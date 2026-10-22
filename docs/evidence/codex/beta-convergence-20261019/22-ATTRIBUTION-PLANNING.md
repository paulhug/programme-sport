# Réception #127 — objectifs examinés, attribution réelle et refus typés

Base avant lot : `72f71e15bf293a30f9472e8bdd80f2a82fc15f92`. Source : `27febf1faba5454888b9d0b338831c7635e6bc4e`, PR #127. SHA livré : commit portant cette preuve, publié dans #112.

Seul le delta de #127 depuis #120 d22c283a est reçu ; aucun réimport #120. Le blob SportPlanner du socle était exactement identique à celui du donneur avant changement (9df1ff940525c49b0669386e0b10e97fd27fc421). Moteur, quatre tests et empreinte historique reçus tels quels. Binding : placedForGoalId et ordre examinedGoalIds copiés directement, nom affichable depuis l’identité réelle de l’objectif ; aucune lecture de reason ni de goalsServed pour deviner l’attribution. Les refus typés restent disponibles dans le Plan réel renvoyé par le binding, discarded demeure le repli existant. Le tri Goal.priority ne change pas : la proposition d’ordre reste non appliquée. Preuve donneur 1492 tests engine-core réussis, jamais attribuée au nouvel arbre. Ici : inspection des deltas et contrôle statique ; pas de compilation Gradle ni JUnit. Oki1 : SportPlannerGoalAttributionTest, SportPlannerWeeklyBudgetsTest, SportPlannerContradictoryExceptionsTest, WeeklyBudgetsBindingTest et parcours planning existants. Qualification Android ouverte.

Fichiers reçus (blobs et adaptations dans `provenance.json`) :

- `docs/contracts/CW-PLANNING-002-ATTRIBUTION-OBJECTIFS-CODEX-CLAUDE.md`
- `docs/contracts/CW-PLANNING-002-PROPOSITION-ORDRE-PRIORITE.md`
- `engine-core/src/main/kotlin/com/programmesport/SportPlanner.kt`
- `engine-core/src/test/kotlin/com/programmesport/SportPlannerGoalAttributionTest.kt`
- `engine-core/src/test/resources/sportplanner-decisions-d22c283a.txt`

Aucune fusion, APK, signature, Release, permission ou dépendance modifiée. Illustrations gelées. Les résultats des donneurs ne qualifient pas le nouveau SHA.
