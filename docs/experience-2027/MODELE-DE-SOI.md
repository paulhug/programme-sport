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
