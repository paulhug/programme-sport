# CW-PLANNING-002 — attribution des objectifs : passation Codex et Claude

19 octobre 2026. Moteur : `SportPlanner.plan` sur `planning1/goal-attribution-20261019`, issu de `d22c283a` (PR #120). Aucun écran. Le placement, la dose, les allures, les charges et les phrases de `Plan.discarded` sont ceux de `d22c283a`.

Claude a déjà le champ d'écran `ProposedSession2027.placedForGoalId` (branche `claude/youthful-faraday-jfif52`, `PlanningInput.kt`). Le KDoc y anticipait un `it.goalId`. Le champ moteur s'appelle **`placedForGoalId`**, du même nom que l'écran, pour une copie directe. `#112` (`086d0ff3`) n'a pas encore ce champ d'écran : il le recevra avec les écrans L-CL-27.

## 1. Séance placée : pour quel objectif

`SportPlanner.ProposedSession.placedForGoalId: String?` est l'identifiant de l'objectif que `SportPlanner.plan` parcourait au moment de la proposition. Il est toujours renseigné par le moteur. Il ne se déduit ni du titre, ni de `reason`, ni de `proposal.plan.goalsServed`.

`goalsServed` reste la liste des objectifs suivis que la séance sert selon `Coach.serves`. Une séance cherchée pour un objectif peut en servir un autre. Une séance cherchée pour un objectif peut n'en servir aucun : `placedForGoalId` est quand même cet objectif.

Adaptateur, dans le KDoc de `PlanningInput.kt` :

```kotlin
proposals = plan.proposals.map { s ->
    ProposedSession2027(
        FreeSlot2027(s.slot.dayAt, s.slot.startMinute, s.slot.minutes, s.slot.startAt),
        SessionProposal2027(
            titleFr = s.proposal.plan!!.plan.name,
            minutes = s.proposal.plan!!.estimatedMinutes,
            disciplineFr = s.proposal.request.kind.label,
            sport = s.proposal.request.kind.sport,
            planId = s.proposal.plan!!.plan.id,
            goalsServed = s.proposal.plan!!.goalsServed.map { it.id },
        ),
        reason = s.reason,
        placedForGoalId = s.placedForGoalId,
    )
}
```

`PlanningGoals.servesFr` peut alors dire « Pour : … · utile aussi à : … ». Tant que `placedForGoalId` est null, l'écran reste sur « Utile à : … » et ne lit pas `reason`.

L'ordre des objectifs transmis à l'écran est `plan.examinedGoalIds`, pas un tri sur `Goal.priority` ni sur `GoalProgram.goalOrder` :

```kotlin
goals = plan.examinedGoalIds.map { id ->
    val g = input.goals.first { it.id == id }
    PlanningGoal2027(g.id, g.name, g.programId)
}
```

`goalOrder` ne sert qu'à ranger l'affichage à l'intérieur d'un programme, comme aujourd'hui. `examinedGoalIds` est exactement `Coach.focusedGoals(input).map { it.id }` : actifs ou maintenus, filtrés par `Settings.coachGoalIds` (`null` = tous), triés par identifiant.

## 2. Séance non placée : refus typés

`Plan.discarded` est inchangé et reste la liste verbatim du repli « Pourquoi ? » (§A.3). On ne classe plus une séance en lisant ces phrases, ni `reason`.

`Plan.refusals: List<SportPlanner.PlanningRefusal>` est le complément structuré.

```kotlin
data class PlanningRefusal(
    val goalId: String?,
    val code: Code,
    val terminal: Boolean?,
    val facts: Facts,
)
```

`goalId` null : constat global. Il n'est pas la cause d'un objectif.

| `code` | Ce que le moteur a observé | Faits à lire |
| --- | --- | --- |
| `NO_COMPATIBLE_DISCIPLINE` | Aucune discipline de séance à la demande. Terminal. | `quality` |
| `NO_USABLE_SLOT` | Plus aucun créneau utilisable. Terminal. | Soit `occupiedSlotStarts` (départs couverts), soit `holdingDays` + `holdingGoalIds` (ces jours ont déjà une séance complémentaire : une par jour), soit `daysWithoutUsableWindow`, soit `freeSlots = 0` sans autre décompte. |
| `SLOTS_ALREADY_PAST` | Tous les départs observés sont déjà passés, et rien d'autre. Terminal. | `pastSlotStarts` |
| `SLOT_TOO_SHORT` | Créneau trop court pour la règle qui l'a écarté. | `minimumMinutes` = 20 (arrêt dans la boucle objectif) ou 30 (le créneau libre n'est pas créé). `slotMinutes` ou `observedGapMinutes`. `laterCandidatesNotExamined` si le moteur s'est arrêté avant la fin. |
| `DECLARED_BUDGET_INSUFFICIENT` | Le budget déclaré du jour ne contient pas une séance complète. | `slotDay`, `weekdayIso`, `declaredBudgetMinutes`, et soit `sessionOnDemandBlockers` (texte de `SessionOnDemand`, sans le préfixe « Objectif … »), soit `composedMinutes` si la séance composée dépassait le budget. |
| `SESSION_ON_DEMAND_REFUSED` | `SessionOnDemand` a refusé hors budget déclaré. Terminal. | `sessionOnDemandBlockers`, `sessionKind`, `requestedMinutes`, `slotDay` |
| `OTHER` | Plusieurs observations de créneau, sans cause unique ; ou un constat global. | Les compteurs non nuls. Si `provenSubject` est renseigné, c'est un constat global (ci-dessous). |

