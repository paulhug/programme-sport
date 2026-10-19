# Pont typé Experience — séance à la demande (19 octobre 2026)

Statut : **CANDIDAT — NON INTÉGRÉ**. Codex assemble. Claude garde les mots et les composants.
Aucune réécriture de `OnDemandWords`, de `SessionSwitch2027`, du moteur, du Coach, du journal ou du stockage.

Base réelle de la branche : `725da3d41e1d64a358f99fee2383a2dad791033d` (`codex/beta-convergence-20261019`).
`57461b2c` en est un ancêtre. Le commit `f74c57624b0dff13816985e65a51851cdcc2a7a8` (#113) n'en est pas un :
la réception est `26453e8e`. Le contenu moteur de #113 (`SportReasons`, `StepPrescriptions`, `HyroxChain`,
`RunningGoals`, preuves `docs/evidence/grokbot3/sport-canonical-port/`) est identique entre ce SHA et le HEAD.

Contrat Claude lu à `f11af17c2359e1236df4f71a76e3c728212b954e` sur `claude/youthful-faraday-jfif52`
(`docs/contracts/CHANGER-SEANCE-PORTAGE-20261019.md`, checkpoint L-CL-26). Ce fichier n'est pas sur #112.
`SessionSwitch.kt` et `SessionSwitch2027.kt` non plus : ils ne sont pas modifiés ici.

## API

`experience-2027/…/training/OnDemandTypedAdapter`.

| Entrée | Sortie |
| --- | --- |
| `SessionOnDemand.proposeExplained` + `SessionProof?` | `OnDemandBridge` |
| `RunSessionsOnDemand.explain` + la requête + `SessionProof?` | `OnDemandBridge` |
| `MultisportOnDemand.explain` + la requête + `SessionProof?` | `OnDemandBridge` |
| `HyroxPrograms.explain` + la requête + `SessionProof?` | `OnDemandBridge` |

`SessionProof` est facultative et vaut `null` par défaut. Les appels déjà écrits compilent sans la passer.

`OnDemandBridge` n'est pas un type d'écran. Il porte les types déjà écrits :

- `plan` : la même instance que le moteur ;
- `report` : `OnDemandReport2027` ;
- `refusals` : une `Refusal2027` par raison de refus, même ordre, `engineText` = phrase historique ;
- `words` : `OnDemandWords.refusal(refusals, context)` ;
- `actions` : boutons admissibles ;
- `prescriptions` : `StepPrescriptions.Prescription` ;
- `said` : `Prescriptions.of` par étape ;
- `chain` : `HyroxChain.Chain` si `plan.sport == "hyrox"`, sinon null ;
- `refusalReasons` / `noticeReasons` : décisions du moteur, pour le diagnostic ;
- `runReference` : lecture technique d'une référence de course (pas un libellé) ;
- `unknownEquipmentIds` : identifiants absents du catalogue.

`refusalOf(reason)` et `actionsOf(reasons)` sont le cœur : code, faits, alternative. `sessionSwitchScene(bridge)`
recopie `words` en remplaçant les boutons par `actions`. C'est le `RefusalScene2027` attendu par
`SwitchOption.refusal` et `SwitchProposal.Refused`.

## Code SportReasons → refus et action

Une action n'existe que si l'alternative du moteur la nomme, et seulement si un `OnDemandAction2027` existe.
Un signal d'alerte (`RED_FLAG_PAIN`) retire toutes les actions, même si une autre raison propose un effort.
`RESTRICTION_NO_RUN_OR_IMPACT`, `PAIN_ZONE_BLOCKS_DISCIPLINE`, `SAFETY_REFUSAL` et `ANATOMICAL_LOAD_HIGH`
retirent les actions d'effort (`SEE_EASY_RUN`, `SEE_WITH_MINUTES`, `TAKE_LUC_LEGER`, `RESUME_SESSION`).

