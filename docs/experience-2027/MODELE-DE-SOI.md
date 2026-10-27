# Modèle de soi — mémoire analytique, P8-A

Moteur en lecture seule. Branche `grokbot/p8a-modele-de-soi-2027`, issue #186, dépendante de la PR #183 (`479bc504`). Le code mesuré est `cef8bb7e6c976fe8d39736e9b41d2f2cbd10eab0`. Aucun écran, aucune écriture, aucune notification, aucun modèle distant. Codex garde le catalogue, les permissions et P4. Claude garde les cartes et le Corps numérique.

`SelfModel` ne remplace pas `Coach.build`, `Engine.contribution`, `ObservationAnalytics`, `CoachInsights`, `CoachCoverage`, `CoachPeriodization`, `AnatomicalLoad` (déjà porté par le Coach), `SportPlanner` ni `Deduplication`. Il les interroge et range leurs résultats. `Analytics.forecast` et `Analytics.e1rm` ne sont pas publiés : le premier projette des jours, le second est une estimation, pas une performance mesurée.

## Inventaire

| Moteur | Ce qu'il sait dire | Ce qu'il ne donne pas |
| --- | --- | --- |
| `Engine.contribution` | Stimulus par qualité à partir des séries, ou du sport si la séance n'a pas de série | Une habitude, une cause, une mesure musculaire |
| `ObservationAnalytics.series` | Effectif, première et dernière valeur d'une série déjà comparable | La comparabilité elle-même : le modèle de soi la décide avant |
| `Coach.build` | Séances candidates, qualités, couverture, phases, arbitrages, anatomie | Une promesse de progrès |
| `CoachInsights.needs` | Le mot du Coach sur une qualité (`Référence significative à construire`, `Qualité à ne pas laisser de côté`, `Besoin à traiter`, `Entretien à suivre`) | Le statut « Récupération prioritaire selon le modèle » n'est pas recopié. Un blocage de modèle n'est pas un diagnostic |
| `CoachCoverage` | Couverture de bibliothèque d'un objectif | Le fait que l'objectif sera atteint |
| `CoachPeriodization` | Phase et jours civils jusqu'à l'échéance, dans le fuseau déclaré | Une réussite |
| `AnatomicalLoad` | Indice logiciel et identifiants d'activités par zone | Une mesure physiologique. Le champ `physiologicalMeasurement` reste absent |
| `SportPlanner.plan(..., commitmentsOnly = true)` | Occurrences d'engagements sur la semaine civile | Si l'engagement a été « respecté » sans activité datée : le statut reste `UNRECORDED` ou `NOT_YET`, jamais un jugement |
| `Deduplication` | Même `recordId`, ou import et saisie manuelle dans la fenêtre déjà codée (120 s, 120 s de durée) | La fusion des fiches. Une seule est gardée, l'autre est citée |
| Journal | Activités observées, séries, tests, objectifs, restrictions déclarées, révisions `Entry` | Notes libres, avis médical, fréquence cardiaque des tests, mesures Santé hors fenêtre |

