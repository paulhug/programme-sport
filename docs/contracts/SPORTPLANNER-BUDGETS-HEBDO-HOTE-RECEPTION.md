# Budgets hebdomadaires — hôte Android (réception Codex / Claude) — **P2**

> Branche `planning1/weekly-budgets-host-20261019`, issue de `0e74edc70e6fc5215122efa921f520ec0e3ae97c` (PR #116).
> Le moteur #29 / #31 / #33 n'est pas réécrit. Aucun deuxième écran. Claude prépare la section des sept jours dans le planning existant. Codex raccorde l'intention graphique à l'écriture durable ci-dessous.

## Persistance

Champ ajouté à `Settings` :

```kotlin
val weeklyMinutes: Map<Int, Int>? = null
```

- Clé : jour ISO **1 (lundi) … 7 (dimanche)**. Valeur : minutes **10 … 180**.
- `null` ou carte vide = aucun budget. Le moteur reçoit alors `weeklyAvailability = null` (comportement d'avant).
- Un jour absent de la carte est **inconnu**. Il n'est jamais stocké à 0 et ne signifie jamais « indisponible ».
- Seuls les jours déclarés sont stockés. L'ordre canonique est le jour croissant.
- Journal existant : kind `settings`, entité `preferences`. Aucune nouvelle table, aucun changement de `Versions.DB`, aucune migration destructive.
- Une sauvegarde ancienne sans le champ se décode avec `weeklyMinutes = null`. La réécriture (`encode` puis `decode`) redonne un `Settings` **strictement égal**, y compris ce null.
- `Journal.validate` refuse une carte invalide. La restauration d'une telle sauvegarde est refusée entièrement. L'état durable précédent reste en place.

## Reçus

```kotlin
data class Receipt(
    val before: Map<Int, Int>?,
    val after: Map<Int, Int>?,
    val accepted: Boolean,
    val reason: String?,
)
```

- `before` / `after` : uniquement les jours déclarés. `null` = aucun budget. Jamais une semaine remplie de zéros.
- Accepté : `reason == null`. Si `before == after`, aucune révision de journal n'est ajoutée.
- Refusé : `accepted == false`, `after == before`, `reason` est une phrase française, **rien n'est écrit**.

Phrases stables :

| Situation | `reason` |
|---|---|
| Jour hors 1..7 | `Jour invalide : <n>. Les jours sont 1 (lundi) à 7 (dimanche).` |
| Minutes hors 10..180 | `Budget invalide : <m> min pour le jour <n>. Une déclaration va de 10 à 180 minutes.` |
| Les deux | les deux phrases, séparées par un espace |
| Carte déjà invalide, hors effacement total | `Les budgets enregistrés ne sont pas valides : aucune modification.` |

## Callbacks purs (`engine-core`, `WeeklyBudgets`)

Ils ne touchent pas au journal. `Change.settings` est l'instance d'entrée si le reçu est refusé.

```kotlin
fun consult(settings: Settings): Receipt
fun record(settings: Settings, day: Int, minutes: Int): Change
fun clearDay(settings: Settings, day: Int): Change
fun clearAll(settings: Settings): Change
fun availability(settings: Settings): StructuredAvailability.WeeklyAvailability?
fun declared(minutes: Map<Int, Int>?): Map<Int, Int>?
fun facts(plan: SportPlanner.Plan): PlanningFacts
```

- `consult` : accepté, `before == after`, aucune idée de « libre » ou « indisponible ».
- `record` : remplace la minute de ce jour, conserve les autres jours déclarés.
- `clearDay` : retire ce jour. Jour déjà absent : accepté, état inchangé. Jour hors 1..7 : refusé.
- `clearAll` : `weeklyMinutes = null`, accepté. Le planning redevient celui de `weeklyAvailability = null`.
- `availability` : `WeeklyAvailability(carte)` si la carte est non vide **et** valide, sinon `null`. Une carte invalide n'est pas transmise (elle n'est pas non plus réécrite en zéros).

## Écriture durable (`Repository`, module `data-local`)

Même sémantique de reçu. Seule une acceptation qui change réellement `Settings` ajoute une révision `settings` / `preferences`, dans la transaction existante. Engagements, exceptions et activités ne sont pas modifiés.

```kotlin
suspend fun consultWeeklyBudgets(): WeeklyBudgets.Receipt
suspend fun recordWeeklyBudget(day: Int, minutes: Int): WeeklyBudgets.Receipt
suspend fun clearWeeklyBudgetDay(day: Int): WeeklyBudgets.Receipt
suspend fun clearWeeklyBudgets(): WeeklyBudgets.Receipt
```

Codex appelle ces quatre fonctions depuis le planning déjà à l'écran. Il n'écrit pas le JSON lui-même.

## Raccord moteur

- `SportDirector.overview` : si `weeklyAvailability` est **non null**, ce paramètre explicite gagne (laboratoire et contre-épreuves). S'il est **null**, la méthode transmet `WeeklyBudgets.availability(input.settings)`.
- `SportPlanningBinding.input` transmet la même valeur, y compris au repli `SportPlanner.plan` quand il n'y a pas d'engagement. Le fuseau du calcul est l'argument `zoneId`, que l'écran remplit avec `Settings.timeZoneId` (pas l'UTC).
- Une proposition ne dépasse jamais le budget du jour déclaré. Un jour absent reste à `declaredDayBudgetMinutes = null`.
- Modifier ou effacer un budget ne fait que relire le journal : le planning se recalcule. Aucune activité n'est créée, aucun cours n'est déplacé, aucune exception n'est ajoutée.
- `SportJournalValidation` des contradictions et `CoachRecovery` Android ne sont pas modifiés.

## Faits lisibles, sans inventer de disponibilité

`ProposedSession2027` ne porte toujours pas ces champs (formulation : Claude). Ils restent sur le `SportPlanner.Plan` renvoyé par le binding, et sur :

```kotlin
data class PlanningFacts(
    val proposals: List<ProposalFacts>,
    val contradictions: List<SportPlanner.ContradictoryOccurrence>,
)
data class ProposalFacts(
    val startAt: Long,
    val dayPreference: SportPlanner.DayPreference?,
    val declaredDayBudgetMinutes: Int?,
)
```

`SportPlanningBinding.facts(plan)` recopie ces valeurs. `null` reste `null`. Un jour sans budget déclaré n'apparaît pas dans `weeklyMinutes` et n'a pas de `declaredDayBudgetMinutes`.

## Ce que Claude et Codex ne font pas ici

- Pas de second écran, pas de libellé imposé. Les raisons du moteur (`ProposedSession.reason`, `Plan.discarded`) s'affichent telles quelles, comme le contrat de câblage P2 le demande.
- Pas de 0 écrit pour « fermer » un jour. Dire « pas de séance ce jour-là » est un autre concept, hors de ce lot.

## Réception Codex sur #112 — carte entière et reçu durable

`WeeklyBudgetIntent.Save` confirme **toute la carte**. L'hôte utilise `Repository.weeklyBudgetState()` puis `Repository.replaceWeeklyBudgets(expected, minutes)`, et non une boucle de `recordWeeklyBudget`.

`WeeklyBudgets.State(revision, minutes)` porte l'identifiant de la tête Settings du journal ; `Write(before, after, accepted, reason)` est un reçu non persisté. Dans la même transaction : comparaison de la révision/carte attendue, validation de toutes les entrées, copie des autres Settings courants, au plus un append, relecture de la nouvelle tête. Identique : zéro append. Refus : aucune écriture. Une exception de stockage remonte ; aucune réussite n'est construite à sa place.

L'écran relit encore l'état durable après le retour du Repository avant d'afficher le succès. Un échec de cette lecture signifie « non confirmé » ; il ne promet pas que le commit précédent a été annulé. Le bouton d'annulation ne restaure les anciens budgets que si la révision issue du reçu est encore courante ; le CAS protège également un retour A→B→A et une modification concurrente d'un autre réglage. Aucun cours, exception ou résultat d'activité n'est modifié.

Preuve et qualification ouverte : `docs/evidence/codex/beta-convergence-20261019/17-BUDGETS-HEBDOMADAIRES.md`.
