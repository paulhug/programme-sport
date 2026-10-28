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

## P8-B — croyances révisables

Extension de P8-A, issue #193. Branche `grokbot/p8b-modele-de-soi-2027`, brouillon vers la branche de #187 (`grokbot/p8a-modele-de-soi-2027`, HEAD de départ `25f38a8afda69eef29ae86511e02f032d11901d8`). Le code mesuré est `659b8616f954de9357c7959a405120e10ff01e0a`. P8-A n'est pas réécrit : `SelfModel`, `SelfContractMaps`, `SelfCompute` et `SelfDiff` sont étendus. `SelfLife` porte le cycle de vie et les boucles. Aucun écran, aucune écriture, aucune notification, aucun cache durable, aucun modèle distant.

La branche de Claude (`claude/ux-entrainement-20261026`, HEAD `0a3e6ee1`, contrats C-10 à C-14 du Corps numérique) n'est pas fusionnée : ce lot ne modifie pas les écrans. Les contrats ci-dessous restent lisibles par ces cartes. La branche de Codex (`codex/experience-convergence-p4-20261027`, `5222326e`) n'est pas reçue et n'est pas modifiée. #183 reste le simulateur, HEAD `479bc504`. L'adaptateur FutureArm reste à Codex.

### Cycle de vie

`SelfModel.chronicle` relit des instantanés fournis par l'appelant. Il ne garde pas d'historique à côté du journal. Les transitions sont regroupées par méthode et sujet, parce que l'identifiant `sf-` change quand les valeurs changent.

| Transition | Sens |
| --- | --- |
| `APPEARED` | Le sujet n'existait pas |
| `REINFORCED` | Rang de statut plus haut, ou même rang avec un effectif comparable plus grand |
| `WEAKENED` | Rang plus bas, ou effectif comparable plus petit, sans tomber au cas insuffisant ni à la contradiction |
| `CONTRADICTED` | La cohérence devient `CONTRADICTORY`. La contradiction est conservée |
| `RECALCULATED` | L'identifiant change, le rang ne change pas |
| `BECAME_INSUFFICIENT` | Le statut devient `INSUFFISANT`, ou le sujet n'est plus produit |
| `UNCHANGED` | Même identifiant |

Chaque transition cite les sources qui motivent le changement (`motivatedBy`) et les sources encore en preuve (`evidenceIds`). L'explication est une phrase déterministe. Ce n'est pas un score, et pas une note sur 100.

Même ensemble d'entrées, même résultat, même empreinte. Un simple réordonnancement de lecture a `dataChanged = false` et `reorderOnly = true`. Une correction du journal change l'empreinte et force le recalcul des méthodes dont une source a bougé (`SelfModel.revise`). L'empreinte ignore les notes et les valeurs Santé non lues. L'index de révision est construit une fois : la ligne canonique reste celle de P8-A.

### Comparaison, préférence, causalité

`SelfModel.comparePeriods` ne dit « tu progresses mieux ainsi » que si les six critères tiennent en même temps : durées dans un rapport ≤ 1,25, protocole identique, unité identique, même fuseau déclaré, mêmes confondants connus, au moins 4 observations de chaque côté (`SelfCriteria.SOLID_MIN_POINTS`). Sinon le statut est `INSUFFISANT`, la limite `COMPARISON_NOT_SOLID`, et la phrase est « cette organisation a été observée ». Aucune conversion d'unité. `run_5k` et `run_10k` restent deux sujets.

Une préférence est un choix des réglages (`coachPreferredPlan`, `coachPreferredQuality`, `coachPreferenceAt`). `observedHabit` reste faux. Une famille présente sur trois semaines ISO est une habitude observée, jamais une préférence écrite. Le sommeil ou la récupération n'est lu que si `HealthGate` l'admet, avec la limite `NOT_A_RECOVERY_DIAGNOSIS`. Hors fenêtre, ou si `assistantHealthAccess` est faux, la valeur n'apparaît pas.

### Débrief et boucles

Le débrief d'une séance isolée sans fait supplémentaire reste un seul constat, comme en P8-A. Des constats s'ajoutent seulement quand ils sont démontrés : écart avec une séance comparable (`SESSION_DELTA`, hypothèse, « pas une progression globale »), première exposition à une qualité alors qu'un historique existe déjà (`QUALITY_FIRST`), objectif relié, écart prévu/réalisé, restriction encore ouverte, types de charge non comparables. Une information manquante reste une limite de la séance, avec une valeur absente.

`dayBrief` reçoit l'instant de dernière consultation en paramètre et ne le stocke pas. Sans observation dans la fenêtre : « Rien de nouveau ». `sundayReview` prend la dernière semaine civile terminée le dimanche, ou la semaine en cours si l'appel tombe un dimanche. La semaine précédente n'est comparable que si les deux ont au moins une activité enregistrée, dans le même fuseau. Un budget hebdomadaire absent reste `AVAILABILITY_UNKNOWN`, jamais zéro. Les engagements futurs passent par `SportPlanner.plan(..., commitmentsOnly = true)`. `longReview` accepte un instantané antérieur facultatif et y ajoute les transitions réelles, sans changer le refus de conclure quand rien n'est soutenu.

Aucune de ces lectures n'est planifiée. `scheduled`, `persisted` et `writes` restent faux.

### Proposer sans agir

| Famille de suggestion | Proposition P4 déjà nommée | Motif |
| --- | --- | --- |
| `VERIFY_PROGRESSION` | `VERIFY_PROGRESSION` | Relire une série comparable. Pas une progression globale |
| `REVIEW_GOAL` | `GOAL_REVIEW` | Revoir un objectif trop peu exposé. La famille P8-A reste en place |
| `REBALANCE_SESSIONS` | `REBALANCE_SESSIONS` | Plusieurs familles observées. Le journal ne change pas |
| `COMPARE_P6` | `COMPARE_P6` | Les arbitrages restent ceux de `CoachPeriodization`. `SelfModel.compareHypotheses` appelle `TrajectorySimulator` seulement sur demande |
| `CLARIFY_RESTRICTION` | `RESTRICTION_CHECK` | Restriction déclarée, pas un diagnostic |
| `REQUEST_TEST` | `REQUEST_TEST` | Observations insuffisantes |

