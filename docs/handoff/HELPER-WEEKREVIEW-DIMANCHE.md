# HELPER — revue de semaine du dimanche soir (helper/weekreview-dimanche)

Base : origin/claude/sharp-knuth-ox64hf @ 72438ea50. Code produit uniquement, aucun test modifié.

## Avancement

- 16/11 04:15 (Paris) : branche créée, lecture du code (SelfLife.sundayReviewOf, SundayChapter.proposal, WeekActions.prepare). Trace temporaire (non commitée) en cours.
- 16/11 04:55 (Paris) : échec reproduit sans modifier le test (horloge du processus avancée au dimanche 15/11 23:30 Paris par libfaketime, test inchangé), cause trouvée, deux correctifs commités (`b6bceaa7a`, WeekActions). Vérification des voisins en cours.
- 16/11 04:45 (Paris) : vérifications terminées, tout vert sous TZ=UTC et TZ=Europe/Paris, et dimanche soir simulé (voir ci-dessous).

## Cas : WeekReviewJourneyTest#copilotAdoptionOpensTheCanonicalPlannedActivityAndItsStartPreview (dimanche soir)

### Reproduction (test non modifié)
- Le test date tout avec `System.currentTimeMillis()`. Pour le placer un dimanche soir sans le modifier, le processus Gradle/JVM est lancé sous libfaketime (compilé dans /workspace/tmp, hors dépôt) :
  `TZ=UTC FAKETIME="@2026-11-15 22:30:00" FAKETIME_DONT_FAKE_MONOTONIC=1 LD_PRELOAD=…/libfaketime.so.1 ./gradlew --no-daemon -q :app-ui:testDebugUnitTest --tests '*WeekReviewJourneyTest' …`
  (horodatage du rapport JUnit : 2026-11-15T22:30:00Z = dimanche 23 h 30 Paris).
- Base 72438ea50 : 7 tests, 1 échec, le même que dans la relance complète : « Préparer la semaine proposée » introuvable (WeekReviewJourneyTest.kt:87).
- Trace temporaire (TmpSundayTraceTest dans engine-core, jamais commitée, supprimée) avec les réglages SYNTHETIC du test (Europe/Paris, 60 min/jour, fenêtre 00:00–23:59, objectif course) : le moteur n'est PAS en cause.
  | Horodatage (Paris) | Semaine revue | Proposition | `WeekActions.prepare` |
  |---|---|---|---|
  | sam. 14/11 22:00 | 02/11 → 09/11 | 09/11 → 16/11 | 1 séance le 14/11 22:00 |
  | dim. 15/11 10:00 | 09/11 → 16/11 | 16/11 → 23/11 | 1 séance le 16/11 00:00 |
  | dim. 15/11 22:00 | 09/11 → 16/11 | 16/11 → 23/11 | 1 séance le 16/11 00:00 |
  | dim. 15/11 23:30 | 09/11 → 16/11 | 16/11 → 23/11 | 1 séance le 16/11 00:00 |
  | lun. 16/11 00:01 | 09/11 → 16/11 | 16/11 → 23/11 | 1 séance le 16/11 00:30 |
  Le dimanche, la proposition et la préparation visent déjà la semaine suivante.

