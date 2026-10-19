package com.programmesport.experience.planning

import java.time.LocalDate

/*
 * L-CL-29 — séances non placées, expliquées par les refus typés du moteur (PR #127, CW-PLANNING-002) : `Plan.refusals`
 * complète `Plan.discarded` sans le remplacer. Les mots viennent du code et des faits, jamais des phrases ; un fait nul
 * n'est pas établi et n'est pas dit (ni zéro, ni « aucun »). Les phrases de `discarded` restent le détail du moteur,
 * affichées telles quelles sous « Détail », sans servir à choisir une cause.
 *
 * Algorithme du contrat CW-PLANNING-002 §2, pour chaque objectif de `examinedGoalIds` (l'ordre de [PlanningInput2027.goals]) :
 * séances `placedForGoalId` = « pour cet objectif », autres `goalsServed` = « utile aussi à » ; puis ses refus ; à défaut,
 * les constats globaux (`goalId == null`) ; à défaut, aucune cause n'est inventée.
 *
 * ## Adaptateur Codex, champ à champ
 *
 * `refusals = plan.refusals.map { r -> PlanningRefusal2027(r.goalId, PlanningRefusal2027.Code.valueOf(r.code.name),
 * r.terminal, PlanningRefusal2027.Facts(…chaque champ de r.facts du même nom…, provenSubject = r.facts.provenSubject
 * ?.let { PlanningRefusal2027.Subject.valueOf(it.name) })) }`.
 */

/** Miroir de `SportPlanner.PlanningRefusal` (PR #127). */
data class PlanningRefusal2027(
    val goalId: String?,
    val code: Code,
    /** true : aucune séance pour cet objectif à cause de ce refus ; false : jour écarté, le moteur a continué ; null : constat global. */
    val terminal: Boolean?,
    val facts: Facts = Facts(),
) {
    enum class Code { NO_COMPATIBLE_DISCIPLINE, NO_USABLE_SLOT, SLOTS_ALREADY_PAST, SLOT_TOO_SHORT, DECLARED_BUDGET_INSUFFICIENT, SESSION_ON_DEMAND_REFUSED, OTHER }
    enum class Subject { CIVIL_TIME_UNRESOLVED, CIVIL_WINDOW_HOUR_SKIPPED, CONTRADICTORY_EXCEPTIONS, ENGAGEMENT_CONFLICT }

    /** Les faits que l'écran dit ; null = non établi. */
    data class Facts(
        val slotDay: LocalDate? = null,
        val slotMinutes: Int? = null,
        val minimumMinutes: Int? = null,
        val observedGapMinutes: List<Int>? = null,
        val pastSlotStarts: Int? = null,
        val occupiedSlotStarts: Int? = null,
        val freeSlots: Int? = null,
        val holdingDays: List<LocalDate>? = null,
        val holdingGoalIds: List<String>? = null,
        val declaredBudgetMinutes: Int? = null,
        val sessionOnDemandBlockers: List<String>? = null,
        val composedMinutes: Int? = null,
        val laterCandidatesNotExamined: Int? = null,
        val daysWithoutUsableWindow: Int? = null,
        val provenSubject: Subject? = null,
        val engagementLabels: List<String>? = null,
        val localDate: LocalDate? = null,
        val skippedCivilHours: List<String>? = null,
    )
}

/** Ce qu'un objectif devient dans l'agenda : ses séances, et pourquoi il n'en a pas (ou pas ce jour-là). */
data class GoalExplanation(
    val goalId: String,
    /** Séances cherchées pour cet objectif (`placedForGoalId`). */
    val placedFor: Int,
    /** Séances cherchées pour un autre objectif, qui servent aussi celui-ci (`goalsServed`). */
    val alsoServedBy: Int,
    /** Pourquoi aucune séance n'est proposée pour lui ; null : il en a une, ou le moteur n'a pas établi de cause. */
    val whyNoneFr: String?,
    /** Les jours écartés en chemin (`terminal == false`), dits même quand une séance a été placée ensuite. */
    val skippedFr: List<String>,
    /** La cause n'est pas propre à l'objectif : un constat global (changement d'heure, cours qui se chevauchent). */
    val fromGlobal: Boolean = false,
)

