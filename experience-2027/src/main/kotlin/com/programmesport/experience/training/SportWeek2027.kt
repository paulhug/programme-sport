package com.programmesport.experience.training

import com.programmesport.Session
import com.programmesport.SportPlanner
import com.programmesport.experience.journal.ActivityOutcome
import com.programmesport.experience.today.Trajectory
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * La semaine sportive vivante (Chantier F).
 *
 * La semaine n'est pas un calendrier statique : c'est une trajectoire qui reste exploitable quand la
 * vie réelle ne suit pas exactement le plan. Cette scène ne calcule AUCUNE prescription : elle
 * assemble ce que les moteurs existants ont déjà décidé (la trajectoire du Coach, le planning
 * adaptatif, le journal) et rend lisible ce que les surfaces existantes ne montraient pas :
 *
 *  1. l'identité et la justification de chaque proposition ([WeekProposal.whyFr]) ;
 *  2. ce qui n'est PAS placé, et pourquoi ([SportWeekScene.notPlacedFr]) — jamais silencieusement ;
 *  3. le fait qu'une séance manquée, écourtée ou interrompue ne crée aucune dette
 *     ([SportWeekScene.noDebtFr]).
 *
 * Aucun texte n'est inventé : les justifications et les refus viennent mot pour mot des moteurs.
 */
data class SportWeekInputs(
    /** La trajectoire du Coach. */
    val trajectory: Trajectory,
    /** Le planning adaptatif (engagements, créneaux libres, budgets déclarés) ; null s'il n'y en a pas. */
    val planning: SportPlanner.Plan? = null,
    /** Les séances guidées du journal : ce qui a réellement été fait, et comment. */
    val sessions: List<Session> = emptyList(),
    val now: Instant,
    val zone: ZoneId,
)

/** Une proposition de la semaine : elle garde son identité, sa place et sa raison. */
data class WeekProposal(
    /** L'identifiant du plan : la proposition reste la même séance d'un écran à l'autre. */
    val planId: String,
    val titleFr: String,
    /** Son moment dans la semaine quand le planning l'a placé ; null = la proposition n'a pas de créneau. */
    val whenFr: String?,
    /** La justification, mot pour mot, telle que le moteur l'a écrite. */
    val whyFr: List<String>,
    /** D'où vient la proposition : la trajectoire du Coach, ou le planning adaptatif. */
    val sourceFr: String,
)

data class SportWeekScene(
    /** Les prochaines propositions pertinentes : quatre ou cinq, pas plus. */
    val proposals: List<WeekProposal>,
    /** Ce qui n'est pas placé, et pourquoi : dit, jamais effacé. */
    val notPlacedFr: List<String>,
    /** La semaine ne crée pas de dette : une séance manquée n'oblige à rien. Null s'il n'y a rien à dire. */
    val noDebtFr: String?,
)