### Cause
- La revue (SelfLife.sundayReviewOf) porte sur la semaine qui se termine : du lundi au samedi, c'est la semaine précédente ; le dimanche, c'est la semaine civile en cours.
- « Interroger le Copilote sur cette semaine » envoie « Fais la revue de ma semaine » avec la période revue. Dans `AssistantIntentOrchestrator.resolve`, le raccourci « bilan de cette semaine » (prévu pour la question de Jour/Planning sur la semaine civile en cours) se déclenche quand la période choisie est la semaine civile courante. Le dimanche, la période revue est justement cette semaine-là : la réponse devenait une intention de lecture avec une seule action « Lire le bilan de ma semaine » (qui rouvre la revue), sans « Préparer la semaine proposée ». Les autres jours, la période revue (semaine précédente) ne correspond pas : la réponse passe par le catalogue et garde ses actions. D'où : rouge tout le dimanche (jour civil Europe/Paris), vert dès lundi 00:00.
- (Le symptôme « open-week-review non affiché » vu une fois dans la relance n'est pas reproduit ici : 7/7 dans toutes les exécutions ci-dessous.)

### Correctifs (code produit uniquement)
1. `b6bceaa7a` — app-ui `AssistantIntentOrchestrator.capability` : quand la période choisie est exactement la semaine revue par le rapport (`periodFrom` … `periodUntil - 1`), la réponse garde, après « Lire le bilan de ma semaine », les actions de la revue (« Préparer la semaine proposée », « Comparer deux hypothèses au planning », « Modifier mes disponibilités », activités). Toute autre portée (question de Jour sur la semaine en cours, un vendredi par exemple ; question sans contexte) garde l'action unique de lecture, comme l'exige AssistantCapabilityReviewTest.
2. `77a4ee252` — engine-core `WeekActions.prepare` : si la proposition porte sur la semaine en cours et qu'il n'y reste aucun jour planifiable (aucun début de 30 min dans la fenêtre déclarée, sur un jour gardé par le budget hebdomadaire, à partir de maintenant), la préparation porte sur la semaine suivante, lundi 00:00 → lundi suivant 00:00 dans le fuseau déclaré (`Settings.timeZoneId` via le chapitre, jamais le fuseau système). Le début n'est jamais antérieur à maintenant : rien n'est rempli rétroactivement. Trace temporaire (budget lun.–ven. seulement) : sam. 14/11 23:40 → semaine du 16/11 (1 séance lun. 16/11 00:00) ; ven. 13/11 12:00 → semaine en cours inchangée (ven. 13/11 12:00) ; dim. 15/11 22:00 → semaine du 16/11.
   La proposition textuelle du chapitre (SundayChapter) n'est pas modifiée : le dimanche elle vise déjà la semaine suivante ; changer sa période en semaine aurait demandé de revoir sa mise en cache (SelfMemory, borne de validité), hors du budget de ce cas.

### Tests relancés (après correctifs)
| Classe | TZ=UTC | TZ=Europe/Paris |
|---|---|---|
| WeekReviewJourneyTest (lundi 16/11, horloge réelle) | 7/7 | 7/7 |
| WeekReviewJourneyTest, dimanche 15/11 22:00 Paris simulé | 7/7 | — |
| WeekReviewJourneyTest, dimanche 15/11 23:30 Paris simulé | 7/7 | 7/7 |
| WeekAdoptionDistinctIdentityTransactionTest | 1/1 | 1/1 |
| WeeklyActionsP4Test | 7/7 | 7/7 |
| AssistantCapabilityReviewTest | 6/6 | 6/6 |
| ProactiveCoachFactsTest | 9/9 | 9/9 |
| AssistantScreenQuestionsTest | 3/3 | 3/3 |
| AssistantPanelCallbacksTest (attrapé par *Assistant*Week*) | 1/1 | 1/1 |
| engine-core SelfModelTest, B, C, D, E, ERestrictions | 14, 11, 11, 5, 7, 3 : 51/51 | 51/51 |
| engine-core CapabilityCatalogTest | 12/12 | 12/12 |
| engine-core WeeklyCapabilityTest | 5/5 | 5/5 |
| engine-core CompositeWeekPreparationJourneyTest | 8/8 | 8/8 |
| engine-core ConversationUnderstandingTest, ContinuationRoutingTest | 9/9, 1/1 | 9/9, 1/1 |
Aucune classe nommée WeekActions* ni SundayChapter* n'existe ; les classes de la semaine les plus proches sont listées ci-dessus.

### Résultat
Corrigé. Aucun test modifié.

## Lots optionnels (TZ=UTC, lundi 16/11 entre 04:47 et 05:13 Paris, horloge réelle, branche avec les deux correctifs)
Filtre `--tests '*.<Préfixe>*'` (classes dont le nom commence par le préfixe), un lot Gradle à la fois.
| Lot | Classes | Tests | Échecs |
|---|---|---|---|
| Ambition* | 47 | 151 | 0 |
| Planning* | 18 | 53 | 0 (dont PlanningJournalCourseJourneyTest 2/2, non traité ici) |
| Week* | 8 | 35 | 0 |
| Today* | 3 | 5 | 0 |
| Coach* | 14 | 51 | 0 |
Aucun échec, donc aucune relance seule ni correctif supplémentaire.

## Tableau final
| Classe | Test | Stable/instable | Corrigé ou cause |
|---|---|---|---|
| WeekReviewJourneyTest | copilotAdoptionOpensTheCanonicalPlannedActivityAndItsStartPreview | stable (tout le dimanche, jour civil Europe/Paris) | Corrigé : `b6bceaa7a` (orchestrateur : la période revue garde les actions de la revue) ; `77a4ee252` (préparation sur la semaine suivante quand la semaine en cours n'a plus de jour planifiable) |

Terminé.
