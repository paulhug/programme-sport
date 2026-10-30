package com.programmesport.adaptive

import com.programmesport.experience.planning.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/*
 * Banc du planning vivant : données de DÉMONSTRATION du prototype (jamais versées dans le produit ni dans le journal).
 * Mardi 20 octobre 2026, 09:00, Paris, tel que `SportPlanner.plan(horizonDays = 14)` le rendrait : Judo mardi et jeudi
 * 18:30–20:00 (jeudi 22 annulé), natation club samedi 10:00–11:00, un footing proposé mercredi 17:00 avec sa raison,
 * une course faite hier, un objectif que le Coach n'a pas pu placer.
 */
object Planning2027Demo {
    private fun fixtureSlot(dayAt: Long, minute: Int, minutes: Int): FreeSlot2027 {
        val zone = java.time.ZoneId.of("Europe/Paris")
        val date = java.time.Instant.ofEpochMilli(dayAt).atZone(zone).toLocalDate()
        val at = date.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()
        return FreeSlot2027(dayAt, minute, minutes, at)
    }

    const val ZONE = "Europe/Paris"
    private val zone = ZoneId.of(ZONE)
    val today: LocalDate = LocalDate.of(2026, 10, 20)

    fun at(s: String): Long = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    fun day(month: Int, d: Int): Long = LocalDate.of(2026, month, d).atStartOfDay(zone).toInstant().toEpochMilli()

    private val judoTue = Engagement2027("judo-tue", "Judo", "martial_arts", Engagement2027.Recurrence.RECURRENT, dayIso = 2,
        startMinute = 18 * 60 + 30, minutes = 90, zoneId = ZONE)
    private val judoThu = Engagement2027("judo-thu", "Judo", "martial_arts", Engagement2027.Recurrence.RECURRENT, dayIso = 4,
        startMinute = 18 * 60 + 30, minutes = 90, zoneId = ZONE,
        exceptions = listOf(EngagementException2027("x-22", day(10, 22), EngagementException2027.Kind.CANCELLED)))
    private val swim = Engagement2027("swim-sat", "Natation club", "swim", Engagement2027.Recurrence.RECURRENT, dayIso = 6,
        startMinute = 10 * 60, minutes = 60, zoneId = ZONE)

    private fun occ(e: Engagement2027, month: Int, d: Int, cancelled: Boolean = false) =
        Occurrence2027(e.id, e.label, e.sport, day(month, d) + e.startMinute * 60_000L, e.minutes, cancelled)

    const val REASON = "Séance complémentaire pour l'objectif 10 km en 50 min, placée le 2026-10-21 à 17:00 : créneau libre en dehors de tes engagements."
    const val UNSERVED = "Objectif Endurance générale : aucune discipline de séance à la demande ne le sert directement — aucune proposition inventée."

    val input = PlanningInput2027(
        engagements = listOf(judoTue, judoThu, swim),
        occurrences = listOf(
            occ(judoTue, 10, 20), occ(judoThu, 10, 22, cancelled = true), occ(swim, 10, 24),
            occ(judoTue, 10, 27), occ(judoThu, 10, 29), occ(swim, 10, 31),
        ),
        proposals = listOf(ProposedSession2027(fixtureSlot(day(10, 21), 17 * 60, 30),
            SessionProposal2027("Footing facile", 45, "Course", "run", "demo-footing"), REASON)),
        discarded = listOf(UNSERVED),
        activities = listOf(DoneActivity2027("act-19", "run", "Course à pied", at("2026-10-19T18:05"), durationSeconds = 55 * 60L, activeSeconds = 52 * 60L)),
        nowAt = at("2026-10-20T09:00"),
        zoneId = ZONE,
        horizonDays = 14,
    )