`executes = false`, `confirmation = P4_REQUIRED`, `authority = Codex-P4`. Motif, sources, limites et condition de revérification sont sur `SelfSuggestion`. Aucune date n'est ajoutée à une proposition du Coach. `compareHypotheses` ne adopte pas et n'écrit pas.

### Scénarios avant / après

Instant de référence : mercredi 4 novembre 2026, 09:00, Europe/Paris. Données synthétiques.

| Avant | Après |
| --- | --- |
| Un squat, 60 kg × 5 | `HYPOTHESE`, répétition isolée. Le débrief a un seul constat |
| Quatre squats du 1er septembre au 3 novembre 2026, 50 kg puis +2 kg | `CONSTAT`. L'historique depuis le squat isolé est `REINFORCED` |
| Le dernier squat passe à 40 kg | `CONTRADICTED`, dernière valeur 60 n'est pas retirée pour garder la hausse : ici la dernière valeur reste 40 kg, effectif 4, `HYPOTHESE` |
| Le journal de cette série est vidé | `BECAME_INSUFFICIENT`. La phrase dit que la connaissance n'est pas gardée pour rendre le bilan plus positif. `STRENGTH_SERIES` est à recalculer |
| Deux séances seulement échangées dans la liste | Empreintes égales, `reorderOnly`, transitions `UNCHANGED` |
| Deux kilos différents | Empreintes différentes |
| Quatre points, même protocole, même unité, mêmes confondants, durées proches | Phrase « tu progresses mieux ainsi », suivie de « pas une cause » |
| Effectif 2, confondant d'un seul côté, ou `s/km` contre `min/km` | « organisation observée », `COMPARISON_NOT_SOLID`, la phrase de progrès est absente |
| Course trois lundis de suite | Habitude de fréquence. Aucune préférence déclarée |
| Réglage `coachPreferredQuality = grip` en plus de cette habitude | Préférence `grip`, `observedHabit = false`. La course reste une habitude observée |
| Natation puis premier squat | `QUALITY_FIRST`, hypothèse |
| Second squat, objectif jambes, série prévue absente, restriction ouverte | Écart de séance, objectif, écart prévu/réalisé, restriction. L'écart n'est pas une progression globale |
| Dernière consultation le 2 novembre, squat le 3 | Le brief cite le squat récent. Consultation à l'instant de référence : « Rien de nouveau » |
| Activités le 20 et le 27 octobre | Revue du dimanche, semaine du 26 octobre comparable à la précédente. Budget absent : disponibilité inconnue |
| 16 squats sur deux ans, instantané antérieur d'un seul squat | La revue longue n'est pas refusée et porte `REINFORCED` |
| 80, 85, 90 puis 60 kg | Hypothèse contradictoire, le 60 kg reste, `kept = true` |
| Échéance d'objectif modifiée deux fois | Deux transitions `RECALCULATED` |
| Import 80 kg et saisie corrigée 70 kg, même `recordId` | Gardé : la corrigée. 80 kg n'entre pas dans la série |
| Trois copies du même `recordId` | Une seule série, effectif 1 |
| Squat barre et presse | Qualité jambes, limite `SHARED_QUALITY`, pas une cause |
| Trou de plus de 14 jours | Interruption comptée, pas un jugement |
| Douleur déclarée puis résolue | Le constat reste, limite `PERIOD_ENDED` |
| Dernière série en avril 2026 | Fraîcheur `DATED`, pas un constat |
| `run_5k` et `run_10k` | Deux sujets. La valeur du 10 km n'entre pas dans le 5 km |
| Charge au poids du corps | Kilos absents, pas zéro |
| Sommeil 7,5 h hors fenêtre, puis accès retiré | La valeur n'est pas lue. Dans la fenêtre, `SLEEP_RECORDED` reste une hypothèse, pas un diagnostic |

### Contrats pour le Copilote et le Corps

Ajouts rétrocompatibles, défauts vides pour un ancien appel :

- `EvolutionContract` : transition, sources, explication. Vide tant que l'appelant n'a pas fourni d'instantanés. `SelfContractMaps.evolve` les remplit.
- `ContradictionContract` : `kept = true`. Une contradiction n'est pas effacée.
- `FreshnessContract` : fraîcheur et statut de chaque connaissance.
- `DeclaredLoadContract` : exercice, semaine civile, type de charge, kilos nullables, répétitions, activité. Point de réception C-13, sans nouveau schéma et sans mesure de mobilité.
- `PreferenceContract` : choix explicite, `observedHabit = false`.
- `SelfSuggestion` : actions seulement proposées. Aussi exposées sur `SelfReport.suggestions`.
- `SelfReview.transitions` : transitions de la revue longue quand un instantané antérieur est passé.
- `RegionContract.physiologicalMeasurement` reste absent.

Les questions restent du français déterministe, sans Gemma. Codex branche ces familles sur le catalogue P0/P8 et sur P4. Claude les affiche dans les cartes vivantes. Ce moteur ne dessine rien et n'envoie rien.

### Qualification (SHA mesuré `659b8616`)

JDK 17.0.20.1. Gradle 9.6.0. `./gradlew :engine-core:test`. `BUILD SUCCESSFUL`, exit 0, en 40 s. `compileKotlin` et `compileTestKotlin` étaient à jour pour ce SHA. La tâche `test` a été exécutée.