object PlanningRefusals {
    const val NO_CAUSE_FR = "Le Coach n'a pas établi de cause pour cet objectif."
    const val DETAIL_FR = "Détail du Coach"

    private fun day(d: LocalDate) = PlanningWords.shortDate(d)
    private fun n(v: Int, one: String, many: String) = "$v ${if (v > 1) many else one}"

    /** Les phrases de `SessionOnDemand`, citées comme le refus du moteur de séance (ENGINES §2.5 : la seule citation). */
    private fun quoted(blockers: List<String>?) = blockers.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        .map { "Le moteur indique : « $it »" }

    /** La phrase d'un refus d'objectif ; [goalName] nomme l'objectif qui tient un jour (« une par jour »). */
    fun sayFr(r: PlanningRefusal2027, goalName: (String) -> String?): String {
        val f = r.facts
        return when (r.code) {
            PlanningRefusal2027.Code.NO_COMPATIBLE_DISCIPLINE -> "Aucune séance à la demande ne sert cet objectif : le Coach n'en invente pas."
            PlanningRefusal2027.Code.NO_USABLE_SLOT -> when {
                f.holdingDays != null && f.holdingGoalIds != null && f.holdingDays.isNotEmpty() -> "Chaque jour libre a déjà sa séance (une par jour) : " +
                    f.holdingDays.zip(f.holdingGoalIds).joinToString(" ; ") { (d, g) -> "${day(d)} pour ${goalName(g) ?: "un autre objectif"}" } + "."
                f.occupiedSlotStarts != null -> "Les créneaux libres restants tombent pendant vos cours (${n(f.occupiedSlotStarts, "départ", "départs")})."
                f.daysWithoutUsableWindow != null -> "${n(f.daysWithoutUsableWindow, "jour", "jours")} sans plage disponible utilisable."
                f.freeSlots == 0 -> "Aucun créneau libre sur la période."
                else -> "Aucun créneau utilisable sur la période."
            }
            PlanningRefusal2027.Code.SLOTS_ALREADY_PAST -> "Les créneaux libres de la période sont déjà passés" + (f.pastSlotStarts?.let { " (${n(it, "départ", "départs")})" } ?: "") + "."
            PlanningRefusal2027.Code.SLOT_TOO_SHORT -> {
                val seen = f.slotMinutes ?: f.observedGapMinutes?.maxOrNull()
                "Créneau trop court" + (seen?.let { " : $it min" } ?: "") + (f.minimumMinutes?.let { ", il en faut au moins $it" } ?: "") +
                    (f.slotDay?.let { " (${day(it)})" } ?: "") + "."
            }
            PlanningRefusal2027.Code.DECLARED_BUDGET_INSUFFICIENT -> {
                val on = f.slotDay?.let { "Le ${day(it)}" } ?: "Ce jour-là"
                val budget = f.declaredBudgetMinutes?.let { "vos $it min déclarées" } ?: "le temps déclaré"
                val need = f.composedMinutes?.let { " pour une séance de $it min" } ?: ""
                "$on, $budget ne suffisaient pas$need." + (if (r.terminal == false) " Le Coach a cherché un autre jour." else "") +
                    quoted(f.sessionOnDemandBlockers).joinToString("") { " $it" }
            }
            PlanningRefusal2027.Code.SESSION_ON_DEMAND_REFUSED -> ("La séance n'a pas pu être composée" + (f.slotDay?.let { " le ${day(it)}" } ?: "")).let { if (it.endsWith(".")) it else "$it." } +
                quoted(f.sessionOnDemandBlockers).joinToString("") { " $it" }
            PlanningRefusal2027.Code.OTHER -> listOfNotNull(
                f.pastSlotStarts?.let { "${n(it, "départ passé", "départs passés")}" },
                f.occupiedSlotStarts?.let { "${n(it, "départ pendant un cours", "départs pendant un cours")}" },
                f.daysWithoutUsableWindow?.let { "${n(it, "jour sans plage utilisable", "jours sans plage utilisable")}" },
            ).let { parts -> if (parts.isEmpty()) "Plusieurs raisons, sans cause unique." else "Plusieurs raisons, sans cause unique : ${parts.joinToString(", ")}." }
        }
    }