    /*
     * §A.7 — les objectifs que `Coach.focusedGoals` rendrait : « 10 km en 50 min » et « Tractions : 10 répétitions » dans
     * le programme « Prépa printemps » (dans cet ordre), « Endurance générale » hors programme, que le moteur n'a pas pu
     * servir (UNSERVED). Le footing sert le 10 km ; une séance de force proposée lundi 26 sert les tractions.
     */
    val program = PlanningProgram2027("demo-printemps", "Prépa printemps", goalOrder = listOf("demo-10k", "demo-pull"))
    val goals = listOf(
        PlanningGoal2027("demo-endurance", "Endurance générale"),
        PlanningGoal2027("demo-pull", "Tractions : 10 répétitions", "demo-printemps"),
        PlanningGoal2027("demo-10k", "10 km en 50 min", "demo-printemps"),
    )
    val withGoals = input.copy(
        proposals = listOf(
            input.proposals.single().let { it.copy(proposal = it.proposal.copy(goalsServed = listOf("demo-10k"))) },
            ProposedSession2027(fixtureSlot(day(10, 26), 17 * 60, 60),
                SessionProposal2027("Force haut du corps", 45, "Musculation", "strength", "demo-force", goalsServed = listOf("demo-pull")),
                "Séance complémentaire pour l'objectif Tractions : 10 répétitions, placée le 2026-10-26 à 17:00 : créneau libre en dehors de tes engagements."),
        ),
        goals = goals,
        programs = listOf(program),
        goalSelection = GoalSelection2027.ALL_ACTIVE,
    )
    val strength = "proposal-${day(10, 26)}-${17 * 60}"

    /*
     * L-CL-29 — plusieurs objectifs avec les faits typés de #127 (DÉMONSTRATION) : le footing cherché pour le 10 km sert
     * aussi les tractions ; les tractions n'ont pas de séance (le mercredi est déjà pris, une par jour) ; l'endurance
     * générale n'a aucune discipline à la demande ; le mardi a été écarté pour le 10 km (20 min déclarées).
     */
    val multiGoals = withGoals.copy(
        proposals = listOf(input.proposals.single().let {
            it.copy(placedForGoalId = "demo-10k", proposal = it.proposal.copy(goalsServed = listOf("demo-10k", "demo-pull")))
        }),
        refusals = listOf(
            PlanningRefusal2027("demo-pull", PlanningRefusal2027.Code.NO_USABLE_SLOT, true,
                PlanningRefusal2027.Facts(holdingDays = listOf(LocalDate.of(2026, 10, 21)), holdingGoalIds = listOf("demo-10k"))),
            PlanningRefusal2027("demo-endurance", PlanningRefusal2027.Code.NO_COMPATIBLE_DISCIPLINE, true),
            PlanningRefusal2027("demo-10k", PlanningRefusal2027.Code.DECLARED_BUDGET_INSUFFICIENT, false,
                PlanningRefusal2027.Facts(slotDay = LocalDate.of(2026, 10, 20), declaredBudgetMinutes = 20, composedMinutes = 45)),
        ),
        discarded = listOf("Objectif Tractions : 10 répétitions : aucun créneau libre restant — une seule séance complémentaire par jour.",
            "Objectif Endurance générale : aucune discipline de séance à la demande ne le sert directement — aucune proposition inventée."),
    )

    /** Identifiants neufs du prototype (« demo-1 », « demo-2 »…), un compteur par hôte. */
    /*
     * L-CL-27 — temps disponible de DÉMONSTRATION : rien de renseigné au départ ; une variante avec le mercredi à 45 min,
     * la séance du mercredi qui y tient, et le judo du mardi 27 porteur de deux changements contradictoires.
     */
    val budgetUnset = input.copy(weeklyBudget = WeeklyBudget2027())
    const val CONTRA_REASON = "Judo du 2026-10-27 : annulation et déplacement contradictoires ; aucune n'est appliquée."
    val budgetSet = input.copy(
        weeklyBudget = WeeklyBudget2027(mapOf(3 to 45)),
        proposals = input.proposals.map { it.copy(declaredDayBudgetMinutes = 45) },
        occurrences = input.occurrences.filterNot { it.engagementId == "judo-tue" && it.startAt >= day(10, 27) && it.startAt < day(10, 28) },
        contradictions = listOf(ContradictoryOccurrence2027("judo-tue", "Judo", ZONE, LocalDate.of(2026, 10, 27), 18 * 60 + 30, 90,
            listOf(ContradictoryOccurrence2027.Candidate(EngagementException2027.Kind.CANCELLED),
                ContradictoryOccurrence2027.Candidate(EngagementException2027.Kind.MOVED, LocalDate.of(2026, 10, 29), 19 * 60)), CONTRA_REASON)),
        discarded = input.discarded + CONTRA_REASON,
    )
    val judoContradictory = "course-judo-tue-${day(10, 27)}"

    fun ids(): () -> String { var n = 0; return { "demo-${++n}" } }

    // Clés des lignes du banc (celles de `PlanningAgenda.scene`).
    val judoToday = "course-judo-tue-${day(10, 20)}"
    val judoCancelled = "course-judo-thu-${day(10, 22)}"
    val footing = "proposal-${day(10, 21)}-${17 * 60}"
    const val ranYesterday = "done-act-19"
}