| Catégorie | Résultat |
| --- | --- |
| Compilation | Exit 0. Module `engine-core` seulement : `experience-2027` et `app-ui` ne sont pas modifiés, donc pas relancés |
| JVM `engine-core` | **206 suites, 1762 tests, 0 échec, 0 erreur, 0 ignoré**. Dernier XML `2026-10-27T11:46:53.885Z`. `SelfModelTest` 14, horodaté `2026-10-27T11:46:48.228Z`. `SelfModelBTest` 11, horodaté `2026-10-27T11:46:35.343Z`, 12,883 s |
| Robolectric | non lancé |
| Instrumentation | non lancée |

P8-A sur `cef8bb7e` comptait 205 suites et 1751 tests. L'écart est la suite `SelfModelBTest`, 11 tests. Aucun test n'a été retiré.

Sur ce SHA, historiques synthétiques, second appel égal au premier, réordonnancement égal au premier. Le delta mémoire est une lecture après GC, bruitée, sans seuil. Pas de cache.

| Activités | Débrief | Semaine | Revue longue | Recalcul | Lecture | Mémoire |
| --- | --- | --- | --- | --- | --- | --- |
| 10 000 | 382 ms | 596 ms | 521 ms | 977 ms | 450 ms | +3 723 960 octets |
| 20 000 | 544 ms | 1 146 ms | 1 186 ms | 2 346 ms | 1 111 ms | +8 460 072 octets |

Lignes exactes : `P8b perf activites=10000 debriefMs=382 weekMs=596 longMs=521 reviseMs=977 readMs=450 memoireDeltaOctets=3723960` et `P8b perf activites=20000 debriefMs=544 weekMs=1146 longMs=1186 reviseMs=2346 readMs=1111 memoireDeltaOctets=8460072`.

L'empreinte de révision indexe le journal une fois. Avant cet index, le recalcul de 20 000 activités relisait chaque fiche dans tout le journal (environ 90 s sur la même machine). Le chiffre retenu est celui de la qualification, 2 346 ms.

## P8-C — mémoire analytique fiable et rapide

Extension de P8-B. Branche `grokbot/p8c-memoire-fiable-2027`, brouillon #212 vers la branche de #194 (`grokbot/p8b-modele-de-soi-2027`, HEAD de départ `fcf8003a0efd86a8792fb25013beb5062674fb05`). Le code mesuré est `75beadeaab699e4ea551b820a8342fe9678742fe`. P8-A et P8-B ne sont pas réécrits. Aucun écran, aucune écriture, aucune notification, aucun cache durable, aucun modèle distant.

#165 a avancé jusqu'à `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca` (P10, chapitres et cartes). Elle n'est pas fusionnée : ce serait importer des écrans dans un moteur. #183 reste `479bc504`. #187 reste `25f38a8a`. #181 (`5222326e`, `codex/experience-convergence-p4-20261027`) n'est pas reçue et n'est pas modifiée. L'adaptateur FutureArm reste à Codex.

### Refus d'horizon

P8-B ramenait sans le dire un horizon hors `1..1096` à 7 jours, et préparait le journal avant ce repli. P8-C refuse avant toute préparation et avant `TrajectorySimulator`. `HypothesisComparison.refusal` vaut `HORIZON_OUT_OF_RANGE`, `simulatorCalled` est faux, les hypothèses sont toutes refusées, `comparisonCount` vaut 0. La phrase nomme l'horizon demandé et la plage `1..1096`, et dit qu'aucun repli n'est appliqué. Un horizon légal, dont 7, appelle toujours le simulateur et n'écrit rien. Si l'appel échoue, le refus est `SIMULATOR_UNAVAILABLE`, distinct du cas d'horizon.

### Nature épistémique

`EpistemicNature` : `DECLARATION`, `MEASUREMENT`, `ESTIMATION`, `DEDUCTION`. Chaque `UsedValue` et chaque `SelfFinding` porte la sienne. `finding` l'attribue selon la méthode et le code. Une mesure (charge, allure, distance, durée, test, santé admise, sommeil admis) reste une mesure même quand le montant est absent. Une déclaration (règle, base, échéance, préférence, budget) n'est pas déduite. Le reste est une déduction, y compris l'indice logiciel d'AnatomicalLoad. `ESTIMATION` n'est jamais produit : un inconnu reste absent, jamais zéro. La clé de valeur inclut la nature, donc les identifiants `sf-` diffèrent de P8-B. Les scénarios verrouillés de `SelfModelTest` et `SelfModelBTest` comparent les statuts, les montants, les limites et les phrases, pas ces identifiants. Ils restent verts.

### Cache en mémoire

`SelfMemory` garde au plus deux rapports. Rien n'est écrit sur disque. `SelfModel.read` l'utilise. `readUncached` recalcule toujours. La clé est l'empreinte SHA-256 du journal déjà calculée par `SelfDiff.fingerprint`, plus les champs que cette empreinte ne couvre pas et qui changent le rapport : contexte, zone, prévu, technique, tare, conditions de test, base d'objectif, instant, fuseau, consentement Santé et fenêtre, réglages lus par le Coach, engagements, révisions, équipement, décisions, séances. Les notes, la fréquence cardiaque et les valeurs Santé non admises sont absentes de la clé : les modifier ne change pas le rapport, et le second appel rend la même instance. Une correction, une suppression, une révocation de l'accès Santé, un changement d'objectif, de fuseau ou de préférence manquent le cache. Le troisième journal distinct chasse le plus ancien.

Le cache n'accélère pas le premier appel. La clé est recalculée à chaque lecture (médiane 18 ms sur 20 000 activités). Un appel chaud de `read` ou de `longReview` retombe vers ce coût. `debrief` et `week` ne passent pas par ce cache : ils recalculent. `revise` de deux journaux tient dans les deux emplacements, donc le second recalcul de la même paire est chaud.

