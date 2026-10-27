# Simulateur de trajectoires « Et si… ? » — moteur P6

Lot P6 de l'instrument vivant, issue [#170](https://github.com/paulhug/programme-sport/issues/170). Ce document décrit le moteur livré, pas un écran. Le Fil du temps (P5) et les cartes d'action (P4) restent à Claude et à Codex.

## Base retenue

| Réf | Branche | SHA | Rôle |
| --- | --- | --- | --- |
| Base de la branche | `claude/ux-entrainement-20261026` | `c41dee51682f27946ad4470c62e87cf80ba25567` | HEAD vérifié de la PR [#165](https://github.com/paulhug/programme-sport/pull/165), le 27 octobre 2026 à 00:02:45 UTC |
| Ancêtre convergence | `codex/beta-convergence-20261019` | `3011d900face23e233b144ac6d8334563cd377b4` | Ancêtre de la branche Claude. Contient déjà `Coach.build`, `CoachPeriodization` et les budgets |
| `main` | `main` | `b468ff3edd1947f2838dcbdac5544bd78143cb71` | Trop ancien : pas de budgets Experience, pas des plans directeurs |

La branche Claude contient `Coach.kt`, `CoachPeriodization.kt`, `WeeklyBudgets` (moteur et Experience), `PlanningAgenda` et `SportPlanningBinding`, ainsi que `docs/DIRECTION-CLAUDE.md` et `docs/PLANS-INSTRUMENT-VIVANT.md`. L'issue demande explicitement de partir du HEAD de la PR #165. Cette base satisfait aussi le critère « Coach + périodisation + budgets ».

`codex/convergence-155-20261026` existe (`9931436a228ea563d656fda62bbfb0ae9535a34e`) mais l'issue ne la désigne pas comme base. Elle n'a pas été utilisée. Aucun commit n'a été poussé sur la branche Claude, sur la convergence Codex, sur une branche Samsung, ni sur `main`.

Direction lue : plans §5 (recalcul du Coach sur une copie, écarts expliqués, adoption seulement par une carte d'action) et direction §1.5 / §1.7 (rien n'est inventé, tout chiffre a une source, l'estimation est dite).

## Architecture

Le moteur est une fonction pure dans `engine-core` :

`TrajectorySimulator.simulate(pack, SimulationRequest) → SimulationReport`

Il ne crée pas un second Coach. Pour chaque lecture, y compris la trajectoire actuelle :

1. Il détache des listes (copie superficielle). Les objets d'entrée de l'appelant ne sont pas réécrits.
2. Il applique l'hypothèse sur cette copie seulement.
3. Il appelle `Coach.build`, qui appelle déjà `CoachPeriodization.review` et `CoachPeriodization.arbitrate`.
4. Il lit les budgets par `WeeklyBudgets.availability` et `WeeklyBudgets.replace` (validation existante, aucun enregistrement).
5. Il appelle `SportPlanner.plan` lorsque l'horizon est entre 1 et 31 jours et qu'il existe soit un engagement, soit des fenêtres horaires utilisables.
6. Il compare les lectures. Les explications sont dérivées des deltas, pas rédigées à côté du calcul.

Aucun paramètre n'a été ajouté à `Coach.build`. Le comportement existant est inchangé. Le seul point déjà prévu du planning qui est utilisé en plus est `disciplineProvider` de `SportPlanner.plan` : il existait, son défaut reste « le moteur choisit ».

### Deux lectures, jamais confondues

| Lecture | Source | Ce qu'elle est |
| --- | --- | --- |
| Conditionnelle | `Coach.build` | Jusqu'à cinq propositions classées, sans date. Leur somme de minutes n'est pas une semaine civile |
| Datée | `SportPlanner.plan` | Occurrences d'engagements et séances complémentaires, sur l'horizon demandé |

`CalendarReading` le dit :

- `DATED_COMMITMENTS` : au moins un engagement a été lu ;
- `ESTIMATED_FROM_WINDOWS` : pas d'engagement, créneaux estimés depuis les fenêtres déclarées ;
- `NOT_A_CALENDAR` : horizon hors 1..31, ou ni engagement ni fenêtre utilisable. Seule la trajectoire conditionnelle est alors produite.

`StructuredAvailability.filterByToday` est appelé tel quel. Il continue d'utiliser le jour UTC, comme le moteur actuel. Le planning daté utilise le jour civil du fuseau des réglages (`Settings.timeZoneId`, sinon UTC, même règle que `SportPlanner`).

## API

Fichiers :

- `engine-core/src/main/kotlin/com/programmesport/TrajectorySimulation.kt` — types ;
- `engine-core/src/main/kotlin/com/programmesport/TrajectorySimulator.kt` — calcul ;
- `engine-core/src/test/kotlin/com/programmesport/TrajectorySimulatorTest.kt` — preuves JVM.

Entrée : `SimulationRequest(facts, hypotheses, now, horizonDays)`.

`UserTrajectoryFacts` porte le profil déjà modélisé : `Input` (objectifs, douleurs, matériel, réglages, activités, séances, décisions), tests, engagements, sorties vélo déclarées, drapeau sans matériel. `now` est injecté. L'horloge système n'est pas lue.

Hypothèses (`TrajectoryHypothesis`) :

| Type | Effet sur la copie | Moteur réutilisé |
| --- | --- | --- |
| `UnchangedHypothesis` | Aucun | Les deux lectures doivent égaler l'appel direct |
| `SuspendEngagementHypothesis` | Statut `SUSPENDED` | `SportPlanner` ignore les engagements non actifs |
| `ShiftDeadlineHypothesis` / `SetDeadlineHypothesis` | Échéance déclarée | `CoachPeriodization` via `Coach.build` |
| `TemporaryRestrictionHypothesis` | Douleur ajoutée, identifiant `simulation-restriction` | Règles `until > instant`, `no_run`, signal d'alerte |
| `ReplaceWeeklyMinutesHypothesis` | `Settings.weeklyMinutes` | `WeeklyBudgets.replace` ; refus = pas de lecture |
| `SessionBudgetHypothesis` | `coachMaxMinutes` dans 5..360 | Filtre déjà présent dans `Coach.build` |
| `PreferredQualityHypothesis` | Qualité préférée, instant = `now` | `CoachPreferences` |
| `FocusGoalsHypothesis` | `coachGoalIds` | `Coach.focusedGoals` |
| `DeclaredPriorityHypothesis` | Priorité 0,5 à 1,5 | Classement du Coach |
| `ComplementaryDisciplineHypothesis` | Discipline de la séance complémentaire | `SportPlanner.plan(..., disciplineProvider)` |
| `PauseDisciplineHypothesis` | `availability[sport] = paused` | Moteurs qui lisent déjà cette carte |
| `TravelWeekHypothesis` | Annulations datées + indisponibilités `simulation-travel-` | `SportPlanner` |
| `FewerConditionalProposalsHypothesis` | Retire les dernières propositions du classement déjà produit | N'appelle pas un autre classeur |
| `WithoutEquipmentHypothesis` | Drapeau existant | `Coach.build(..., withoutEquipment = true)` |
| `BundleHypothesis` | Dans l'ordre, ou refus du tout si contradiction | — |

Une hypothèse refusée ne produit pas de trajectoire. Le refus est une phrase. Les faits d'origine restent intacts.

Sortie : `SimulationReport`.

- `baseline` : trajectoire actuelle ;
- `arms` : une lecture par hypothèse ;
- `comparisons` : chaque hypothèse contre la trajectoire actuelle, puis les hypothèses deux à deux, dans l'ordre demandé ;
- `drafts` : `TrajectoryActionDraft(state = "BROUILLON", persisted = false)` ;
- `limits` : les garde-fous, aussi exposés par `TrajectorySimulator.limits`.

Chaque bras porte les séances conditionnelles et leurs minutes, les séances engagées et leurs minutes, les séances complémentaires, les annulations, les blocs d'indisponibilité, la somme des minutes hebdomadaires **déclarées** (null s'il n'y a pas de budget valide), les objectifs (`GoalOutlook`), les contraintes, les notes, et la provenance (`Coach.build`, `CoachPeriodization`, `WeeklyBudgets` / `StructuredAvailability`, `SportPlanner.plan`).

`GoalOutlook` ne dit pas qu'une course sera réussie :

- `COVERED`, `NOT_COVERED_NOW`, `INCOMPLETE` reprennent les statuts de `CoachCoverage` ;
- `DEADLINE_TO_REVIEW` reprend la phase `REVIEW` : l'échéance est passée, aucun résultat n'est déduit ;
- `UNKNOWN` si le Coach ne s'est pas prononcé.

Pour une restriction à durée déclarée, `afterRestriction` est une seconde lecture à l'instant `until`, avec le même historique. La phrase du bras le dit : aucune progression physiologique. La restriction n'est plus active parce que la règle existante est `until > instant`.

`TrajectorySimulator.digest` projette le rapport en `TrajectorySimulationDigest`, sérialisable, sans les plans complets. Utile pour un échange en lecture seule. La sérialisation ne persiste rien.

## Garde-fous

- Aucune écriture de journal, de base, de sauvegarde, de préférence ou d'engagement. Les tests comparent l'empreinte des faits avant et après, y compris après un refus.
- Les sources du moteur ne contiennent ni `SQLCipher`, ni `SharedPreferences`, ni `System.currentTimeMillis`, ni générateur aléatoire.
- Pas de VO2max, de FTP, de chrono projeté ni de gain de forme. Une échéance est une date déclarée. Une minute est une minute de planification (engagement, proposition ou estimation conditionnelle).
- Même entrée, même sortie. Les dates des preuves sont injectées. Les sommes de jours restent stables d'un fuseau à l'autre parce que les instants de test partagent la même heure UTC : `Coach.build` continue d'appeler `GoalDates.days` avec le fuseau par défaut de la JVM, et ce comportement n'a pas été modifié.
- Pas d'écran Compose, pas de modification des interfaces de Claude.
- Profils synthétiques uniquement (objectifs, cours et activités fabriqués).
- Adopter une hypothèse n'est pas implémenté. Le brouillon est explicite.

## Scénarios et résultats

Instant commun, sauf le changement d'heure : lundi 2 novembre 2026, 09:00, `Europe/Paris`. Marathon synthétique de 42 km (`run_42k`), allure facile déclarée 390 s/km, quatre cours récurrents de 60 min (lundi, mercredi, vendredi, dimanche, 18:00), fenêtres 15:00–23:00, budget de séance 60 min. Aucun test standardisé : le travail spécifique n'est pas inventé.

| Scénario | Résultat vérifié |
| --- | --- |
| Hypothèse vide | `CoachTrajectory` identique à `Coach.build`. `SportPlanner.Plan` identique à `SportPlanner.plan` |
| Marathon, une course de moins (dimanche suspendu) | Engagements 4 → 3, minutes engagées 240 → 180 sur la semaine du 2026-11-02. Trajectoire conditionnelle inchangée : 5 propositions, 146 min. Complémentaire datée inchangée : 1 séance, 47 min. Delta `REMOVED` sur `run-dim` |
| Course reportée de 4 semaines | Échéance +10 jours, phase `SPECIFIC` → +38 jours, phase `DEVELOPMENT`. L'échéance d'origine n'est pas modifiée |
| Blessure de 2 semaines (`no_run`, genou) | Les plans `custom-running-*` disparaissent. Objectif `NOT_COVERED_NOW`. Contrainte `RESTRICTION` respectée. Notice du moteur : « Une restriction active concerne la course… ». À l'instant de fin déclarée, l'endurance facile revient, historique vide, note « aucune progression physiologique » |
| 5 h déclarées → 3 h | Somme déclarée 300 → 180 min (5×60 puis 5×36). Les cours engagés restent à 240 min : les budgets bornent la séance complémentaire, pas les cours. Complémentaire 47 min (budget du jour 60) → 35 min (budget du jour 36) |
| Semaine de voyage (7 jours) | Minutes engagées 240 → 0, 4 cours annulés, 7 indisponibilités, 0 séance complémentaire. Trajectoire conditionnelle inchangée. Les indisponibilités ne comptent pas comme de l'entraînement |
| Trois hypothèses | 3 bras, 6 comparaisons (3 contre la trajectoire actuelle, 3 deux à deux), mêmes chiffres que ci-dessus, rapport égal à un second appel |
| Course prioritaire | Notice « préférence est prise en compte » et raison « Choix personnel suivi » sur la première proposition |
| Complément remplacé par la natation | La trajectoire conditionnelle ne change pas. La séance complémentaire du marathon est `SessionKind.SWIM`, sport `swim`, 24 min. La mobilité garde sa séance `MOBILITY` |
| Une proposition conditionnelle de moins | 5 → 4 propositions, 146 → 126 min. Les candidats, la périodisation et les arbitrages restent ceux de `Coach.build`. Aucune date n'est ajoutée |

## Cas limites vérifiés

- Aucun objectif, fenêtres vides : couverture vide, calendrier `NOT_A_CALENDAR`.
- Allure facile absente : contrainte `MISSING_EASY_PACE` non respectée, notice « allure facile », aucun plan `custom-running`.
- Échéance passée : phase `REVIEW`, outlook `DEADLINE_TO_REVIEW`, explication contenant « jamais déduits », statut d'objectif toujours actif.
- Deux objectifs : l'arbitrage du rapport est exactement `CoachPeriodization.arbitrate` avec le même drapeau de séance partagée que les candidats du Coach.
- Échéance à la fois déplacée et fixée, ou discipline à la fois en pause et préférée : refus, trajectoire nulle, faits inchangés.
- Budget 0 min : refus par `WeeklyBudgets`, carte d'origine conservée.
- Objectif inconnu : refus, rien n'est créé.
- Horizon 120 jours : planning non appelé, raison citant la borne de 31 jours, trajectoire conditionnelle égale à `Coach.build`.
- Dimanche 25 octobre 2026, 18:00 à Paris : l'occurrence reste à 18:00 après le changement d'heure. Deux appels identiques.
- Signal d'alerte : aucune séance, contrainte `RED_FLAG` respectée, la note dit qu'il n'y a pas de diagnostic.
- Activité synthétique déjà au journal : la liste d'activités est la même après trois hypothèses.
- Digest JSON aller-retour égal, brouillon non persisté. Le texte cite l'interdiction de VO2max et de FTP ; il ne contient pas de valeur physiologique.

## Limites assumées

- Les cinq propositions de `Coach.build` ne sont pas une semaine. Sur le marathon synthétique sans test récent, l'horizon conditionnel répète l'endurance facile : c'est le classement du Coach (« besoin récurrent »), pas une séance datée supplémentaire.
- Suspendre un cours ne change pas `Coach.build`, parce que le Coach ne lit pas les engagements. L'écart est dans le planning daté. Le rapport le sépare.
- Les budgets hebdomadaires ne réduisent pas la durée des cours déjà engagés. Ils bornent la séance complémentaire, et un jour absent reste inconnu.
- Une douleur est jugée à l'instant de calcul, pas créneau par créneau. La reprise est une seconde planification au même historique, pas une prévision de forme après deux semaines d'entraînement.
- Le voyage est modélisé avec les outils existants (exception d'annulation + engagement d'occupation des fenêtres). Sans fenêtre utilisable, les cours de l'intervalle sont annulés sur la copie, mais les créneaux libres ne sont pas garantis vides : la note le dit.
- Au-delà de 31 jours, il n'y a pas de calendrier. Le simulateur ne découpe pas l'horizon en plusieurs appels pour faire semblant.
- `filterByToday` reste en jour UTC. Le corriger changerait un comportement existant hors du besoin.
- Aucune interface n'est branchée. Pas de curseur, pas de Fil du temps, pas de catalogue des capacités.

## Passation

### Claude — Fil du temps P5

Consommer `SimulationReport` sans rappeler les moteurs. Afficher deux couches : le passé et les engagements en trait plein, les propositions conditionnelles et les créneaux `ESTIMATED_FROM_WINDOWS` en fantôme, avec le mot « estimation ». Les identifiants d'hypothèse (`hypothesisId`) et les `PlanDelta.id` sont stables pour superposer les écarts. `afterRestriction` est une seconde lecture, à légender comme telle. Ne pas transformer `conditionalMinutes` en volume de semaine. Les phrases de `notes`, `calendarReason`, `PlanDelta.explanation` et `SimulatedGoal.blockers` viennent des moteurs ou du refus ; les montrer telles quelles. Aucun chiffre de forme.

### Codex — catalogue des capacités et cartes d'action P4

Déclarer une capacité de lecture, par exemple `simulateTrajectory`, dont les arguments sont `SimulationRequest` et dont l'effet est « aucun ». Le résultat à montrer sur une carte est `TrajectoryActionDraft` : `state` vaut `BROUILLON`, `persisted` vaut `false`, `summary` décrit les écarts de comptes. Valider ou annuler n'est pas dans ce module : la carte future devra réappliquer l'hypothèse par les écritures déjà existantes (réglages, engagements, objectifs), jamais en réinjectant le rapport comme un journal. `TrajectorySimulationDigest` peut servir de charge utile lisible. Ne pas exposer de fonction qui écrirait `Input` ou SQLCipher depuis ce rapport.

## Deuxième génération (raccord P5, lots A à F)

La branche `grokbot/p6-v2-fil-du-temps-2027` est partie du HEAD P5 d'alors, `23123626dc881a3de683623ce5f0057e773dc24d`. Le moteur de la PR #175 y est reçu **une seule fois**, par cherry-pick de `52da0990` puis `a84cc90a` (nouveaux SHA `fc582ae8` et `4bbe9130`). Codex doit recevoir **cette** branche, pas #175 en parallèle : sinon le même moteur arriverait deux fois.

Le contrat officiel P6 est arrivé ensuite sur `claude/ux-entrainement-20261026` au SHA `284e8dc335b42298b83b8a14bf541b24e863a470` (un commit après `23123626`, PR #165). Il est intégré par **fusion**, sans rebase. `LifeTimeline.kt` n'est pas modifié de notre côté. `FutureArm` est le contrat. `FilTimelineAdapter`, qui remplissait `TimelineProjection`, est retiré : il faisait concurrence à l'adaptateur que Claude confie à Codex.

### Faits pour le Fil (lot A)

`TrajectoryTimeline.read` classe chaque valeur et recopie l'instant, l'identifiant d'engagement et l'identifiant de plan déjà calculés. Il ne construit pas de `FutureArm`. Une proposition de `Coach.build` reste sans jour. Une échéance, une restriction, une indisponibilité ou un budget ne deviennent pas une séance datée : `ghostOnFil` reste faux.

Chaque item porte `standing`, `methodFr`, `limitsFr` et `origin`.

### Correspondance SimulationReport → FutureArm

Codex remplit `FutureArm`. La table dit d'où copier chaque champ. Le digest JSON ne suffit pas : il ne contient ni les séances du Coach, ni les occurrences. Il faut le `SimulationReport` vivant et `TrajectoryTimeline.read`.

| Champ `FutureArm` | Source | Tenue |
| --- | --- | --- |
| `id` | `SimulationArm.hypothesisId` | Complet |
| `labelFr` | `SimulationArm.label` | Complet |
| `calendarFr` | `SimulationArm.calendarPhraseFr` | Complet. Bras calculé : `CalendarReading.phraseFr` (« Engagements datés », « Estimé depuis les fenêtres déclarées », « Non calendaire : propositions sans date », « Engagements datés au-delà de 31 jours, sans séance complémentaire »). Bras refusé : « Hypothèse refusée : aucun calendrier calculé. » La raison longue reste dans `calendarReason` |
| `dated` | Items `DATED_ENGAGEMENT` et `DATED_COMPLEMENTARY` avec `ghostOnFil`, via `TrajectoryTimeline.read` | Complet pour la séance. `at` → `TimelineEvent.at`. Jour civil du fuseau du rapport → `day`. `engagementId` → `PlannedRef`. `planId` → `ProposalRef.planId` (null si le plan n'existe pas). `low` en minutes, unité `min`, × 60 → `seconds`. `Lane.of(sport)` pour le couloir. `origin` → `sourceFr`. `methodFr` → `detailFr`. `limitsFr` → `caveatFr` seulement si le statut est `ESTIMATE`. `distanceM` reste null : aucune distance n'est calculée. Nature `PLANNED` ou `PROPOSED` |
| `ProposalRef.startable` | Règle du Fil, pas une donnée du moteur | Partiel. `PlanningAgenda` pose `startable = (jour civil == jour de l'instant affiché)`. Le moteur fournit `at`, `day` et `zoneId`. Il ne stocke pas le booléen, qui dépend de l'instant de l'écran |
| `conditional` | `SimulationArm.conditionalPairs()` : `(plan.name, estimatedMinutes)` dans l'ordre de `Coach.build` | Complet. Les noms en double sont conservés. `FilItem.planId` distingue deux séances de même nom, mais `FutureArm.conditional` ne porte que la paire. Aucune date |
| `goalsFr` | `SimulationArm.goalsFr()` : `(goal.name, coverage)` | Complet quand `coverage` est le statut du Coach (« Couverture complète disponible », « Couverture complète partielle », « Non couvert maintenant », « Prescription incomplète écartée »). Partiel si `coverage` est null : la seconde phrase est « Couverture absente du calcul Coach.build. », qui n'est pas un statut du Coach et ne paraphrase pas `GoalOutlook` |
| `refusedFr` | `SimulationArm.refusedFr` (`refusal` si `accepted == false`, sinon null) | Complet pour un refus total : les listes `dated`, `conditional` et `goalsFr` restent vides. Impossible d'y mettre un écart partiel. `calendarGapFr` (horizon non calendaire ou engagements seuls au-delà de 31 jours) et les phrases « non calculable » de `TrajectoryReadings` doivent rester hors de ce champ : le KDoc de Claude ne dessine alors aucune trajectoire, alors que des séances existent encore |
| `provenanceFr` | `SimulationProvenance.lineFr` | Complet. Les quatre moteurs, séparés par « · ». Les `notes` du bras n'y sont pas mêlées |

`calendarGapFr` n'est pas un champ de `FutureArm`. Il existe pour que l'écart partiel ait une phrase sans emprunter `refusedFr`.

La preuve de bout en bout est dans `FutureArmCorrespondanceTest` (tests uniquement). Le moteur, lui, ne référence pas `FutureArm`.

### Scénarios comparables (lot B)

Instant de référence sauf mention : lundi 2 novembre 2026, 09:00, Europe/Paris. Marathon synthétique, quatre courses de 60 min.

| Scénario | Résultat du moteur |
| --- | --- |
| Disponibilité : lundi 60→10 min, les trois autres jours restent à 60 | Engagements inchangés, 240 min. Budgets déclarés 240→190. Propositions conditionnelles toujours 5. Aucune baisse d'exposition déduite |
| Budget de séance 60→36 min | Engagements toujours 240 min. Les courses faciles de 37 min sortent. Le classement reste à 5 places (146→112 min) : le soutien course, la fondation et la mobilité remplissent. C'est un risque d'exposition, pas une perte de forme |
| Natation club, mardi 16:00, 45 min | Minutes engagées 240→285. Aucune amélioration physiologique. Le mardi 3 novembre 2026 porte l'engagement `swim` |
| Échéance 120→18 jours | `DEVELOPMENT` → `SPECIFIC`. Aucune réussite garantie |
| Restriction `no_run` 14 jours, avec un objectif mobilité | Les plans `custom-running-*` sortent. La contrainte est respectée. La forme à la reprise n'est pas calculée |
| Course, force relative, préhension, judo club | Au moins trois arbitrages de `CoachPeriodization`. La préhension sans test récent est bloquée, pas inventée. Aucune compatibilité physiologique certaine |

### Calendrier civil (lot C)

Point de réception Codex, rétrocompatible :

- `Coach.build(..., zone = ZoneId.systemDefault())` : le défaut historique reste le fuseau JVM. Le simulateur passe le fuseau déclaré.
- `CoachPeriodization.review(goal, now, zone)` : la signature à deux arguments délègue au fuseau JVM.
- `StructuredAvailability.filterByToday` sans fuseau reste en jour UTC. L'overload avec `ZoneId` lit le jour civil. Le simulateur utilise celle-là.
- `SportPlanner.plan(..., commitmentsOnly = false)` : défaut inchangé, horizon 1..31. `commitmentsOnly = true` lit les occurrences déclarées jusqu'à 1096 jours et ne place **aucune** séance complémentaire.

Au-delà de 31 jours avec des engagements : calendrier `COMMITMENTS_ONLY`. Sur 100 jours à partir du 2 novembre 2026, les quatre récurrences donnent exactement les lundis, mercredis, vendredis et dimanches de l'intervalle, à 18:00, propositions vides. Sans engagement, ou au-delà de 1096 jours : `NOT_A_CALENDAR`, rien n'est inventé.

Lundi 2 novembre 2026 00:30 à Paris, échéance le même jour à 22:00 : phase `EVENT_DAY` (0 jour civil). Le même calcul sans fuseau, sur une JVM en UTC, donne 1 jour. Le cours de 00:30 reste le 2 novembre à Paris ; son instant UTC tombe le 1er novembre. La semaine ISO retenue est celle du 2 novembre. Le dimanche 28 mars 2027, 18:00, reste à 18:00 après le passage à l'heure d'été.

### Incertitude (lot D)

`ValueStanding` sépare conséquence déclarée, calcul exact, proposition conditionnelle, estimation, donnée manquante et scénario non calculable. Les phrases de `TrajectoryReadings` portent un seul statut.

### Performance (lot E)

Sur `dab912be`, la qualification du module a mesuré 400 activités synthétiques et 3 hypothèses en 75 ms, puis 2 000 activités et 1 hypothèse en 142 ms. Un passage ciblé précédent, même code, avait donné 195 ms et 168 ms : l'écart est celui d'une JVM déjà chaude, pas une optimisation. Aucun cache ajouté. Deux appels restent identiques. Les listes d'activités d'entrée restent les mêmes objets.

### Cartes d'action (lot F)

`TrajectoryAdoption.card` donne l'hypothèse, les paramètres, l'état d'origine, l'état recalculé, les différences, les préconditions et l'empreinte SHA-256 des faits. `persisted` est faux. `verify` renvoie faux si l'empreinte a changé et exige un recalcul. Aucune écriture.

### Passation v2

- Claude : le contrat `FutureArm` est le sien. L'écran compare le bras à la trajectoire actuelle sans le mêler aux faits. `LifeTimeline.kt` n'est pas à modifier pour recevoir le moteur.
- Codex : intégrer la PR #180, pas #175. L'adaptateur `SimulationReport` → `FutureArm` lui appartient. La table ci-dessus est la correspondance. Ne pas réintroduire un adaptateur vers `TimelineProjection`. `ProposalRef.startable` se calcule comme dans `PlanningAgenda`. Un écart partiel (`calendarGapFr`, forme à la reprise, séances complémentaires non calculées) ne va pas dans `refusedFr`. Les points d'extension (`zone`, `filterByToday` avec fuseau, `commitmentsOnly`) restent à paramètre par défaut. La capacité reste en lecture seule. La carte future compare l'empreinte avant d'écrire par les chemins déjà existants.

## Preuves de la première génération

Les deux passages de la première génération ont été mesurés sur `52da09909427b148c97b2491e50b8ece436eaa36`, avant le cherry-pick. JDK `17.0.20.1` (`JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`). Gradle `9.6.0`.

| Catégorie | Commande | Résultat |
| --- | --- | --- |
| Compilation | `:domain-model:compileKotlin`, `:content:compileKotlin`, `:engine-core:compileKotlin`, `:engine-core:compileTestKotlin` | Succès. Au passage du module, ces tâches étaient `UP-TO-DATE` : le même arbre avait déjà compilé lors du test ciblé. Code de sortie du build : 0 |
| JVM ciblé | `./gradlew :engine-core:test --tests com.programmesport.TrajectorySimulatorTest` | 13 tests, 0 échec, 0 erreur, 0 ignoré, code de sortie 0. XML `2026-10-27T00:54:52.985Z` |
| JVM module `engine-core` | `./gradlew :engine-core:test` | 202 suites, **1718 tests, 0 échec, 0 erreur, 0 ignoré**, code de sortie 0. `BUILD SUCCESSFUL` en 22 s. Dernier XML `2026-10-27T00:57:41.191Z`. `TrajectorySimulatorTest` : 13/13 dans cette même passe |
| Robolectric | non lancé | `app-ui` n'est pas modifié |
| Instrumentation | non lancée | aucun écran, aucun appareil |

## Preuves ciblées de la deuxième génération

JDK 17.0.20.1, Gradle 9.6.0. Les tests ciblés ont validé l'arbre devenu `dab912be942868880d5621c8801bb9b55301d434`. La qualification des modules a été relancée sur ce SHA.

| Catégorie | Commande | Résultat sur `dab912be` |
| --- | --- | --- |
| Compilation | `engine-core` et `experience-2027`, main et tests | Succès. Au passage de qualification les tâches étaient `UP-TO-DATE` (même arbre déjà compilé). Exit 0 du build |
| JVM ciblé, avant le commit | `TrajectorySimulatorTest` 13, `TrajectorySimulatorV2Test` 12, `FilTimelineAdapterTest` 1, `LifeTimelineTest` 6 | 0 échec. XML entre `2026-10-27T02:19:40Z` et `02:19:45Z` |
| JVM module `engine-core` | `./gradlew :engine-core:test` | **203 suites, 1730 tests, 0 échec, 0 erreur, 0 ignoré, exit 0**. Dernier XML `2026-10-27T02:21:36.754Z` |
| JVM module `experience-2027` | `./gradlew :experience-2027:test` | **67 suites, 406 tests, 0 échec, 0 erreur, 0 ignoré, exit 0**. Dernier XML `2026-10-27T02:21:43.632Z`. `LifeTimelineTest` inclus, contrat P5 inchangé |
| Robolectric | non lancé | `app-ui` n'est pas modifié |
| Instrumentation | non lancée | aucun écran, aucun appareil |

## Preuves de l'alignement FutureArm

Mesurées sur `fc9fdd3cbb47f02495219e08d96fe5435e5991a7`, après la fusion de `284e8dc335b42298b83b8a14bf541b24e863a470`. JDK 17.0.20.1. Gradle 9.6.0. Une seule commande : `./gradlew :engine-core:test :experience-2027:test`. `BUILD SUCCESSFUL`, code de sortie 0, en 34 s.

`fb9bab69` n'est pas un SHA mesuré : `lineFr` y était appelé comme une fonction, `:engine-core:compileTestKotlin` a échoué, aucun test n'a tourné. `fc9fdd3c` corrige cet appel.

| Catégorie | Résultat sur `fc9fdd3c` |
| --- | --- |
| Compilation | `engine-core:compileKotlin` et `experience-2027:compileKotlin` étaient `UP-TO-DATE` (déjà compilés sur cet arbre). `compileTestKotlin` des deux modules a tourné. Exit 0 |
| JVM `engine-core` | **203 suites, 1731 tests, 0 échec, 0 erreur, 0 ignoré**. Dernier XML `2026-10-27T07:17:25.914Z`. `TrajectorySimulatorTest` 13, `TrajectorySimulatorV2Test` 13 |
| JVM `experience-2027` | **68 suites, 414 tests, 0 échec, 0 erreur, 0 ignoré**. Dernier XML `2026-10-27T07:17:04.447Z`. `FutureArmCorrespondanceTest` 1, `LifeTimelineTest` 6. Les 8 tests de `CopilotSurfacesTest` viennent de la fusion Claude et passent |
| Robolectric | non lancé |
| Instrumentation | non lancée |

L'écart 1730 → 1731 est le test `lesFaitsSuffisentARemplirFutureArmSansDateInventee`. L'écart 406 → 414 est les 8 tests de Claude (`CopilotSurfacesTest`) : `FilTimelineAdapterTest` est retiré, `FutureArmCorrespondanceTest` le remplace. Aucun test existant n'a été neutralisé. Aucun échec de la base `284e8dc3` à isoler.

## Troisième génération — horizons longs

La branche `grokbot/p6-v3-trajectoires-longues-2027` part de la tête vérifiée de #180, `012605f18ed1aa6cb362c187d7fc714f9d511928`. Le code mesuré de cette génération est `da6a972906d84338fff12ea689c7a1c393377cda`. #165 est restée à `284e8dc3` : aucune fusion supplémentaire. #181 (`5222326e`, Codex) n'est pas reçue. Codex doit recevoir **la PR #183**, pas #180 en plus : #180 est déjà dedans.

`LifeTimeline.kt` n'est pas modifié. Aucun adaptateur `FutureArm` n'est ajouté.

### Ce que le code savait déjà au-delà de 31 jours

`SportPlanner.plan(..., commitmentsOnly = true)` développe les occurrences déclarées de 32 à 1096 jours, sans séance complémentaire. Le simulateur v2 exposait ce plan dans `SimulationArm.planning` et, passé 1096 jours, mettait `planning` à null avec `NOT_A_CALENDAR`.

### Ce que la v3 ajoute

`LongHorizonReading` (`SimulationArm.horizonReading`) range, sans date inventée :

| Catégorie | Champ |
| --- | --- |
| Engagements enregistrés | `recordedEngagements` (la fiche, pas son développement) |
| Occurrences récurrentes calculables | `occurrences` (jour civil et heure du fuseau de l'engagement, durée écoulée) |
| Indisponibilités | `unavailability` |
| Propositions non datées | `undatedProposals` (nom, minutes, identifiant de plan ; aucun jour) |
| Périodes inconnues | `unknown` : `COMPLEMENTARY_NOT_CALCULATED`, `BEYOND_CALCULABLE_HORIZON`, `NO_ENGAGEMENT_ON_LONG_HORIZON`, `NOT_A_CALENDAR` |
| Échéances | `deadlines`, avec `insideCalculable` |

Passé 1096 jours, `planning` reste null (le contrat v2). La lecture longue garde les occurrences des 1096 premiers jours et une bande inconnue ensuite. Rien n'est prolongé dans cette bande.

### Cas chiffrés

Instant de référence sauf mention : lundi 2 novembre 2026, 09:00, Europe/Paris. Quatre courses de 60 min à 18:00. Marathon synthétique.

| Cas | Avant | Après |
| --- | --- | --- |
| Horizon 400 jours, quatre récurrences | 4 engagements enregistrés. 229 occurrences (lundis, mercredis, vendredis, dimanches), 18:00, 60 min écoulées. Propositions du Coach sans date. Bande `COMPLEMENTARY_NOT_CALCULATED` jusqu'au 7 décembre 2027. Échéance à +200 jours dans la fenêtre | Identique au second appel |
| Horizon 2000 jours, échéance à +1500 jours | `planning` null, calendrier `NOT_A_CALENDAR`. 626 occurrences sur 1096 jours (jusqu'au 2 novembre 2029). Bande inconnue jusqu'au 24 avril 2032. L'échéance est hors fenêtre. Les propositions restent sans date | Le préfixe n'est pas un calendrier exposé |
| 25 octobre 2026, cours du dimanche 18:00 | Semaine du 23 octobre. Les dimanches 25 octobre et 1er novembre restent à 18:00, durée écoulée 60 min. L'UTC de 18:00 est 17:00 le même dimanche | Inchangé |
| 30 janvier 2026, cours du vendredi | 30 janvier et 6 février, 18:00, fuseau de l'engagement `Europe/Paris` | Le mois ne décale pas le jour |
| 28 décembre 2026, cours du lundi | 28 décembre 2026 et 4 janvier 2027, 18:00 | L'année ne décale pas le jour |
| Lundi 2 novembre 2026 00:30 Paris, cours à 00:30, échéance à 22:00, puis fuseau `America/New_York` | Jour civil Paris : 2 novembre 00:30. UTC : 1er novembre. Phase `EVENT_DAY`, 0 jour. Fuseau de l'engagement : Paris | L'instant du cours est le même. Heure civile Paris inchangée. Phase `FRESHNESS`, 1 jour. `planningZoneId` = `America/New_York` |
| Voyage du 23 au 29 octobre 2026 | Le dimanche 25 octobre est annulé. Le 1er novembre reste un cours à 18:00. Les blocs de voyage sont des indisponibilités, pas des séances | L'entrée n'est pas modifiée |
| Bundle : lundi 60→10, `no_run` 14 jours, sans matériel, échéance −102 jours, natation mardi 45 min, judo jeudi 90 min, objectifs course/force/préhension, 3 activités passées | Échéance 120 jours, `DEVELOPMENT`. Budgets déclarés 240 min. Engagements 330 min (4×60 + 90). 5 engagements. Journal et douleur d'origine vides de restriction | Échéance 18 jours, `SPECIFIC`. Budgets 190. Engagements 375 min. `swim` et `run-lun` présents. Plans `custom-running-*` absents des propositions sans date. Au moins 3 arbitrages. Notice « sans matériel ». L'entrée d'origine est intacte |
| Même bundle plus un engagement introuvable | — | Refus entier, trajectoire null, phrase « introuvable ». L'échéance et les engagements d'origine restent |
| Causes du bundle | — | `CLOSER_DEADLINE` pour l'échéance, `REDUCED_AVAILABILITY` pour le budget, `ADDED_ENGAGEMENT` pour le volume engagé, `INDETERMINATE` pour les propositions conditionnelles (plusieurs causes déclarées peuvent les changer). Le journal est cité comme inchangé (`REALIZED_ACTIVITY`) |
| Note libre d'une activité | Empreinte par source. `ACTIVITY_NOTES` n'est pas lue par le simulateur | `matches` faux, source dans `irrelevantChanges`, raison « recalcul » et « pas une autorisation ». Un changement d'échéance est dans `relevantChanges` (`GOALS`) |

`INSUFFICIENT_BUDGET` est posé seulement quand un refus de planning nouveau contient `DECLARED_BUDGET`. Le bundle ci-dessus ne produit pas ce refus : le budget déclaré change, les cours engagés non. `MISSING_DATA` suit le même principe sur les contraintes dont le code contient `MISSING`.

### Parcours de fuseau

Le simulateur passe par le fuseau déclaré : `Coach.build`, `CoachPeriodization.review`, `GoalDates` via cet appel, `filterByToday` à quatre arguments, `SportPlanner` (`CivilInstant`), les décalages d'échéance et de restriction, le voyage, `DeclareZoneHypothesis`, les bandes de `TrajectoryLongHorizon`.

Signatures historiques, non modifiées, points de réception Codex :

- `StructuredAvailability.filterByToday` et `dayOfWeek` sans fuseau : jour UTC. Le lundi 2 novembre 2026 00:30 à Paris est un dimanche UTC.
- `GoalDates` sans zone, `Coach.build` sans zone, `CoachPeriodization.review` à deux arguments : `ZoneId.systemDefault`.
- `RunningPrograms`, `TrainingPrograms`, `GoalDrafts`, `AdaptiveRoadmapEngine` appellent `GoalDates` sans zone.

Le 28 mars 2027 à 18:00 reste couvert par le test v2.

### Performance

Sur `da6a9729`, 10 000 activités synthétiques sur plusieurs années (trou de juin-juillet 2024, fuseaux Paris et New York, sources importées et manuelles), 3 hypothèses. La sortie du test donne `P6v3 perf activites=10000 hypotheses=3 ms=1200 memoireDeltaOctets=135136`. Le delta mémoire est une seule lecture après GC (`totalMemory − freeMemory`), bruitée, sans seuil. 1 200 ms pour ce volume ne justifie pas une réutilisation. Aucun cache. Le second appel est égal au premier. Les listes d'entrée ne sont pas réécrites.

### Qualification (SHA mesuré `da6a9729`)

JDK 17.0.20.1. Gradle 9.6.0. `./gradlew :engine-core:test :experience-2027:test`. `BUILD SUCCESSFUL`, exit 0, en 43 s.

| Catégorie | Résultat |
| --- | --- |
| Compilation | Exit 0 dans la même invocation. `experience-2027` : `compileKotlin` et `compileTestKotlin` exécutés, avertissements préexistants seulement. |
| JVM `engine-core` | **204 suites, 1737 tests, 0 échec, 0 erreur, 0 ignoré**. Fichiers XML écrits à 09:35:11Z. Horodatage du dernier fichier `2026-10-27T09:35:06.371Z`. `TrajectorySimulatorTest` 13, `TrajectorySimulatorV2Test` 13, `TrajectorySimulatorV3Test` 6 |
| JVM `experience-2027` | **68 suites, 414 tests, 0 échec, 0 erreur, 0 ignoré**. Dernier XML `2026-10-27T09:35:28.722Z`. `FutureArmCorrespondanceTest` 1, `LifeTimelineTest` 6, `CopilotSurfacesTest` 8 |
| Robolectric | non lancé : `app-ui` n'est pas modifié |
| Instrumentation | non lancée |

Les six tests v3 couvrent le calendrier civil (heure d'été et d'hiver, fin de mois, fin d'année, fuseau, indisponibilité), la non-mutation de l'entrée, les conflits combinés, la comparaison causale, la performance, la fraîcheur d'adoption et le déterminisme du second appel.

### Contrats pour Codex

- Adaptateur `FutureArm` : toujours le sien. `horizonReading` donne les faits longs ; `undatedProposals` ne deviennent pas des `dated`.
- Catalogue P0 et cartes vivantes : `SimulationReport.causes` et `CauseDigest` portent des codes (`CauseCode`), des sujets, des références et le moteur. Une attribution ambiguë vaut `INDETERMINATE`, pas une phrase devinée.
- P4 : `TrajectoryAdoption.card` ajoute `sources` (empreinte et `readByEngine` par source) et `refusalReason`. `verify` refuse l'adoption dès qu'une source change, y compris une source non lue, et nomme les deux listes. `persisted` reste faux. Aucune écriture.

### Limites v3

Les propositions du Coach restent sans date. Au-delà de 31 jours, pas de séance complémentaire. Au-delà de 1096 jours, pas de prolongation des récurrences. `filterByToday` sans fuseau reste en UTC. Une douleur est jugée à l'instant du calcul. Pas de VO2max, de masse, de poids ni de chrono. Pas d'écran. Pas de cache.
