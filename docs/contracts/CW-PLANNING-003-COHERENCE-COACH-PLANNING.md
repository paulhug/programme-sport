# CW-PLANNING-003 — cohérence Coach et planning de 14 jours

19 octobre 2026. Branche `planning1/coach-planner-coherence-20261019`, issue de `27febf1faba5454888b9d0b338831c7635e6bc4e` (PR #127). Base de la PR : `planning1/goal-attribution-20261019`. Aucun écran, aucune fusion, aucun APK.

Les deux surfaces sont celles de `SportDirector.overview` : `trajectory` est `Coach.build` (horizon glissant, sans date), `planning` est `SportPlanner.plan` seulement si des engagements sont passés (ici 14 jours). L'overview ne les fusionne pas et n'écrit rien.

## 1. Ce qui est confirmé, ce qui est proposé

| Surface | Champ | Statut pour l'utilisateur | Ce qu'il ne faut pas en faire |
| --- | --- | --- | --- |
| Journal | `Activity.state == COMPLETED`, revue `VERIFIED`, sans conflit | Séance réalisée. Seule dose réalisée. `ActivityFacts.isCompleted`. | Une activité `PROPOSED`, `PLANNED`, `STARTED`, `ABANDONED` ou `CANCELLED` n'est pas réalisée. |
| Journal | `PARTIAL`, observée (`ActivityFacts.isObserved` / `isTrainingInput`) | Exposition partielle. Elle déplace la reprise (`CoachRecovery`) et peut borner un volume facile. | Elle ne compte pas comme séance réalisée, ni comme préférence de jour (`countedByCoach` exige `COMPLETED`). |
| Coach | `CoachTrajectory.sessions` | Prévision sans date. Stabilité : créneau 0 « Prête à vérifier », 1–2 « Probable », ensuite « Prévisionnelle ». Jamais « Confirmée ». | Ne pas poser ces séances sur un calendrier, ni additionner `estimatedMinutes` au réalisé ou aux propositions. |
| Coach | `candidates`, `notices`, `recovery`, `qualities` | Explications et état interne. | `qualities` n'est pas une séance. |
| Planning | `proposals` | `SessionProposalState.PROPOSED`. Datée, pour `placedForGoalId`. Au plus une par jour civil, au plus une par objectif. | Pas un rendez-vous tenu. Pas une séance réalisée. |
| Planning | `refusals`, `discarded` | Cause structurée ou phrase historique. | Un refus ne crée ni dette ni séance de rattrapage. |
| Planning | `occurrences` non annulées | Seul horaire tenu. L'heure effective est `movedTo` s'il existe, sinon l'occurrence. L'heure d'origine d'un déplacement n'est pas un second cours. | Une occurrence n'est pas une activité `COMPLETED`. |
| Planning | `occurrences` annulées, `unresolved` | Le créneau est libre ou l'heure n'existe pas. | Ne pas inventer l'autre côté d'une heure ambiguë. |
| Overview | `planning == null` | Pas d'engagement : le planning n'est pas calculé. La note le dit. | Ne pas fabriquer un second calendrier à partir du Coach. |
| Overview | `onDemand` | Hors de ces scénarios (`null`). | Ne pas le présenter comme le planning. |

Réconciliation sans double comptage : la dose réalisée est la somme des durées admissibles des activités `COMPLETED` (déjà le rôle de `ActiveDuration` et du journal). On n'y ajoute pas les minutes du Coach, ni `proposal.plan.estimatedMinutes`, ni la durée d'un cours. Un même jour peut montrer un réalisé le matin, une prévision Coach sans date, et une proposition l'après-midi : trois statuts, une seule dose.

`Settings.weeklyMinutes` borne les propositions (`declaredDayBudgetMinutes`) et, via `StructuredAvailability.filterByToday`, signale les prévisions Coach plus longues que le budget du jour UTC sans les retirer et sans créer de rattrapage. Le Coach ne lit pas les fenêtres horaires : une prévision peut rester alors que le planning n'a aucun créneau. Ce n'est pas une seconde séance confirmée.

## 2. Corrections

Deux écarts ont fait échouer `CoachPlannerCoherenceTest` sur `59bf0dfb` (8 tests, 3 échecs après correction du seul assert DST du test). Le code de production de `27febf1f` était encore celui de cet essai.

### 2.1 Un footing non observé ne taille plus l'endurance facile

`RunningPrograms.easyPlan` filtrait un footing sur la forme (sport, date, RPE, durée) sans `ActivityFacts`. Une course `CANCELLED` de 3 600 s, le 12 novembre 2026 à 18:00, devenait « le dernier footing facile exploitable ». L'endurance facile dépassait le budget Coach de 45 min et sortait de l'horizon.

Entrée commune : maintenant `2026-11-17 08:00` Europe/Paris, fenêtres 15:00–21:00, `coachMaxMinutes` 45, `weeklyMinutes` lundi 45, mardi 20, mercredi 20, jeudi 60, vendredi 45, samedi 30, objectifs aérobie / course / force / souplesse, judo mardi 15:00 (360 min) et jeudi 18:30 (90 min).

| | Sans activité | Avec `seance-annulee` `CANCELLED` 3 600 s |
| --- | --- | --- |
| Avant | H0 `custom-running-easy-course` 37 min Facile | H0 `custom-hyrox-aero` 37 min ; l'endurance facile a disparu |
| Avant, planning | course 19/11 15:00 estimé 44, force 18/11 estimé 20, souplesse 20/11 estimé 19 | identique |
| Après | H0 endurance facile 37 min | mêmes séances, mêmes candidats, même planning. Seule la ligne d'activité diffère. |

Le filtre retenu est `ActivityFacts.isObserved` (`COMPLETED` ou `PARTIAL`). `PARTIAL` continue d'alimenter le volume, comme `SportConsolidationTest.partialOutingFeedsTheNextPrescriptionAndAnAbandonedOneDoesNot`. Un `ABANDONED` passé directement ne donne plus 80 min : la proposition reste 20 min (`anAbandonedContinuousRunPassedDirectlyDoesNotSizeTheEasyPlan`). Les activités `COMPLETED` des empreintes existantes ne changent pas : `SportPlannerGoalAttributionTest.decisionsMatchHeadD22c283a` reste vert.

`SessionOnDemand.runTemplate` et `RunSessionsOnDemand.easyMain` passaient déjà par `ActiveDuration.admissibleSeconds`, qui exige `isTrainingInput`. Ils n'ont pas été modifiés. La sortie longue exigeait déjà `isCompleted`.

### 2.2 La course en pause n'est plus proposée

`RunningPrograms` et `RunSessionsOnDemand` refusent déjà avec la phrase « La course est en pause ou indisponible dans vos préférences. » La course facile de `SessionOnDemand` (`runKind` null ou `EASY`) appelait `runTemplate` sans cette phrase. Le planning posait donc une course pendant que le Coach l'avait retirée.

Même calendrier, `availability["run"] = "paused"`, journal vide.

| | Coach | Planning |
| --- | --- | --- |
| Avant | aucune séance `sport=run` ; la phrase de pause | `PROP` course `RUN` le 2026-11-19 15:00, estimé 44, état `PROPOSED` |
| Après | inchangé, même phrase | aucune proposition `RUN`. Refus `course` / `SESSION_ON_DEMAND_REFUSED` / terminal, bloqueur égal à la phrase. La force du mercredi 20 min reste. |

Le retour est avant le squelette, pour ne pas ajouter « Aucun template de référence… ». Les types de course autres que `EASY` passent toujours par `runOnDemand`. Aucune phrase nouvelle.

Le mercredi à budget 20 min enregistre encore `DECLARED_BUDGET_INSUFFICIENT` (terminal faux) : un plan null sur un jour borné est classé budget, puis un jour suivant porte le refus terminal de pause. Aucune course n'est placée. Ce classement n'a pas été réécrit.

## 3. Scénarios

Tous passent par `SportDirector.overview`, horizon 14 sauf mention, fuseau Europe/Paris, allure facile 390. Les sorties détaillées sont produites par `CoachPlannerCoherenceTest`.

| Scénario | Entrées qui comptent | Sorties observées | Verdict |
| --- | --- | --- | --- |
| 01 Objectifs, club, budgets, journal | Objectifs `aero` p3, `course` p2, `force` p1, `pause-course` en pause p4, `souplesse` entretien p0,5. Club mardi et jeudi. Réalisée `fait-course` le 10/11 18:00, annulée le 12/11, proposée le 16/11. | Examinés `[aero, course, force, souplesse]`. `aero` : `NO_COMPATIBLE_DISCIPLINE` terminal. Aucune proposition le mardi (le club couvre 15:00–21:00). Reprise course : dernière = la réalisée du 10/11, pas l'annulée ni la proposée. Dose réalisée = `[fait-course]`. | Cohérent. L'ordre des examinés est l'identifiant, pas la priorité (voir §4). |
| 02 Proposition et états | Une réalisée le 10/11. Copie le 16/11 dans chaque `ActivityState`. Même jour : réalisée à 07:00 et proposition à 15:00. Quatre mardis mesurés. | Seul `COMPLETED` est réalisé. `PARTIAL` déplace la reprise et n'entre pas dans la préférence de jour ; le planning reste celui de la base. Les autres états ne déplacent pas la reprise et ne changent ni les séances, ni les candidats, ni le planning. La réalisée du matin n'absorbe pas les minutes de la proposition. Quatre mardis `COMPLETED` `MEASURED` donnent la préférence mardi ; la série estimée ou partielle non. | Cohérent pour les deux surfaces. Résidu : un tick sans dose peut décaler d'un ulp `coverage` / `fatigue` / `urgency` dans `Engine.replay`. Le test tolère 1e-9. `last`, `directAt`, `hardAt` et les opportunités restent identiques. Ce n'est pas une séance. Non corrigé : changer le replay changerait des nombres historiques. |
| 03 Annulation, refus, exception | Exception `CANCELLED` sur le judo du 17/11. Activité course annulée seule. `declined`. `live`. Décision « Pas aujourd'hui » sur le premier plan Coach. | L'exception ne change pas la trajectoire et n'augmente pas le nombre de propositions ; l'occurrence du mardi est annulée. L'activité annulée laisse la même trajectoire et le même planning que le journal vide (§2.1). Repos choisi : séances et propositions vides, notice contenant « rattraper », refus terminal. Séance en direct : vide, notice « en cours ». Le report retire le candidat sans ajouter de séance ni changer le planning. | Incohérent avant §2.1 (l'annulation réécrivait l'horizon). Cohérent après. |
| 04 Budgets et indisponibilité | Fenêtres vides. Course `paused`. `filterByToday` sur le budget du jour. | Fenêtres vides : aucune proposition, `NO_USABLE_SLOT`, le Coach garde des prévisions qui ne sont pas « Confirmée ». Pause : §2.2. `filterByToday` ne modifie pas les séances ; s'il en signale, le texte contient « rattrap ». | Incohérent avant §2.2 (une course était proposée). Cohérent après. |
| 05 Maladie et reprise | Alerte rouge active. Dernière course le 15/11 (continuité) ou le 01/11 (reprise), alerte résolue. | Alerte : les deux surfaces vides, notice médicale, refus terminal. Reprise : écart 16, volume 70, « sans rattrapage », `blocksHardWork`, aucune étape difficile servie, pas plus de propositions ni de séances que la continuité. | Cohérent. |
| 06 Heure d'Europe/Paris | Maintenant 24/10/2026 et 27/03/2027 09:00. Natation dimanche 18:00. Cours dimanche 02:30. Écarts du 19/10 au 26/10/2026 et du 22/03 au 29/03/2027, 7 jours civils. | 18:00 reste 18:00. Le 25/10/2026 02:30 est `AMBIGUOUS`, le 28/03/2027 02:30 est `NONEXISTENT` : pas d'occurrence ce dimanche-là, constat `CIVIL_TIME_UNRESOLVED`. Le dimanche suivant, 02:30 existe et reste une occurrence. Automne : écart d'époque 7, reprise prudente, travail difficile bloqué des deux côtés. Printemps : écart d'époque 6, continuité, `blocksHardWork` faux. | Cohérent. L'écart suit `86_400_000` ms, partagé par `CoachRecovery`. Le passer en jours civils changerait les textes de reprise. Non fait. |
| 07 Priorité et identifiant | `zzz` course priorité 9, `aaa` force priorité 0,1. Fenêtre 15:00–15:30. Club lundi 08:00, hors créneau. Horizon 1 puis 14. | Examinés `[aaa, zzz]`. Horizon 1 : proposition force `aaa` 17/11 15:00 estimé 23 ; `zzz` refusé `NO_USABLE_SLOT`, `holdingGoalIds=[aaa]`. Horizon 14 : propositions `aaa` puis `zzz`. Première séance Coach : `custom-running-easy-zzz`, objectif `zzz` seul. | Les deux lectures sont stables et différentes. Arbitrage métier séparé, non corrigé (§4). |
| 08 Cours qui se chevauchent | Mercredi judo 18:00/90 et yoga 19:00/60. | Les deux occurrences restent. Phrase « Conflit de créneaux ». Constat global `ENGAGEMENT_CONFLICT`. Les propositions restent `PROPOSED`. | Cohérent. Aucun des deux cours n'est retiré. |
| 09 Sans engagement | Liste d'engagements vide. | `planning` null. Note « n'est pas calculé ». Le Coach a des séances. | Cohérent. |

## 4. Ordre par identifiant — non corrigé

`docs/contracts/CW-PLANNING-002-PROPOSITION-ORDRE-PRIORITE.md` reste l'arbitrage. `SportPlanner` examine `Coach.focusedGoals` (tri par identifiant). Le cas du 17/11/2026 15:00, fenêtre 30 min, est rejoué ici : `aaa` (0,1) est placé, `zzz` (9,0) est refusé ce jour-là ; le Coach, lui, sert `zzz` en premier. Aucun tri n'a été changé. L'empreinte `sportplanner-decisions-d22c283a.txt` reste égale.

## 5. Passation Codex (raccord Android)

`app-ui` n'est pas modifié. `SportPlanningBinding.input` appelle déjà `SportDirector.overview` et ne garde que `planning`. Après ce moteur :

- une course en pause ne produit plus de `SessionKind.RUN` dans `proposals`. Afficher le refus terminal et `sessionOnDemandBlockers`, la phrase existante, pas une carte de course ;
- `DECLARED_BUDGET_INSUFFICIENT` terminal faux peut coexister : c'est le jour borné, pas une séance placée ;
- ne pas additionner `DoneActivity2027` (déjà filtré `isCompleted`) avec `estimatedMinutes` des propositions ni avec les minutes du Coach ;
- le Coach et le planning restent deux lectures. `CoachScreen` / `Training2027Host` lisent la trajectoire ; le binding lit le planning. Ne pas les fusionner par un identifiant commun ;
- `placedForGoalId` et `refusals` se copient comme dans CW-PLANNING-002. Ce binding, sur cette branche, ne copie pas encore `placedForGoalId` : ce raccord reste celui de #127, il n'est pas refait ici ;
- le journal Android passe par `SportJournalSnapshot` (`isTrainingInput`). Le filtre d'`easyPlan` couvre en plus un appel direct qui passerait une activité non observée ;
- pas de nouvel écran, pas de second planificateur.

## 6. Passation Claude (présentation)

- Prévision Coach : sans date, libellés de stabilité actuels, jamais « Confirmée », jamais sur le même pied qu'un cours.
- Proposition : datée, état proposé, « pour `placedForGoalId` ».
- Tenu : occurrence d'engagement non annulée, heure `movedTo` si elle existe.
- Réalisé : uniquement `COMPLETED`. Une annulation n'ajoute ni compteur de dette ni séance de rattrapage.
- Le même jour peut montrer les trois. On n'additionne pas les minutes.
- Pause course : la même phrase des deux côtés, pas de carte course.
- Cas `aaa` / `zzz` : l'ordre du planning est `examinedGoalIds`. On ne réécrit pas la première séance du Coach pour qu'elle suive cet ordre, ni l'inverse.
- Heure ambiguë ou sautée : le texte de `unresolved`, pas un horaire choisi.
- `planning == null` : le montrer comme non calculé, pas comme un calendrier vide confirmé.

## 7. Décisions laissées ouvertes

- Ordre identifiant contre `Goal.priority` (§4).
- Écart de reprise en millisecondes d'époque, pas en jours civils (§3, scénario 06).
- `PARTIAL` reste un volume facile observé. Seul `COMPLETED` est une séance réalisée.
- Ulp de décroissance dans `Engine.replay` quand une activité sans dose est un tick (§3, scénario 02).
- Pause force : aucun scénario n'a montré une proposition de force alors que la force est en pause. Aucune phrase nouvelle.
- Arrêt historique de `SportPlanner` (refus hors budget, créneau trop court) : inchangé.
- `#112` (`3ce4791d`) publie `CoachRecovery.relevance` et `occurrences`. Cette branche ne les ajoute pas. Les deux lisent `isTrainingInput`.

## 8. Tests

`./gradlew :engine-core:test --dependency-verification=strict` sur ce HEAD : 168 classes, 1500 tests, 0 échec, 0 ignoré. Base annoncée de `27febf1f` : 1492 tests, 0 échec. L'écart est les 8 tests de `CoachPlannerCoherenceTest`. `SportConsolidationTest` reste à 7 tests ; l'un d'eux verrouille maintenant les 20 min au lieu des 80 min d'un footing abandonné. `decisionsMatchHeadD22c283a` est vert. `app-ui` n'a pas été exécuté : aucun fichier d'écran ni de binding n'a changé. Les échecs préexistants de `app-ui` ne sont donc ni reproduits ni attribués.

## 9. Compatibilité de lecture avec #112

Aucune fusion n'a été faite. `git merge-tree --write-tree 27febf1faba5454888b9d0b338831c7635e6bc4e 3ce4791d5bb8a999155673e69408ddf7717029eb` échoue déjà sur cinq fichiers : `SportPlanningBinding.kt`, `LocalStore.kt`, `SPORTPLANNER-BUDGETS-HEBDO-HOTE-RECEPTION.md`, `SportPlanner.kt`, `WeeklyBudgets.kt`. Depuis le HEAD de cette branche, les cinq restent, et `SessionOnDemand.kt` s'y ajoute : les deux branches ont inséré quelques lignes entre `val focused` et `val skeleton`. Un seul marqueur. Résolution : garder les deux. Le retour de pause (phrase existante, `runKind` null ou `EASY`) reste devant `runTemplate`. La ligne `var delegated` de `#112` reste. `RunningPrograms.kt` n'est pas touché par `#112` ; le filtre `isObserved` s'y applique sans conflit.