### Ce qui a été accéléré, et ce qui ne l'a pas été

Profil avant modification, même machine, logique `fcf8003a`, 20 000 activités synthétiques, une chauffe puis médiane de 3 : Coach.build 335 ms, AnatomicalLoad 3 ms, Engine.recommend 31 ms, prepare 387 ms, findings 571 ms, empreinte 21 ms, lecture 963 ms, débrief 375 ms, semaine 911 ms, revue longue 931 ms, recalcul 1 897 ms.

Le coût de `findings` venait d'un test d'appartenance sur une liste : pour chaque activité et chaque objectif, `activity.id in activityIds`. À 20 000 activités cela domine. La liste triée reste la citation des sources. L'ensemble dérivé ne sert qu'au test. Le résultat est le même. Après : findings 35 ms (35–39).

Le débrief n'utilise pas la trajectoire du Coach. `prepare(..., coach = false)` n'appelle pas `Coach.build` et n'ajoute pas `COACH_UNAVAILABLE`, puisque le Coach n'était pas demandé. L'exposition des qualités est toujours calculée. Débrief froid : 31 ms (29–34), contre 375 ms avant.

`Coach.build` n'est pas modifié. Sur la qualification il reste le gros du premier appel (médiane 468 ms, 455–475). AnatomicalLoad reste à 4 ms. L'index d'empreinte de P8-B tient (10 ms). Un index des révisions évite de reparcourir les entrées pour chaque source ; sur le jeu à une seule révision, le gain n'est pas séparable du reste.

| Mesure, 20 000 activités | P8-B, un tir, `659b8616` | Avant, médiane n=3, `fcf8003a` | Après, médiane n=3, `75beadea` (min–max) |
| --- | --- | --- | --- |
| Débrief | 544 ms | 375 ms | 31 ms (29–34), froid |
| Semaine | 1 146 ms | 911 ms | 521 ms (515–527), froid |
| Revue longue | 1 186 ms | 931 ms | 550 ms (544–553) froid ; 18 ms (18–27) chaud |
| Recalcul | 2 346 ms | 1 897 ms | 1 159 ms (1 157–1 163) froid ; 78 ms (70–79) chaud |
| Lecture | 1 111 ms | 963 ms | 557 ms (552–568) froid ; 18 ms (17–26) chaud |
| `findings` | non isolé | 571 ms | 35 ms (35–39) |
| Mémoire après lecture | +8 460 072 octets | non mesurée | +8 460 976 octets |

La colonne « avant » et la colonne « après » sont la même machine, le même générateur (dates, sports, séries), des identifiants préfixés `c20-` seulement pour ne pas réchauffer le cache du test P8-B qui utilise `n-`. Les médianes d'avant étaient déjà plus basses que les tirs uniques de P8-B, parce que la JVM était chaude. La comparaison utile est avant contre après, pas le tir unique de P8-B contre la médiane d'après.

Le test `grandsHistoriques` de P8-B imprime encore une ligne, mais elle n'est plus un froid pur : `longReview` appelle `read`, donc le `readMs` suivant est un accès au cache, et `revise` retrouve le journal déjà lu. Sur cette qualification : `P8b perf activites=20000 debriefMs=52 weekMs=582 longMs=578 reviseMs=646 readMs=19 memoireDeltaOctets=7861912`. Le 19 ms n'est pas une lecture froide. Les chiffres froids sont ceux du tableau.

### Équivalence

`SelfModel.read` et `readUncached` ont la même projection (méthode, sujet, statut, nature, montants, sources, limites) sur les jeux de 20 000 et 50 000 activités. Le second `read` du même journal est la même instance. Un journal seulement réordonné produit les mêmes constats. `SelfModelTest` (14) et `SelfModelBTest` (11) restent verts, sans assertion retirée.

### Invariants

Donnée isolée : répétition `ISOLATED`, statut `HYPOTHESE`. Trois semaines de course : habitude de fréquence, aucune préférence. Une correction qui casse la monotonie : transition `CONTRADICTED`, explication non vide, `motivatedBy` non vide, contradiction `kept`. Une suppression retire l'identifiant des sources. Un trou n'est pas une régression et ne fabrique pas une allure à zéro. `run_5k` et `run_10k` ne partagent ni valeur ni source. Santé hors fenêtre, accès retiré, ou valeur retenue modifiée : la valeur n'entre dans aucun constat. Semaine du 23 mars 2026 en Europe/Paris et semaine du 2 mars 2026 en America/New_York : la durée n'est pas `7 × 86 400 000` ms (passage à l'heure d'été). Une activité annulée n'est pas une preuve. Un import et une saisie corrigée du même `recordId` : la corrigée est gardée.

### Résistance

`resistanceVingtMilleEtCinquanteMille` construit 20 000 puis 50 000 activités sur plusieurs années, avec un doublon manuel/import, une annulation, des distances absentes, deux fuseaux, deux objectifs, et une révision ajoutée qui doit manquer le cache. Le 50 000 n'est pas ignoré. Il fait une lecture froide, trois lectures chaudes, puis une comparaison au recalcul sans cache. Il ne refait pas cinq recalculs froids : ce serait le même travail, plus long, sans nouveau fait. Sur la qualification : 20 000 froid 643 ms, chaud médiane 19 ms (18–24) ; 50 000 froid 1 646 ms, chaud médiane 45 ms (43–80). La classe `SelfModelCTest` entière a pris 26,9 s.

### Contrats de réception pour Codex