| Code | `OnDemandRefusal2027` | Action, si l'alternative le dit |
| --- | --- | --- |
| `CLIMBING_NOT_PRESCRIBABLE` | `CLIMB_NOT_GUIDED` | `RECORD_FREE_PRACTICE` et sport `climb` → `LOG_CLIMB` |
| `SWIM_INTERVALS_UNSUPPORTED`, `GUIDANCE_SWIM_REFERENCES_MISSING` | `SWIM_INTERVALS` | aucune (`RECORD_FREE_PRACTICE` nage : pas de bouton) |
| `HYROX_GOAL_REQUIRED` | `HYROX_NO_GOAL` | `CREATE_HYROX_GOAL` |
| `EASY_PACE_MISSING` | `HYROX_NO_EASY_PACE` | `SET_EASY_PACE` |
| `RUN_REFERENCE_MISSING`, `GUIDANCE_TAKE_RUN_TEST` | `RUN_TEST_MISSING` | `TAKE_RUN_TEST` → `TAKE_LUC_LEGER` |
| `GUIDANCE_EASY_RUN_AVAILABLE` | `EASY_RUN_STILL_OFFERED` | `SWITCH_TO_EASY_RUN` → `SEE_EASY_RUN` |
| `LONG_RUN_NO_BASE`, `LONG_RUN_BASE_TOO_SHORT` | `LONG_RUN_BASE_MISSING` | `BUILD_EASY_RUN_BASE` → `SEE_EASY_RUN` |
| `BUDGET_TOO_SHORT` | `DURATION_TOO_SHORT` si `alternative.minutes` ou `facts.requiredMinutes` > 0, sinon `UNKNOWN` | `REQUEST_AT_LEAST_MINUTES` → `SEE_WITH_MINUTES` |
| `SESSION_ALREADY_ACTIVE` | `SESSION_OPEN` | `RESUME_OR_STOP_SESSION` → `RESUME_SESSION` |
| `PROPOSAL_DECLINED_TODAY` | `UNKNOWN` | aucune (la phrase est la même que la séance en direct ; le code tranche) |
| `RED_FLAG_PAIN` | `RED_FLAG` | aucune, y compris `CONSULT_PROFESSIONAL` |
| `DISCIPLINE_PAUSED` | `SPORT_PAUSED` | `REACTIVATE_DISCIPLINE` → `OPEN_PREFERENCES` |
| `SESSION_TYPE_NOT_APPLICABLE` | `UNKNOWN` | aucune |

Référence Luc Léger, lue sur les faits (`RunReferenceReading`, fenêtre `RunTrainingZones.WINDOW_DAYS`) :

| État | Fait |
| --- | --- |
| `ABSENT` | `RUN_REFERENCE_MISSING` et `reference == null` |
| `EXPIRED` | `reference.kind == LEGER_TEST` et `at` hors fenêtre |
| `UNUSABLE` | Léger présent dans la fenêtre mais `RunTrainingZones.fromShuttle` ne retient pas de palier (premier palier incomplet, test non standardisé) |
| `COOPER_WITHOUT_ZONES` | `COOPER_ESTIMATE`. `fromCooper` reste null. Aucune allure, `paceTestAt` null |
| `APPLIED_LEGER` | avis `RUN_ZONES_FROM_LEGER` ou allure `PaceBasis.LEGER_TEST` |

Le palier retenu est celui du moteur : dernier palier entièrement réussi, km/h du protocole converti en m/s puis en s/km par `RunTrainingZones`. Le pont recopie `paceLow` / `paceHigh` et `basisAt`. Il ne reconvertit pas. `RUN_ZONES_FROM_COOPER_ESTIMATE` est inatteignable tant que `fromCooper` retourne null ; s'il apparaissait, `paceTestAt` resterait null.

## Causes sans type d'écran

Elles restent `OnDemandRefusal2027.UNKNOWN`. Le code reste dans `refusalReasons`. La phrase va au diagnostic
(`engineText`, puis « Le moteur indique »), elle ne devient pas une cause.