    /** Un constat global, s'il a des mots ; la contradiction d'exceptions a déjà sa ligne sur le jour : null. */
    fun globalFr(r: PlanningRefusal2027): String? {
        val f = r.facts
        val date = f.localDate?.let(::day)
        return when (f.provenSubject) {
            PlanningRefusal2027.Subject.CIVIL_TIME_UNRESOLVED -> "Changement d'heure${date?.let { " le $it" } ?: ""} : l'heure ${f.engagementLabels?.joinToString(" et ")?.let { "de $it " } ?: "d'un cours "}n'existe pas ou se répète, rien n'est placé à cette heure."
            PlanningRefusal2027.Subject.CIVIL_WINDOW_HOUR_SKIPPED -> "Changement d'heure${date?.let { " le $it" } ?: ""} : ${f.skippedCivilHours?.joinToString(", ")?.let { "les heures $it de votre plage disponible" } ?: "une partie de votre plage disponible"} sautées ou répétées."
            PlanningRefusal2027.Subject.ENGAGEMENT_CONFLICT -> (f.engagementLabels?.takeIf { it.size >= 2 }?.joinToString(" et ") ?: "Deux cours") + " se chevauchent" + (date?.let { " le $it" } ?: "") + "."
            PlanningRefusal2027.Subject.CONTRADICTORY_EXCEPTIONS, null -> null
        }
    }

    /** L'explication de chaque objectif suivi, dans l'ordre transmis (`examinedGoalIds`). */
    fun explain(input: PlanningInput2027): List<GoalExplanation> {
        val goals = input.goals ?: return emptyList()
        val names = goals.associate { it.id to it.nameFr }
        val globals = input.refusals.filter { it.goalId == null }
        return goals.map { g ->
            val placed = input.proposals.count { it.placedForGoalId == g.id }
            val also = input.proposals.count { it.placedForGoalId != g.id && g.id in it.proposal.goalsServed.orEmpty() }
            val own = input.refusals.filter { it.goalId == g.id }
            val terminal = own.firstOrNull { it.terminal == true }
            val skipped = own.filter { it.terminal == false }.map { sayFr(it, names::get) }
            val global = globals.mapNotNull(::globalFr).firstOrNull()
            val why = when {
                placed > 0 -> null
                terminal != null -> sayFr(terminal, names::get)
                own.isEmpty() && global != null -> global
                own.isEmpty() -> null
                else -> null
            }
            GoalExplanation(g.id, placed, also, why, skipped, fromGlobal = placed == 0 && terminal == null && own.isEmpty() && global != null)
        }
    }

    /**
     * Les lignes de « séances non placées » quand les refus typés sont transmis : une par objectif sans séance, puis les
     * jours écartés, puis les constats globaux ; null : pas de refus typé (l'agenda garde `discarded`, tel quel).
     */
    fun unplacedFr(input: PlanningInput2027): List<String>? {
        if (input.refusals.isEmpty()) return null
        val names = input.goals?.associate { it.id to it.nameFr }.orEmpty()
        val ex = explain(input)
        val perGoal = ex.filter { it.whyNoneFr != null && !it.fromGlobal }.map { "${names[it.goalId] ?: "Objectif"} : ${it.whyNoneFr}" } +
            ex.flatMap { e -> e.skippedFr.map { "${names[e.goalId] ?: "Objectif"} : $it" } }
        // Refus d'un objectif que la liste des objectifs ne nomme pas (objectifs non transmis) : dits sans nom.
        val unnamed = input.refusals.filter { it.goalId != null && it.goalId !in names }.map { sayFr(it, names::get) }
        val global = input.refusals.filter { it.goalId == null }.mapNotNull(::globalFr).distinct()
        return (perGoal + unnamed + global).distinct()
    }
}