Ajouts en fin de `SelfContracts`, défauts vides. Aucun n'écrit. `read` ne rappelle pas `TrajectorySimulator` ni `SportPlanner` : `EngineReception.used` est faux pour ces deux-là. La couverture est celle déjà produite par `Coach.build` (`CoachCoverage`). La fatigue logicielle est celle d'AnatomicalLoad, `physiologicalMeasurement` reste absent. Une restriction déclarée est une `FatigueReading` de nature `DECLARATION`, sans indice inventé. Les arbitrages sont ceux de `CoachPeriodization`. `ProposalHandoff.executes` est faux : une proposition n'est pas une modification du planning ni du journal. La revue du dimanche reste `SundayReview`.

`debrief` gagne un paramètre interne `coach` sur `prepare`, défaut `true`. Les appelants existants ne changent pas.

### Qualification (SHA mesuré `75beadea`)

JDK 17.0.20.1. Gradle 9.6.0. `./gradlew :engine-core:test`. `compileKotlin` et `compileTestKotlin` étaient à jour pour ce SHA. La tâche `test` a été exécutée une fois. Exit 1, en 57 s, à cause d'un échec hors de ce lot.

| Catégorie | Résultat |
| --- | --- |
| Compilation | Exit 0. Module `engine-core` seulement. `experience-2027` et `app-ui` ne sont pas modifiés, donc pas relancés |
| JVM `engine-core` | **207 suites, 1772 tests, 1 échec, 0 erreur, 0 ignoré**. `SelfModelTest` 14 (`2026-10-27T19:06:11.557Z`). `SelfModelBTest` 11 (`2026-10-27T19:05:39.700Z`, 4,962 s). `SelfModelCTest` 10 (`2026-10-27T19:05:44.665Z`, 26,891 s) |
| Échec | `RegionalMapTest.partialCorruptAndInterruptedReplacementDoNotBecomeReady` : attendu `CORRUPT`, obtenu `READY` (`2026-10-27T19:06:16.768Z`). Fichier non modifié par P8-C. Le test passe seul sur `75beadea` et sur `fcf8003a`. Non neutralisé, non corrigé ici |
| Robolectric | non lancé |
| Instrumentation | non lancée |

P8-B sur `659b8616` comptait 206 suites et 1762 tests. L'écart est la suite `SelfModelCTest`, 10 tests.

### Limites

Le premier appel paie encore `Coach.build`. Le cache ne le saute pas, et il ne couvre ni le débrief ni la semaine. Deux rapports de 50 000 activités sont le plafond mémoire volontaire. L'empreinte de P8-B ignore encore des champs ; la clé P8-C les ajoute, mais une entrée future lue par le moteur et oubliée dans la clé pourrait servir un rapport périmé. `ESTIMATION` existe dans le type pour interdire de s'en servir, pas pour produire une estimation. Aucune prédiction physiologique. L'ordre des constats annexes de la semaine reste celui de `findings`, comme en P8-B : le premier constat de la semaine n'a pas changé. Aucune fusion de #165 ni de #181.

## P8-D — performance réelle, stabilité, intelligence exploitable

Extension de P8-C. Branche `grokbot/p8d-intelligence-exploitable-2027`, brouillon #215 vers la branche de #212 (`grokbot/p8c-memoire-fiable-2027`, HEAD de départ `5d09d5fe8c838c70c98d30e494b806b9a7d80ae6`). Le code mesuré est `66c77d711d0b280235dbefc2887e83c92809edd0`. P6, P8-A, P8-B et P8-C ne sont pas réécrits. Aucun écran, aucune écriture, aucun cache durable.

#165 reste `9e118f188d91b67e30a3d5c1f2bf785ef6e720ca`, non fusionnée. #183 reste `479bc504`. #187 reste `25f38a8a`. #194 reste `fcf8003a`. #209 (`codex/integration-experience-190-20261027`, `e3d49ea0`) n'est pas modifiée. #207 (`copilot/claudeux-entrainement-20261026`, `3de621ee`) est lue, pas modifiée.

### Archive régionale

L'échec de la suite P8-C, `RegionalMapTest.partialCorruptAndInterruptedReplacementDoNotBecomeReady` (attendu `CORRUPT`, obtenu `READY`), n'était pas une régression de P8-C : le fichier n'avait pas changé entre `fcf8003a` et `75beadea`, et le test passait seul. Ce n'était pas non plus un dossier temporaire partagé ni un `maxParallelForks` : la tâche `engine-core` n'en définit pas, un seul JVM enchaîne les classes.

La cause est dans `RegionalMapStore` (Outdoor N6, ce dépôt). `sha256File` gardait le condensé tant que le chemin, la taille, `mtime`, `ctime` et l'inode ne changeaient pas. Le commentaire supposait qu'un écrasement de même longueur faisait bouger `ctime`. Sur ce noyau 6.12, ext4 `rw,relatime`, un écrasement immédiat garde souvent la même identité : sonde Java, 198 248 collisions sur 200 000 ; sonde `statx`, le cookie de changement n'est pas exposé (`mask` `0x1fff`, cookie 0). Dans la suite, JVM chaude, l'octet du milieu était retourné dans le même tick que le dernier condensé : le cache rendait l'ancien hash, l'en-tête PMTiles restait lisible, `presence` répondait `READY`.

Avant le correctif, `frozenContentIdentityDoesNotHideAMiddleByteChange` et `coarseClockOverwriteDoesNotStayReady` échouaient tous les deux : attendu `CORRUPT`, obtenu `READY`. Après, le cache est vidé à chaque entrée publique (`presence`, `open`, `publish`, `importFile`, `delete`, `summaries`, `readySlugs`, `readyCovering`). Il ne sert plus qu'aux relectures du même appel verrouillé. Les deux tests passent. Sur la qualification, `regional-stamp-collisions=35/40` : trente-cinq écrasements n'ont pas bougé l'identité, et la présence est quand même `CORRUPT`. `restoredMtimeDoesNotReuseAStaleHash` n'est pas assoupli.