`INVALID_DURATION`, `CONTRADICTORY_EQUIPMENT_REQUEST`, `DISCIPLINE_EXCLUDED_TODAY`, `RESTRICTION_NO_RUN_OR_IMPACT`,
`PAIN_ZONE_BLOCKS_DISCIPLINE`, `EQUIPMENT_NOT_CONFIRMED`, `POOL_NOT_CONFIRMED`, `NO_MAIN_EXERCISE_LEFT`,
`BLOCK_FULLY_RESTRICTED`, `FOCUS_NOT_COVERED`, `NO_TEMPLATE`, `SAFETY_REFUSAL`, `ANATOMICAL_LOAD_HIGH`,
`BODYWEIGHT_ONLY_CONFLICT`, `PLAN_INVALID`, `RUN_KIND_NOT_PRESCRIBABLE`, `RECOVERY_REDUCES_HYBRID`,
`NO_STATION_COMPATIBLE`.

Boutons absents de `OnDemandAction2027`, donc non proposés : `CONFIRM_EQUIPMENT_FOR_SESSION`,
`CONFIRM_SUPERVISED_POOL`, `WIDEN_EQUIPMENT`, `REQUEST_MOBILITY`, `CHOOSE_OTHER_DISCIPLINE`,
`ENTER_CARRIED_LOAD_AT_END`, `ENTER_LOAD_USED`, `RECORD_FREE_PRACTICE` hors escalade.

## Prescription transférée

Chaque étape : `StepPrescriptions.of(plan, intents)`, puis `Prescriptions.of(step, exercise)` pour la ligne déjà dite.

| Champ | Source | Inconnu |
| --- | --- | --- |
| Rôle, effort, type de travail | `Intent` du moteur. Sans intent : rôle du bloc, effort `UNKNOWN` | l'effort n'est pas deviné |
| Séries, répétitions, secondes, distance, côté | champs du `Step` | null reste null |
| Repos, tempo, RIR | `Step.rest`, `tempo`, `rir` | repos 0 = pas de repos dit (`restFr` null) |
| Charge, convention, unité, tare | `Load` entier + `StepPrescriptions.convention` | `kg` null. Jamais 0. `known == false` si `EQUIPMENT_UNKNOWN` |
| Poids du corps | `LoadKind.BODYWEIGHT`, `kg` null, `known == true` | — |
| Charge non confirmée aujourd'hui | avis `LOAD_REFERENCE_NOT_CONFIRMED` : le kg observé reste dans `facts.load` ; l'étape garde `EQUIPMENT_UNKNOWN` | le kg passé n'est pas prescrit |
| Matériel hors catalogue | `unknownEquipmentIds` | pas de nom inventé, pas de charge |
| Charge portée | `CARRIED_LOAD_UNKNOWN` → `CarriedLoad2027(null)` ; `CARRIED_LOAD_FROM_REFERENCE` → `facts.carriedKg` seulement s'il est là | le plafond « 20 % » n'est pas converti en kg |
| Allure | `Pace` du moteur, base `LEGER_TEST`, `DECLARED_EASY_PACE` ou `DEFAULT_PRUDENT_PACE` | pas de base Cooper prescrite |
| Échauffement, travail, retour au calme | `Role` / `Block` | — |
| Durée de transition HYROX | `HyroxChain.Transition.plannedSeconds` | reste `null`, `basis` null. Aucune phase ajoutée ni retirée |
| Volume | `VOLUME_FROM_REFERENCE`, `VOLUME_PRUDENT_NO_REFERENCE`, `LONG_RUN_CAPPED` : sport (ou `run` si `facts.runKind`), `plannedSeconds`, référence et facteur seulement s'ils sont tous deux présents | sinon `volume` null, la phrase historique reste le repli |
| `paceTestAt` | `at` de `RUN_ZONES_FROM_LEGER`, sinon `basisAt` d'une allure Léger | null pour Cooper, allure déclarée ou allure prudente |
| Durée estimée | `proposal.plan.estimatedMinutes`, ou `Coach.estimateMinutes` pour un `explain` direct | null sans plan |
| Budget | `facts.budgetMinutes`, sinon `request.minutes` | pas de 45 min inventé |
| Confirmations effectives | seulement `SessionProof` : `supervisedPool` ou `indoorBike` vrai, et accès moteur `GRANTED` | une preuve absente reste absente ; une règle ou un refus ne coche pas la case |
| Matériel de séance affiché | noms du catalogue pour `SESSION_EQUIPMENT_CONFIRMED` | — |