object SportWeek2027 {
    /** Quatre ou cinq prochaines séances pertinentes : au-delà, la liste n'est plus une semaine. */
    const val MAX_PROPOSALS = 5

    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH)
    private val HOUR = DateTimeFormatter.ofPattern("H'h'mm", Locale.FRENCH)
    const val SOURCE_COACH = "Trajectoire du Coach"
    const val SOURCE_PLANNING = "Planning adaptatif"

    fun scene(input: SportWeekInputs): SportWeekScene {
        val coach = (input.trajectory as? Trajectory.Ready)?.sessions.orEmpty()
        val planning = input.planning

        // 1. Les propositions placées par le planning : elles ont un créneau et une raison.
        val placed = planning?.proposals.orEmpty().mapNotNull { p ->
            val planned = p.proposal.plan?.plan ?: return@mapNotNull null
            WeekProposal(
                planId = planned.id,
                titleFr = planned.name,
                whenFr = whenFr(p.slot.startAt, input.now, input.zone),
                whyFr = (listOf(p.reason) + planned.reasons).distinct(),
                sourceFr = SOURCE_PLANNING,
            )
        }
        // 2. Les séances de la trajectoire du Coach : identité et justification du moteur.
        val fromCoach = coach.map { s ->
            WeekProposal(s.plan.id, s.plan.name, null, s.plan.reasons, SOURCE_COACH)
        }
        // Une proposition n'est comptée qu'une fois : le planning d'abord, le Coach ensuite.
        val seen = mutableSetOf<String>()
        val proposals = (placed + fromCoach).filter { seen.add(it.planId) }.take(MAX_PROPOSALS)

        // 3. Ce qui n'est pas placé : les écartements et les refus terminaux, dits tels quels.
        val notPlaced = buildList {
            addAll(planning?.discarded.orEmpty())
            addAll(planning?.refusals.orEmpty().filter { it.terminal == true }.map { refusalFr(it) })
        }.distinct()

        // 4. La dette : ce qui a été interrompu ou écourté n'est jamais à rattraper.
        //    Le périmètre est la semaine (lundi → aujourd'hui), comme le compte des séances
        //    réalisées juste au-dessus : dire « cette semaine » et ne regarder que la journée
        //    du jour, c'est dire deux choses différentes à la même personne.
        val today = input.now.atZone(input.zone).toLocalDate()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val unfinished = input.sessions
            .filter { it.finished != null }
            .filter { val day = Instant.ofEpochMilli(it.started).atZone(input.zone).toLocalDate()
                !day.isBefore(monday) && !day.isAfter(today) }
            .map { ActivityOutcome.ofGuidedSession(it.stage == com.programmesport.Stage.COMPLETE, it.actual.size) }
            .filter { it != ActivityOutcome.COMPLETED }
        val noDebt = when {
            unfinished.isEmpty() -> null
            unfinished.size == 1 -> "Une séance de cette semaine n'a pas été menée jusqu'au bout : elle n'est pas à rattraper."
            else -> "${unfinished.size} séances de cette semaine n'ont pas été menées jusqu'au bout : elles ne sont pas à rattraper."
        }
        return SportWeekScene(proposals, notPlaced, noDebt)
    }

    /** Un refus terminal, dit tel quel : ce qui a été écarté reste visible. */
    private fun refusalFr(r: SportPlanner.PlanningRefusal): String = when (r.code) {
        SportPlanner.PlanningRefusal.Code.NO_COMPATIBLE_DISCIPLINE ->
            "Aucun exercice du catalogue ne couvre l'objectif : aucune séance n'est proposée."
        SportPlanner.PlanningRefusal.Code.NO_USABLE_SLOT ->
            "Aucun créneau libre sur l'horizon : aucune séance n'est placée."
        SportPlanner.PlanningRefusal.Code.SLOTS_ALREADY_PAST ->
            "Les créneaux disponibles sont déjà passés : aucune séance n'est placée."
        SportPlanner.PlanningRefusal.Code.SLOT_TOO_SHORT ->
            "Le seul créneau libre est trop court pour une séance utile : aucune séance n'est placée."
        SportPlanner.PlanningRefusal.Code.DECLARED_BUDGET_INSUFFICIENT ->
            "Aucune séance complète ne tient dans le budget déclaré du jour : aucune séance n'est placée."
        SportPlanner.PlanningRefusal.Code.SESSION_ON_DEMAND_REFUSED ->
            "La séance à la demande a été refusée par le moteur : elle n'est pas placée."
        SportPlanner.PlanningRefusal.Code.OTHER ->
            "Ce créneau n'a pas pu être retenu : aucune séance n'est placée."
    }

    /** Le moment d'un créneau, dans la langue de la personne : jamais de date inventée. */
    private fun whenFr(at: Long, now: Instant, zone: ZoneId): String {
        val day = Instant.ofEpochMilli(at).atZone(zone)
        val today = now.atZone(zone).toLocalDate()
        val dayFr = when (day.toLocalDate()) {
            today -> "aujourd'hui"
            today.plusDays(1) -> "demain"
            else -> DAY.format(day)
        }
        return "$dayFr à ${HOUR.format(day)}"
    }
}