`terminal == false` : le jour a été écarté et le moteur a continué. L'objectif peut avoir une séance plus tard (`placedForGoalId`). On dit le jour écarté, pas « aucune séance ».

`terminal == true` : aucune séance n'a été proposée pour cet objectif à cause de ce refus.

`terminal == null` : constat global.

Un champ null de `Facts` n'est pas établi. On ne le présente pas comme zéro.

### Constats globaux (`goalId == null`, `code == OTHER`)

| `facts.provenSubject` | Fait |
| --- | --- |
| `CIVIL_TIME_UNRESOLVED` | Heure civile d'un cours inexistante ou ambiguë. `engagementIds`, `localDate`, `localStartMinute`, `civilIssue` (`AMBIGUOUS` ou `NONEXISTENT`), `civilSubject` (`ORIGIN` ou `MOVE_TARGET`), `zoneId`. |
| `CIVIL_WINDOW_HOUR_SKIPPED` | Heures de la fenêtre de disponibilité sautées ou ambiguës. `skippedCivilHours`, `localDate`, `zoneId`. |
| `CONTRADICTORY_EXCEPTIONS` | Annulation et déplacement, ou plusieurs déplacements, sur la même occurrence. `exceptionIds`, `engagementIds`, `localDate`, `localStartMinute`. |
| `ENGAGEMENT_CONFLICT` | Deux engagements distincts se chevauchent. `engagementIds`, `engagementLabels`, `localDate`. |

Ces quatre sujets ne sont jamais recopiés sur un `goalId`. Un objectif sans séance, sans refus à son identifiant, et avec un constat global, s'explique par ce constat — pas par une discipline ou un budget inventés.

`Plan.unresolved` et `Plan.contradictions` restent les structures détaillées. Le refus global en est l'index stable pour l'écran, sans relire la phrase.

### Comment expliquer un planning à plusieurs objectifs

Pour chaque identifiant de `plan.examinedGoalIds`, dans cet ordre :

1. Séances dont `placedForGoalId` est cet identifiant : « pour cet objectif ». Les autres identifiants de `goalsServed` : « utile aussi à ».
2. Refus dont `goalId` est cet identifiant.
   - `DECLARED_BUDGET_INSUFFICIENT` et `terminal == false` : ce jour-là, le budget déclaré ne suffisait pas ; la séance retenue est celle du point 1, s'il y en a une.
   - `terminal == true` : aucune séance pour cet objectif. Le code et les faits donnent la cause. On ne reformule pas la phrase de `discarded`.
   - `NO_USABLE_SLOT` avec `holdingGoalIds` : le jour est déjà pris par la séance de cet autre objectif (une par jour). On nomme l'objectif par son id dans `examinedGoalIds`, pas par une phrase.
3. S'il n'y a ni séance ni refus pour cet identifiant : regarder les refus `goalId == null`. S'il n'y en a pas non plus, le moteur n'a pas établi de cause : on ne l'invente pas. Les phrases de `discarded` restent affichables telles quelles (§A.3), sans servir à choisir un code.

Aucun objectif suivi (`examinedGoalIds` vide) : pas de séance complémentaire, pas de refus d'objectif. Les cours et les constats globaux restent.

`SessionOnDemand` a ses propres phrases dans `sessionOnDemandBlockers`. On les montre comme le refus du moteur de séance. On ne les reparcourt pas pour deviner un autre code : le code est déjà `SESSION_ON_DEMAND_REFUSED` ou `DECLARED_BUDGET_INSUFFICIENT`.