`replacedPlannedFr` reste null : le moteur ne nomme pas la séance prévue remplacée. L'hôte le fournit.

La tare (`Load.tare`, convention `ADDED_UNKNOWN_TARE`) voyage avec le `Load`. Les scénarios réels de cette
branche ne produisent pas de tare prescrite ; une masse machine non confirmée dans le matériel du jour
reste une charge inconnue, le kg observé ne quitte pas le fait.

## Branchement Codex

Remplacer, quand l'`explain` est disponible :

```text
blockers.map { OnDemandPhrases.refusal(it, sessionOpen) }
```

par `bridge.refusals`, puis :

- option prévisible : `SwitchOption.refusal = OnDemandTypedAdapter.sessionSwitchScene(bridge)` si `scene.predictable` ;
- refus après la durée : `SwitchProposal.Refused(sessionSwitchScene(bridge))` ;
- proposition : `OnDemandWords.lines(bridge.report, zone, now)` pour « À savoir », `bridge.said` pour la ligne de charge, `bridge.chain` pour les phases.

`OnDemandPhrases` reste le repli tant qu'un appel ne dispose que de chaînes. Ne pas l'appeler en plus du pont
sur les mêmes phrases : `OnDemandWords` dédoublonne déjà un avis reconnu, et le pont ne remet pas deux fois
la même chaîne dans `notices` ni dans `blockers`.

`sessionSwitchScene` retire `SEE_EASY_RUN` quand le moteur n'a pas émis `SWITCH_TO_EASY_RUN` ou
`BUILD_EASY_RUN_BASE`. `OnDemandWords.refusal(RUN_TEST_MISSING)` l'ajoute toujours. Codex pose la scène du
pont, pas la liste brute de `words.actions`. `RunSessionsOnDemand.explain` seul ne propose que le Luc Léger ;
`SessionOnDemand.proposeExplained` ajoute la course facile.

## Confirmations

`SUPERVISED_POOL_RULE` est un rappel du pack. L'absence de `EQUIPMENT_NOT_CONFIRMED` signifie que le
moteur a laissé passer le matériel, pas que l'utilisateur a coché une case. `sessionEquipment` borne
l'accès du jour ; il ne prouve ni la surveillance ni le choix « vélo d'intérieur ».

`from(..., proof)` accepte une `SessionProof` facultative. Sans argument, ou avec une preuve vide, le
comportement des anciens appels est conservé : `report.confirmations` reste vide. Le plan et les raisons
restent ceux du moteur, la même instance de plan.

`OnDemandBridge.confirmation` (`ConfirmationReading`) sépare :

| Fait | Source | Effet |
| --- | --- | --- |
| Accès `GRANTED` / `DENIED` / `NOT_IN_PLAY` | plan du sport, ou refus `POOL_NOT_CONFIRMED` / `EQUIPMENT_NOT_CONFIRMED` | le pont ne réévalue pas l'équipement |
| `packRule` | avis `SUPERVISED_POOL_RULE` | rappel, jamais une confirmation |
| `preselected` | vélo seulement : accès accordé et l'id `bike` n'est pas dans `SESSION_EQUIPMENT_NOT_PERMANENT` | l'interface peut présenter la case cochée ; le rapport ne l'est pas |
| `proven` | `SessionProof` | seule preuve de case cochée |
| `stillRequired` | accès `GRANTED` et case non prouvée | `missingBeforeStart` : Codex bloque le départ |
| `report.confirmations` | `proven` et accès `GRANTED` | les mots « confirmée pour cette séance seulement » |