### Lecture entre deux frontières

`SelfMemory.key` ne contient plus `now`. Le paramètre reste pour les appelants de P8-C et n'entre pas dans l'empreinte. Un slot garde le rapport d'ancrage, l'instant d'ancrage, la frontière exclusive et les zones dont l'indice logiciel valait au moins 1.

`SelfHorizon.exclusiveUntil` est le plus proche de : minuit local suivant, instant d'une activité, d'une série, d'un test, d'une observation, d'une douleur, d'un objectif, d'une séance, d'une décision (et décision + 24 h), d'un engagement, d'une révision, d'une borne de fenêtre Santé, ou de la fin de fraîcheur (`dernière valeur + 28 jours`). Tant que `ancre ≤ maintenant < frontière` et que l'ensemble des zones ≥ 1 n'a pas changé, `read` ne rappelle pas `Coach.build`. Il recopie le rapport avec le nouvel instant et remplace l'indice anatomique par un `AnatomicalLoad.review` frais : cet indice est une exponentielle continue de l'âge, il ne peut pas être figé. Si une zone franchit 1, le rapport entier est recalculé, parce que `Coach.build` écarte alors des propositions. `clear` vide le cache : une réouverture de processus ne réutilise rien. Rien n'est persisté. Capacité 2.

Les constats qui n'ont pas d'intervalle observé portent le début du jour civil de la lecture, pas l'instant exact. Une série, une sortie, un test ou une douleur gardent leurs instants. Ce n'est pas une troncature des mesures.

Scénario à horloge injectée, journal synthétique de deux squats, Europe/Paris, ancre `2026-11-04T09:00`. Même instant : même instance. +30 s, +5 min, +2 h : égaux à `readUncached`. Minuit local : recalcul, instance différente, encore égal à `readUncached`. Compteur : 5 réutilisations, 2 calculs, taux 5/7. Séance ajoutée, série corrigée (60 kg → 70 kg), échéance d'objectif, douleur déclarée, accès Santé retiré, fuseau changé, `clear` : le rapport relu n'est pas l'ancien, et il égale le calcul sans cache.

| Mesure, qualification `66c77d71`, JVM déjà chaude par la suite | Valeur |
| --- | --- |
| Lecture 20 000, froid de cache, médiane n=3 (`SelfModelCTest`, préfixe `c20-`) | 569 ms (564–644) |
| Lecture 20 000, chaud même instant, médiane n=3 | 17 ms (17–17) |
| `Coach.build` seul, médiane n=3 | 432 ms (432–496) |
| `prepare`, médiane n=3 | 474 ms (473–480) |
| `findings`, médiane n=3 | 35 ms (35–36) |
| Clé, médiane n=3 | 17 ms (16–19) |
| AnatomicalLoad seul, médiane n=3 | 5 ms (4–5) |
| Débrief froid, médiane n=3 | 28 ms (28–39) |
| Semaine froide, médiane n=3 | 525 ms (519–525) |
| Revue longue | 560 ms (547–637) froid ; 17 ms (17–26) chaud |
| Recalcul | 1 160 ms (1 150–1 165) froid ; 70 ms (69–76) chaud |
| Résistance 20 000 | froid 660 ms ; chaud médiane 20 ms (19–27) |
| Résistance 50 000 | froid 1 745 ms ; chaud médiane 65 ms (65–85) |
| Horloge 20 000, un tir (`SelfModelDTest`, préfixe `d20-`, que de la force) | froid 660 ms ; même instant 30, 32, 36 ms ; +30 s / +5 min / +2 h : 81, 64, 58 ms ; 6 réutilisations, 1 calcul |
| Mémoire après une lecture 20 000 | +8 460 928 octets |

Le premier appel paie encore `Coach.build` (432 ms dans un `prepare` de 474 ms). Il n'est appelé qu'une fois par `prepare`. `debrief` continue de passer `coach = false`. `Coach.kt` n'est pas modifié. Point de réception, non appliqué : `Coach.build` construit un `Engine` pour `recommend`, puis un second `Engine` pour rejouer les séances pertinentes (`Coach.kt`, le second `Engine(pack.copy(templates=relevant), clock)`). Réutiliser le premier moteur quand les gabarits n'ont pas changé garderait le même résultat. Ce gain n'est pas mesuré ici, parce que le fichier n'a pas été touché. Il n'y a pas de second Coach.

### Conclusions

`ConclusionReading` est calculé sur `STRENGTH_SERIES`, `RUN_SERIES` et `RUN_TEST`. Nature `DEDUCTION` : on relit des mesures, on n'en estime pas. `ESTIMATION` n'est toujours pas produit.

| Lecture | Critères |
| --- | --- |
| `INSUFFICIENT` | moins de 4 points comparables, ou moins de 21 jours, ou fraîcheur absente, ou protocole non comparable, ou amplitude illisible, ou série non monotone hors bande |
| `STAGNATION` | au moins 4 points, au moins 21 jours, fraîcheur `FRESH`, protocole pas `NOT_COMPARABLE`, écart relatif première/dernière ≤ 0,025 |
| `PROGRESSION_OBSERVED` | mêmes seuils, série cohérente, écart relatif > 0,025 |

La phrase de progression dit un écart de valeurs, pas une cause et pas une promesse. La stagnation dit que ce n'est pas une mesure physiologique. Un journal vide dit « Aucune activité enregistrée » et garde « n'est pas une inactivité ». La phrase « tu n'as pas fait de sport » n'est pas utilisée. `physiologicalMeasurement` reste absent. Les restrictions actives restent des déclarations. Les arbitrages restent ceux de `CoachPeriodization`. Les propositions restent `executes = false`.

