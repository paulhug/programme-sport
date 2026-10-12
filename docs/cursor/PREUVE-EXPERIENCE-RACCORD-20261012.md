# Santé longitudinale et journal fidèle — 12 octobre 2026

Assemblage `cursor/android-convergence-2027`. Départ vérifié : `466d4844d8f00e5d2d73351a096dcc96aedc2798`, égal au distant, arbre propre. Le HEAD de cette preuve se lit avec `git rev-parse HEAD`.

Le cycle 15 (PR #44, `54769444ab8f4257a878b820b173b96a5ff19f32`) lève la réserve de raccord de L-CL-12 et juge L-CL-13 conforme. Le défaut M1 du laboratoire (`SportHistory` / `JournalScenes` à `525746d`) n'est pas dans le produit au SHA `7568295`. L-ML-11 (`8701049`) n'est pas appliqué : comparaison dans `docs/cursor/COMPARAISON-L-ML-11-8701049.md`.

L-GK-17 et L-CL-11 ne sont pas repris. `Health2027.kt` n'est pas remplacé. L'agrégation `c987cbbc` (33 264 requêtes ramenées à 717) n'est pas retouchée. `ActivityFacts` n'est pas modifié.

## Santé — L-CL-12, SHA `6284765bf6384c76d0d0189c83305c305daa930e`

Fichiers repris : `HealthHistory.kt`, `HealthHistory2027.kt`, et leurs tests. Le Host `HealthHistoryHost2027` était déjà le bon mapping (`limited` → `TooDense`, reçu changé → `Refused`, annulation par `ensureActive`). Il n'est pas réécrit.

Ce qui s'affiche :

- la puce d'échelle est celle qui est montrée, même si le fil d'Ariane reste « Tout l'historique » ;
- une colonne incomplète est dite (« en cours », « depuis le … », « jusqu'au … ») et dessinée plus pâle ;
- l'écart avec la période précédente qui a des mesures, à partir de 3 mesures, sans chiffre inventé ; rien au jour pour une mesure seule ;
- trop dense : un bouton vers une lecture entière plus large, ou vers la dernière année, sans graphique à moitié et sans « Réessayer » qui referait le même refus ;
- archive modifiée : rien n'est perdu, un seul « Réessayer » ;
- à 200 %, les graduations restent dans le graphique et ne se recouvrent pas.

Sources, exclusions et unités restent celles du Host et de `Health2027.kt`.

## Journal — L-CL-13, SHA `b688db1502e2d6af5def7ebe5c1f6b3510b8a7b2`

`ActivityOutcome` est la présentation. La sémantique reste `ActivityFacts`. Non repris : `ActivityJournal2027`, la réécriture de recherche dans `Screens.kt`, le format « N s » à la place de `HumanDuration`, le compteur de semaine de `ProductHomeScreens` (il séparait déjà réalisées et partielles).

Ce qui s'affiche :

- accueil Entraînement : « Réalisée », « Partiellement réalisée », « Abandonnée » ; les séries faites sont dites ; le compteur de semaine ne fusionne pas une partielle dans les réalisées ; le nom passe à la ligne ;
- bilan : une séance avec des séries arrêtées dit qu'elles comptent et que la séance ne compte pas comme réalisée ; un abandon sans série dit que rien n'est compté ;
- Aujourd'hui : une partielle le dit ; « corrigée » est à côté de l'état ;
- Progrès : « N activités réalisées · M partielle(s) » ; un abandon n'entre pas dans ce compte ;
- journal : l'état des sept valeurs, et « corrigée » sur la même ligne ; le détail reprend l'état.

## Parcours LocalStore

`JournalScreenLocalStoreTest` écrit quatre séances par `SessionReducer` et `Repository` dans Room, ferme le fichier, le rouvre, puis compose `HistoryScreen` avec le `Snapshot` relu. SQLite de Robolectric, pas SQLCipher. La partielle n'est pas libellée « Réalisée ». L'abandon est « Abandonnée ». La corrigée reste « Réalisée · corrigée » et la série relue vaut 6 répétitions. `ProgressUniverse` et `TrainingHome` lisent le même snapshot : « 2 activités réalisées · 1 partielle » et « 2 séances guidées réalisées cette semaine · 1 partielle ».

## Tests exécutés sur cet hôte

JVM (`:experience-2027:test`), 0 échec :

| Suite | Résultat |
| --- | --- |
| `HealthHistoryTest` | 9/9 |
| `ActivityOutcomesTest` | 5/5 |
| `TrainingEngineTest` | 10/10 |
| `ProgressUniverseTest` | 4/4 |
| `ProgressRhythmTest` | 2/2 |
| `TodayComposerTest` | 12/12 |

Robolectric (`:app-ui:testDebugUnitTest`), SDK 34, 0 échec :

| Suite | Résultat |
| --- | --- |
| `HealthHistory2027JourneyTest` | 4/4 |
| `HealthHistoryPlatform2027Test` | 8/8 |
| `JournalScreenLocalStoreTest` | 1/1 |
| `SportJournalJourneyTest` | 6/6 |

`:app-ui:compileDebugKotlin` réussit. Ce n'est pas une APK, pas un instrumenté, pas un Galaxy.

`ActivityTimestampJourneyTest` n'est pas rejoué : il demande le SDK 36, et cet hôte a Java 17. Ce n'est pas un échec du journal.

## Niveaux

| Niveau | État |
| --- | --- |
| JVM | Les suites ci-dessus passent |
| Robolectric | Les suites ci-dessus passent, SQLite de framework |
| Compilé Android | `:app-ui:compileDebugKotlin` |
| Galaxy | Non exécuté. Liste : `docs/cursor/RECETTE-GALAXY-PRIVEE-20261012.md` |

## Limites

- L-ML-11 attend son audit. `SportHistory`, `JournalScenes`, `AssistantSportBridges` et `ActivityJournal2027` ne sont pas dans le produit.
- SQLCipher, Samsung Health, Health Connect, GPS, tuiles et Gemma réelle ne sont pas mesurés ici.
- L'émulateur n'est pas relancé. Aucune APK, aucune Release, aucune clé, aucune fusion vers `main`.