La natation n'est jamais présélectionnée. Un signal d'alerte laisse la preuve dans `confirmation.proof`
mais n'écrit aucune confirmation effective et retire toutes les actions. Une case cochée alors que le
moteur a refusé l'accès ne crée ni plan ni confirmation.

La requête n'a toujours pas `poolConfirmed` ni `indoorBikeConfirmed`. Proposition pour Claude, sans
modification de son Compose : [relais](relays/CLAUDE-CONFIRMATIONS-SEANCE-20261019.md). Jusqu'à ces
champs, Codex passe `SessionProof` à côté de la requête. Il ne traduit pas la case vers `sessionEquipment`.

## Écarts avec L-CL-26

1. `SessionSwitch` étendu et `SessionSwitch2027` sont au SHA `f11af17c`, pas sur #112. Le pont produit le
   `RefusalScene2027` et l'`OnDemandReport2027` qu'ils consomment. Leur Compose n'est pas recopié.
2. `SESSION_TYPE_NOT_APPLICABLE` se décide avant la durée, mais il n'a pas de `OnDemandRefusal2027`.
   `isPredictable(UNKNOWN)` est faux : la puce anticipée de `SwitchOption` ne s'allume pas. Il faut une cause
   d'écran chez Claude. Le code, lui, est déjà là.
3. Même manque pour piscine non confirmée, vélo non confirmé, douleur de zone, restriction `no_run`,
   sécurité, format HYROX sans station compatible. Le texte historique s'affiche en petit. Aucun effort n'est
   proposé à la place.
4. `OnDemandWords` dit « test Luc Léger de moins de 28 jours » pour toute référence manquante. Le pont distingue
   absente, périmée, inutilisable et Cooper dans `runReference` ; les mots ne distinguent pas encore Cooper
   autrement que par `RefusalContext2027.cooperInHistory`, alimenté par le fait `COOPER_ESTIMATE`.
5. La sortie longue trop courte transmet `longestConfirmedRunMinutes` depuis `facts.referenceSeconds`, pas
   depuis la phrase.
6. `OnDemandReport2027` n'a pas de champ « confirmation encore requise ». Le pont le porte dans
   `ConfirmationReading.missingBeforeStart`, pas dans un type d'écran. `report.confirmations` ne contient
   que les cases prouvées. La présélection du vélo (`preselected`) n'est pas une confirmation.

## Allures affichées

`RunTrainingZones.PaceWindow.labelFr` collait « /km » après `RunningGoals.paceLabel`, qui rend déjà « m:ss/km ».
Le libellé ne porte plus qu'une unité par borne. Les secondes/km, les km/h, les fractions de zone et la politique
Luc Léger / Cooper ne changent pas. Exemple, palier 6 entièrement réussi (11,0 km/h) :

| | Tempo |
| --- | --- |
| Avant | `Tempo / fond actif : 6:39/km à 7:35/km/km · 7.9 à 9.0 km/h` |
| Après | `Tempo / fond actif : 6:39/km à 7:35/km · 7.9 à 9.0 km/h` |

L'instruction de sortie longue (`RunSessionsOnDemand`, allure facile 390 s/km) dit
`6:40/km à 7:20/km`. Avant, le second `paceLabel` était suivi d'un « /km » de trop :
`6:40/km à 7:20/km/km`. Les secondes restent 400 et 440. La base historique
`golden-android-82461af4` n'est pas modifiée : la comparaison retire seulement le suffixe des fenêtres
(correction `i-pace-window-single-unit`).

## Preuve

```text
./gradlew :experience-2027:test --tests com.programmesport.experience.training.OnDemandTypedAdapterTest
./gradlew :engine-core:test --tests com.programmesport.RunTrainingZonesLabelTest --tests com.programmesport.CwEngines002GoldenTest
```

JVM 17 (toolchain du module). Les rapports viennent des moteurs réels. Neuf tests, zéro échec :
les huit preuves du pont, plus `confirmationsComeOnlyFromAHostProof`.