La phrase verrouillée de `comparePeriods` (« tu progresses mieux ainsi, au seul sens de l'écart ») n'est pas réécrite : `SelfModelBTest` l'exige. La lecture typée ci-dessus ne la reprend pas.

### Raccord « Ce que je sais »

#207 n'est pas sur cette base. Le miroir est `SelfKnowledgeSurface` dans `engine-core`, pas un second écran. `SelfKnowledgeCorrespondence` aligne chaque champ de `SelfKnowledgeLine`, `SelfBeliefEvidence`, `SelfProposalLine` et `SelfKnowledgePresentation` (`3de621ee`) sur le miroir. Les clés de nœud reprennent `SelfNode` : `goal:`, `session:`, `exercise:`, `set:{séance}/{série}`, `activity:`, `test:`, `health:{métrique}|{libellé}`, `period:{début}/{fin}`.

Codex branche `SelfKnowledgeSurface.project(report, assistantHealthAccess, emptyReasonFr)` vers l'écran de #207. `assistantHealthAccess` est le réglage déjà existant : sans lui, une preuve `health:` n'est pas projetée. La nature vient de `EpistemicNature` (mesure, déclaration, déduction ; estimation seulement si une valeur l'était déjà). La confiance est un mot : `étayée`, `tendance à confirmer`, `hypothèse`, `données insuffisantes`. Aucun chiffre dans ces libellés. `étayée` exige un constat, la fraîcheur et au moins 4 points. `reviewedOn` est le jour civil de la preuve la plus récente, sinon celui de la lecture. Les propositions viennent des `SelfSuggestion` non exécutées, statut `PROPOSED`. Codex traduit un refus ou une validation de l'utilisateur vers `REFUSED` ou `VALIDATED` : le moteur ne les devine pas.

`SelfKnowledgeSurface.contest` prépare une `ContestationIntent` (`capability = correct_self_belief`, `executes = false`, `authority = Codex-P4`). Elle ne modifie pas le journal. Les contradictions sont un champ en plus de la ligne #207 (`contradictionsFr`) : l'écran actuel ne les montre pas, Codex peut les placer à côté.

### Qualification (SHA mesuré `66c77d71`)

JDK 17.0.20.1. Gradle 9.6.0. `./gradlew :engine-core:test --offline`, une fois. `compileKotlin` a été rejoué, `compileTestKotlin` était à jour. Exit 0, en 1 min 15 s.

| Catégorie | Résultat |
| --- | --- |
| Compilation | Exit 0. Module `engine-core` seulement. `experience-2027` n'est pas modifié |
| JVM `engine-core` | **208 suites, 1779 tests, 0 échec, 0 erreur, 0 ignoré**. `SelfModelTest` 14 (`2026-10-27T19:59:02.936Z`, 0,162 s). `SelfModelBTest` 11 (`2026-10-27T19:58:27.187Z`, 4,978 s). `SelfModelCTest` 10 (`2026-10-27T19:58:32.168Z`, 27,346 s). `SelfModelDTest` 5 (`2026-10-27T19:58:59.515Z`, 3,420 s). `RegionalMapTest` 10 (`2026-10-27T19:59:07.980Z`, 0,731 s) |
| Robolectric | non lancé |
| Instrumentation | non lancée |

P8-C sur `75beadea` comptait 207 suites, 1772 tests et 1 échec. L'écart est `SelfModelDTest` (5) et deux tests régionaux. L'échec régional n'y est plus.

### Limites

Le premier appel paie `Coach.build`. Une réutilisation paie encore la clé (médiane 17 ms) et, si l'indice bouge, `AnatomicalLoad.review`. Le débrief et la semaine ne passent pas par ce cache. La frontière est conservative : un minuit local recalcule même si rien d'autre n'a bougé. Une zone qui traverse 1 entre deux lectures recalcule tout le Coach. Deux rapports restent le plafond. `ESTIMATION` n'est pas produite. Aucune prédiction physiologique. #165, #207 et #209 ne sont pas fusionnées. Le moteur propose ; Codex applique.

## P8-E — Revue du dimanche

Le chapitre, les lectures de semaine, le mur des records, l'aperçu de demain, l'interpréteur « 8 à 60 » et les contrats de guides sont décrits dans [REVUE-DU-DIMANCHE.md](REVUE-DU-DIMANCHE.md). Le code mesuré est `e4a54721`. Le filtre P8 écarte les restrictions actives, dont `no_deep_squat`, sans modifier `SessionActionSafety` ni `Coach.kt`. Aucune écriture.

## Finalisation

Branche `grokbot/p8-finalisation-intelligence-2027`, empilée sur #219. Code mesuré `774c4483b4bacab0312540f6031bb5e88cefdcc4`. Point de départ vérifié : #219 `a73436d5`, code `e4a54721`, 210 suites et 1789 tests. Rien de cette revue n'est réécrit.

`SundayChapterReport.closure` lit le chapitre déjà ouvert. `WeekClosure` pose sept étapes : journal, analyse, recommandation, comparaison, proposition, intention, validation. Chaque refus a un motif. `executable` reste faux. `sourceDigest` est l'empreinte `SelfMemory.key` plus la semaine civile. `WeekClosure.recheck` marque `JOURNAL_CHANGED` dès que le journal bouge : la proposition n'est plus présentée comme exécutable. `RevisionMotives.between` recalcule depuis deux journaux : disponibilités réduites (un jour retiré redevient inconnu), semaine plus légère, club ajouté, priorité changée, objectif retiré, restriction déclarée, séance annulée ou abandonnée.

Le compromis reprend `CoachRecovery`, `CoachPeriodization` et `Coach.serves`. Chaque objectif actif est servi, réduit ou reporté, avec sa raison. `compositeScore` est faux. La sollicitation anatomique reste une `DEDUCTION` ; une zone absente n'est pas un zéro. Les charges distinguent barre totale, disques à tare inconnue, haltères par main, objet, machine, poids du corps, lest, élastique et matériel inconnu. Le kilogramme vient de l'étape elle-même. La course facile, longue, soutenue, fractionnée, de récupération ou de test ne classe que l'étape `run`, en s/km. Une station Hyrox qui court reste `HYBRID_STATION` et ne crée pas une seconde activité. Une activité enregistrée compte une fois pour son sport. Un fait antérieur à la douleur reste un fait. Les seules alternatives sont les séances du Coach déjà compatibles.

Le second appel du même chapitre, même journal et même instant, ne relance pas `Coach.build`. Mesure imprimée par `IntelligenceClosureTest` : 124 ms puis 0 ms à l'appel ciblé ; 42 ms puis 0 ms dans la suite, JVM déjà chaude. L'aperçu de demain réutilise la préparation ouverte au lieu d'un second `SelfCompute.prepare`. Le cache tient deux chapitres, en mémoire, et tombe quand l'empreinte change, qu'une date datée est franchie, ou que `SelfMemory.clear` est appelé. `Coach.kt` n'est pas modifié : le coût du premier `Coach.build` reste le sien.

Cinq commandes P4 manquent encore. Le moteur les nomme et ne les exécute pas : `AcceptWeek`, `RefuseWeek`, `AdoptTrajectory` (`examineOther` compare sans adopter), `ModifyConstraint`, `RestorePreviousWeek`. Chacune doit revérifier `sourceDigest` avant d'écrire.

#220 (`ca9995f2`) n'est pas modifié. Son `TomorrowPreview` ne porte ni les kilogrammes ni l'origine : l'affichage doit lire `com.programmesport.TomorrowPreview.loads`. Son mur exclut les mêmes charges incomparables. Son voyage du corps montre les périodes vides ; `DigitalBodyPeriods` ne les produit pas.

#209 est maintenant `a99de4875cbcddea97e9f909fdc3758e817a3b5a` (l'ancien `93b2371d` a été forcé). Conflits textuels, non fusionnés :

- `SelfModel.kt` : garder le bloc inséré entre `sundayReview` et `comparePeriods` (`sundayChapter`, `weekIntelligence`, `bodyYears`, `digitalBodyPeriods`, `recordsWall`, `tomorrowPreview`). Leur côté n'a pas ces fonctions.
- `SelfLife.kt` : garder `sundayReviewOf`. Ne pas ré-inliner `sundayReview` comme sur #209, sinon le chapitre et la revue recalculent `findings` deux fois.
- `SelfMemory.kt` : #209 ajoute `pack-content` et `session-content` via `Codec.json`, absent ici. À la fusion, garder ces deux lignes puis la suite `pack|id|version`, sans les écrire deux fois.

Qualification sur `774c4483`. JDK 17.0.20.1. Gradle 9.6.0. `./gradlew :engine-core:test --offline`, une fois, exit 0, 58 s. **211 suites, 1792 tests, 0 échec.** Écart avec #219 : `IntelligenceClosureTest` (3). Compilation du module `engine-core` seule. Robolectric et instrumentation non lancés. `experience-2027` non modifié.

GrokBot reprend les guides réservés `burpee`, `bulgarian_split` et `box_jump` (`guideAvailable = false`). Ce passage ne le lance pas.

### Approfondissement

Code mesuré `cb48f6abfd71533620a31c41655e3b6fc028aa76`. Qualification unique : `./gradlew :engine-core:test --offline`, JDK 17.0.20.1, Gradle 9.6.0, exit 0, 1 min 12 s. **212 suites, 1805 tests, 0 échec.** Écart avec `774c4483` : `FinalisationScenariosTest` (13). Robolectric et `experience-2027` non lancés.

Défauts corrigés. Une hausse de charge dont l'ajustement dépasse 100 % sans deux repères comparables est `NOT_RAISED_WITHOUT_ELEMENTS` : le kilogramme reste celui de l'étape, il n'est pas présenté comme justifié. Un pourcentage inférieur à 100 est `LOWERED`. La kettlebell, la poulie (`cable`) et le Smith ou la presse (`smith`, `leg_press`) ont un libellé distinct. Les séries, répétitions, repos et tempo sont ceux de l'étape ; un repos négatif ou zéro série est `doseCoherent = false`. La comparaison P6 gardait les écarts dans `TrajectorySimulator` et les jetait : `HypothesisComparison.differences` et `uncertainties` les exposent, sans adoption. Si la somme des séances dépasse les minutes déclarées, l'objectif servi seulement par une séance qui ne tient pas passe à `DEFERRED`. Il reste dans la liste. La composition corporelle n'apparaît que si un objectif `body_composition` est déclaré. Une mesure Santé révoquée sort du corps, des lectures, des records et de l'aperçu, et change l'empreinte. Une activité prévue, même avec une série de 200 kg, n'entre pas au mur. Natation, combat et Hyrox (course + squat dans la même activité) comptent chacun une fois.

Cinq ans, 520 activités, 260 séries de force : `Coach.build` 36 ms, chapitre 55 ms, second appel 1 ms, recalcul après correction 55 ms, `comparePeriods` 0 ms. Ces temps sont ceux de la suite, JVM déjà chaude. Le second `Engine` de `Coach.kt` ligne 149 n'est pas modifié. La proposition est dans `CoachReception` : le garder quand les templates diffèrent, ne pas le créer quand `relevant` est vide. Le contrat lu par #220 est `CoachReception.COPILOT_CONTRACT_FR`.

#209 reste `a99de487`. Le conflit `SelfModel.kt` est toujours l'insertion entre `sundayReview` et `comparePeriods`, à laquelle s'ajoutent `differences` et `uncertainties` en fin de `HypothesisComparison` (valeurs par défaut). `SelfLife.sundayReviewOf` reste à garder.