Observations utilisables : identité, sport, instant, fuseau, durée, distance, séries (`exercice`, `LoadKind`, kilos s'ils existent, répétitions), tests (`protocole`, valeur, `respected`, `warmupDone`, parcours plat et mesuré), objectifs, règles de restriction et leur période, engagements.

Informations manquantes, jamais remplacées par zéro : distance, durée, allure, répétitions, kilos, technique non confirmée, terrain et pente d'une sortie, conditions de test non respectées, fuseau illisible (repli UTC annoncé), mesures Santé non lues.

## Registre

Chaque `SelfFinding` porte un identifiant `sf-` + 16 hex (SHA-256 du sujet, de la période, des sources et des valeurs), un sujet, une période, des `UsedValue` (`code`, `amount` nullable, `unit`, `eventId`), des `SourceRef` (genre, identifiant, révision `Entry` si elle existe, instant), la méthode, un `SampleQuality`, des limites codées, un statut et le moteur nommé.

Statuts : `CONSTAT`, `TENDANCE_CONDITIONNELLE`, `HYPOTHESE`, `INSUFFISANT`.

Critères, dans `SelfCriteria` :

| Règle | Seuil |
| --- | --- |
| Observation isolée | 1 valeur comparable → `HYPOTHESE`, limite `NOT_A_HABIT` |
| Tendance conditionnelle | au moins 3 valeurs comparables, protocole pas incompatible |
| Constat | au moins 4 valeurs, au moins 21 jours entre la première et la dernière, dernière valeur à 28 jours ou moins de l'instant de référence, protocole identique, série monotone |
| Fraîcheur | `FRESH` si la dernière valeur a 28 jours ou moins, sinon `DATED` |
| Habitude enregistrée | une famille de sport présente sur au moins 3 semaines ISO du journal |
| Interruption | au moins 14 jours entre deux activités observées consécutives |
| Distances de course compatibles | rapport max/min ≤ 1,15 |
| Cohérence | monotone, croissante ou décroissante. Sinon `CONTRADICTORY` et `HYPOTHESE` |

La confiance n'est pas un score. Une association est dite « pas une cause ». Le décompte du journal n'est pas un jugement sur l'inactivité.

## Cas produits

Instant de référence des jeux : mercredi 4 novembre 2026, 09:00, Europe/Paris, sauf mention. Données synthétiques.

| Jeu | Entrée explicite | Statut |
| --- | --- | --- |
| Débutant | Un squat arrière, 60 kg, 5 répétitions, barre, technique confirmée, 2 novembre 2026 | `STRENGTH_SERIES` `HYPOTHESE`, répétition `ISOLATED`. Revue longue : refus de conclure |
| Régulier | 16 squats, du 16 mai 2024 au 2 novembre 2026, un tous les 60 jours, 50 kg puis +2 kg à chaque fois, 5 répétitions, barre 20 kg de tare | `CONSTAT`. Première valeur 50 kg, dernière 80 kg, effectif 16. `E1RM_NOT_PUBLISHED` |
| Machine et barre | Le même jour, barre 80 kg × 5 et presse 100 kg × 8 | Deux sujets. Aucune série ne contient 80 et 100. Phrase « pas les mêmes kilos » |
| Contradiction | 80, 50, 90, 40 kg, même protocole | `HYPOTHESE`, cohérence `CONTRADICTORY` |
| Course | 4 sorties de 5 km, allures calculées ; 1 sortie `recovery` ; 4 tests `run_5k` admis (échauffement, respect, piste plate et mesurée), 1 500 s puis 1 440 s | Sorties : `TENDANCE_CONDITIONNELLE`, `TERRAIN_UNKNOWN`. Récupération : `INSUFFISANT`, `RECOVERY_NOT_A_TEST`. Tests : `CONSTAT`, 300 s/km puis 288 s/km |
| Distance absente | Course de 1 800 s, distance nulle | `DISTANCE_ABSENT`. L'allure vaut `absent`, pas 0 |
| Fréquence | 6 activités de 2024 à 2026, run, strength, swim, bike, trous de plus de 14 jours | `CONSTAT` du décompte. Familles bike, run, strength, swim. Limite `JOURNAL_SILENCE_IS_NOT_INACTIVITY`. Pas de jugement |
| Objectifs | Course et jambes avec échéances, préhension sans activité, un squat et une course | Arbitrage `CoachPeriodization`. Préhension `INSUFFISANT`, `LITTLE_EXPOSURE`. Aucune promesse |
| Correction | 6 squats comparables, puis un seul, puis aucun | Les cinq premiers identifiants disparaissent. `STRENGTH_SERIES` est à recalculer. Le squat restant est `HYPOTHESE`. La chaîne suivante retire `sq-5` |
| Doublon | Import et saisie manuelle, même nom de source et même `recordId` ; une autre saisie le lendemain | Règle `SAME_SOURCE`. Gardé : `man`. Écarté : `imp`. L'autre séance reste |
| Fuseau | Lundi 2 novembre 2026 00:30 Europe/Paris, puis le même instant en America/New_York. Semaine du 23 octobre 2026. Cours du lundi 18:00 tenu | Semaine civile `2026-11-02` à Paris, `2026-10-26` à New York. La semaine du 19 octobre 2026 ne dure pas 7 × 86 400 000 ms (heure d'hiver). Engagement `RESPECTED` |
| Santé | Mesure 81,25 kg dans la fenêtre, 66,66 kg dehors, activité Santé, note et avis médical | Sans grant, ou si `assistantHealthAccess` est faux : aucune de ces valeurs dans le rapport. Fenêtre ouverte : 81,25 est lu, 66,66 ne l'est pas. Changer 81,25 sans le lire ne change pas les constats |

Les propositions (`DATA_COMPLETION`, `RESTRICTION_CHECK`, `GOAL_REVIEW`) ont `executes = false`, `confirmation = P4_REQUIRED`, `authority = Codex-P4`. Rien n'est enregistré. `persisted` et `writes` restent faux. `scheduled` reste faux : pas de tâche, pas de notification.

## Révision

`SelfModel.revise` relit les deux journaux. Il sépare les preuves dont l'identifiant tient encore, les fiches modifiées, les sources disparues, les apparues, les méthodes à recalculer et les tendances dont le statut baisse ou disparaît. `chain` enchaîne des révisions successives. Le graphe `FindingDependency` relie chaque identifiant de source aux constats qui s'en servent.

L'empreinte ignore les notes et les valeurs Santé non lues. Une valeur Santé modifiée hors fenêtre n'est pas lue : les constats restent identiques, et le rapport ne contient pas le nouveau nombre. Ce n'est pas un oubli de détection. C'est la règle de ne pas lire.

Dédoublonnage, dans cet ordre : `Deduplication.sameSource` ; puis `Deduplication.candidates` seulement entre un import et une saisie manuelle. On garde la fiche corrigée s'il y en a une seule, sinon la saisie manuelle s'il y en a une seule, sinon le plus petit identifiant. Les fiches écartées ne sont pas fusionnées.

## Contrats

Pour Codex (catalogue, cartes vivantes, P4) et Claude (Corps, questions) :

- `QualityContract` : historique d'une qualité, effectif, statut, pourquoi. Moteur `Engine.contribution`.
- `ExerciseContract` : évolution d'un exercice, type de charge, répétitions, première et dernière valeur, identifiants comparés.
- `FrequencyContract` : activités, familles, interruptions.
- `GoalContract` : activités reliées, phase, jours, couverture.
- `RegionContract` : zone, activités du journal, `physiologicalMeasurement = null`, indice logiciel séparé.
- `TrendContract`, `ProvenanceContract`, `SelfQuestion`.
- `SelfProposal` : famille, constats justificatifs, contraintes à revérifier, confirmation exigée. Pas une autorisation.

Une adoption ultérieure, si Codex la branche sur P4, doit relire le journal. Un ancien constat n'est pas une autorisation.

## Qualification (SHA mesuré `cef8bb7e`)

JDK 17.0.20.1. Gradle 9.6.0. `./gradlew :engine-core:test`. `BUILD SUCCESSFUL`, exit 0, en 26 s. `compileKotlin` et `compileTestKotlin` étaient à jour pour ce SHA. La tâche `test` a été exécutée.

| Catégorie | Résultat |
| --- | --- |
| Compilation | Exit 0. Modules `engine-core` seulement : `experience-2027` et `app-ui` ne sont pas modifiés |
| JVM `engine-core` | **205 suites, 1751 tests, 0 échec, 0 erreur, 0 ignoré**. Dernier XML `2026-10-27T10:18:25.666Z`. `SelfModelTest` 14, horodaté `2026-10-27T10:18:23.641Z` |
| Robolectric | non lancé |
| Instrumentation | non lancée |

Sur ce SHA, 4 000 activités synthétiques : `P8a perf activites=4000 ms=178 memoireDeltaOctets=490928`. Le delta est une lecture après GC, bruitée, sans seuil. 178 ms ne justifient pas un cache. Le second appel est égal au premier.

## Limites

Pas de score de forme. Pas de VO2max, de masse, de poids projeté, de chrono futur. Pas de diagnostic de fatigue, de blessure ou de récupération. Une douleur n'entre que comme restriction déclarée, avec sa période. Les notes, l'avis médical et la fréquence cardiaque ne sont pas recopiés. Au-delà de la fenêtre de consentement, la Santé n'est pas lue. Un inconnu reste absent. Les sorties sans parcours décrit ne dépassent pas une tendance conditionnelle. Deux charges de types différents ne sont pas additionnées. Le décompte d'un journal silencieux n'est pas une inactivité. Aucune mémoire durable à côté du journal. Aucun cache.
