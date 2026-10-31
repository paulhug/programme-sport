package com.programmesport.experience.planning

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Planning SYNTHÉTIQUE, tel que `SportPlanner.plan(horizonDays = 14)` le rendrait le mardi 20 octobre 2026 à 09:00
 * (Paris) : Judo mardi et jeudi 18:30–20:00 (jeudi 22 annulé), natation club samedi 10:00–11:00, un footing proposé
 * mercredi à 17:00 avec sa raison, une course faite hier, un objectif non servi.
 */
object PlanningFixture {
    private fun fixtureSlot(dayAt: Long, minute: Int, minutes: Int): FreeSlot2027 {
        val zone = java.time.ZoneId.of("Europe/Paris")
        val date = java.time.Instant.ofEpochMilli(dayAt).atZone(zone).toLocalDate()
        val at = date.atTime(minute / 60, minute % 60).atZone(zone).toInstant().toEpochMilli()
        return FreeSlot2027(dayAt, minute, minutes, at)
    }

    const val ZONE = "Europe/Paris"
    val zone: ZoneId = ZoneId.of(ZONE)
    val today: LocalDate = LocalDate.of(2026, 10, 20)
    val now: Long = at("2026-10-20T09:00")

    fun at(s: String): Long = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    fun day(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()
    fun date(month: Int, day: Int): LocalDate = LocalDate.of(2026, month, day)

    val judoTue = Engagement2027("judo-tue", "Judo", "martial_arts", Engagement2027.Recurrence.RECURRENT, dayIso = 2,
        startMinute = 18 * 60 + 30, minutes = 90, zoneId = ZONE)
    val judoThu = Engagement2027("judo-thu", "Judo", "martial_arts", Engagement2027.Recurrence.RECURRENT, dayIso = 4,
        startMinute = 18 * 60 + 30, minutes = 90, zoneId = ZONE,
        exceptions = listOf(EngagementException2027("x-22", day(date(10, 22)), EngagementException2027.Kind.CANCELLED)))
    val swim = Engagement2027("swim-sat", "Natation club", "swim", Engagement2027.Recurrence.RECURRENT, dayIso = 6,
        startMinute = 10 * 60, minutes = 60, zoneId = ZONE)

    fun occ(e: Engagement2027, d: LocalDate, cancelled: Boolean = false, movedTo: Long? = null) = Occurrence2027(
        e.id, e.label, e.sport, day(d) + e.startMinute * 60_000L, e.minutes, cancelled,
        movedTo?.let { Occurrence2027(e.id, e.label, e.sport, it, e.minutes) })

    val run = ProposedSession2027(fixtureSlot(day(date(10, 21)), 17 * 60, 30),
        SessionProposal2027("Footing facile", 45, "Course", "run", "plan-footing"),
        "Séance complémentaire pour l'objectif 10 km en 50 min, placée le 2026-10-21 à 17:00 : créneau libre en dehors de tes engagements.")

    const val UNSERVED = "Objectif Endurance générale : aucune discipline de séance à la demande ne le sert directement — aucune proposition inventée."

    val yesterdayRun = DoneActivity2027("act-19", "run", "Course à pied", at("2026-10-19T18:05"), durationSeconds = 55 * 60L, activeSeconds = 52 * 60L)

    val input = PlanningInput2027(
        engagements = listOf(judoTue, judoThu, swim),
        occurrences = listOf(
            occ(judoTue, date(10, 20)), occ(judoThu, date(10, 22), cancelled = true), occ(swim, date(10, 24)),
            occ(judoTue, date(10, 27)), occ(judoThu, date(10, 29)), occ(swim, date(10, 31)),
        ),
        proposals = listOf(run),
        discarded = listOf(UNSERVED),
        activities = listOf(yesterdayRun),
        nowAt = now,
        zoneId = ZONE,
        horizonDays = 14,
    )

    /*
     * §A.7 — les objectifs que `Coach.focusedGoals` rendrait : deux dans le programme « Prépa printemps » (ordre choisi :
     * 10 km puis tractions), un hors programme que le moteur n'a pas pu servir (UNSERVED). Une seconde séance proposée
     * lundi 26 sert les tractions.
     */
    val program = PlanningProgram2027("p-printemps", "Prépa printemps", goalOrder = listOf("g-10k", "g-pull"))
    val goals = listOf(
        PlanningGoal2027("g-endurance", "Endurance générale"),
        PlanningGoal2027("g-pull", "Tractions : 10 répétitions", "p-printemps"),
        PlanningGoal2027("g-10k", "10 km en 50 min", "p-printemps"),
    )
    val strength = ProposedSession2027(fixtureSlot(day(date(10, 26)), 17 * 60, 60),
        SessionProposal2027("Force haut du corps", 45, "Musculation", "strength", "plan-force", goalsServed = listOf("g-pull")),
        "Séance complémentaire pour l'objectif Tractions : 10 répétitions, placée le 2026-10-26 à 17:00 : créneau libre en dehors de tes engagements.")
    val withGoals = input.copy(
        proposals = listOf(run.copy(proposal = run.proposal.copy(goalsServed = listOf("g-10k"))), strength),
        goals = goals,
        programs = listOf(program),
        goalSelection = GoalSelection2027.ALL_ACTIVE,
    )

    private var n = 0
    val ids: () -> String = { "id-${++n}" }
}
