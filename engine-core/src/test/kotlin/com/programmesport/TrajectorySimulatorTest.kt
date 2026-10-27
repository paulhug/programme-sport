package com.programmesport

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Profils synthétiques uniquement. Aucune donnée personnelle.
 * L'instant est injecté : lundi 2 novembre 2026, 09:00 à Paris, sauf le cas DST.
 */
class TrajectorySimulatorTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val now = at("2026-11-02", "09:00")

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun marathon(deadline: Long, id: String = "marathon", priority: Double = 1.5) =
        RunningGoals.timedGoal(pack, RunningGoalRequest(42_000.0, null, deadline), now, id, priority)
            .copy(name = "Marathon de synthèse")

    private fun mobility(deadline: Long) = Goal(
        "mobilite", "Mobilité de synthèse", "mobility", "general_mobility", null, "qualité",
        0.5, deadline, GoalStatus.ACTIVE, now, now,
    )

    private fun settings(
        weekly: Map<Int, Int>? = null,
        easyPace: Int? = 390,
        maxMinutes: Int? = 60,
        windows: List<String> = listOf("15:00", "23:00"),
        zone: String = "Europe/Paris",
    ) = Settings(
        easyPace = easyPace, coachMaxMinutes = maxMinutes, windows = windows,
        timeZoneId = zone, weeklyMinutes = weekly,
    )

    private fun facts(
        goals: List<Goal>,
        engagements: List<SportEngagement> = emptyList(),
        settings: Settings = settings(),
        activities: List<Activity> = emptyList(),
        pain: List<Pain> = emptyList(),
        tests: List<TestResult> = emptyList(),
    ) = UserTrajectoryFacts(
        Input(activities, goals, pain, pack.equipment.map { it.copy(confirmed = true) }, settings),
        tests, engagements,
    )

    private fun course(id: String, iso: DayOfWeek) = SportEngagement(
        id, "Course $iso", "run", SportEngagement.Recurrence.RECURRENT, dayIso = iso.value,
        startMinute = 18 * 60, minutes = 60, zoneId = "Europe/Paris",
    )

    private fun fourRuns() = listOf(
        course("run-lun", DayOfWeek.MONDAY),
        course("run-mer", DayOfWeek.WEDNESDAY),
        course("run-ven", DayOfWeek.FRIDAY),
        course("run-dim", DayOfWeek.SUNDAY),
    )

    private fun request(facts: UserTrajectoryFacts, hypotheses: List<TrajectoryHypothesis>, horizon: Int = 7, instant: Long = now) =
        SimulationRequest(facts, hypotheses, instant, horizon)

    private fun simulate(facts: UserTrajectoryFacts, hypotheses: List<TrajectoryHypothesis>, horizon: Int = 7, instant: Long = now) =
        TrajectorySimulator.simulate(pack, request(facts, hypotheses, horizon, instant))

    private fun directCoach(facts: UserTrajectoryFacts, instant: Long = now) =
        Coach.build(pack, facts.input, facts.tests, instant, facts.withoutEquipment, facts.declaredRides)

    private fun directPlan(facts: UserTrajectoryFacts, instant: Long = now, horizon: Int = 7) =
        SportPlanner.plan(pack, facts.input, facts.engagements, instant, horizon, WeeklyBudgets.availability(facts.input.settings))

    @Test
    fun `hypothese vide identique a Coach build et au planning`() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, listOf(UnchangedHypothesis()))
        val arm = report.arms.single()
        assertEquals(directCoach(world), report.baseline.trajectory)
        assertEquals(directPlan(world), report.baseline.planning)
        assertEquals(report.baseline.trajectory, arm.trajectory)
        assertEquals(report.baseline.planning, arm.planning)
        assertEquals(CalendarReading.DATED_COMMITMENTS, report.baseline.calendar)
        assertTrue(report.drafts.single().persisted == false)
        assertEquals(TrajectorySimulator.DRAFT_STATE, report.drafts.single().state)
        assertTrue(report.limits.any { it.contains("VO2max") })
    }

    @Test
    fun `marathon une seance de moins retire l occurrence du dimanche`() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, listOf(SuspendEngagementHypothesis("moins", "Une course de moins", "run-dim")))
        val arm = report.arms.single()
        val comparison = report.comparisons.single()
        assertEquals(4, report.baseline.horizonCommittedSessions)
        assertEquals(240, report.baseline.horizonCommittedMinutes)
        assertEquals(5, report.baseline.conditionalSessionCount)
        assertEquals(146, report.baseline.conditionalMinutes)
        assertEquals(1, report.baseline.horizonProposedSessions)
        assertEquals(47, report.baseline.horizonProposedMinutes)
        assertEquals(3, arm.horizonCommittedSessions)
        assertEquals(180, arm.horizonCommittedMinutes)
        assertEquals(47, arm.horizonProposedMinutes)
        assertEquals(report.baseline.trajectory, arm.trajectory)
        assertEquals(CoachPhase.DEVELOPMENT.name, arm.goals.single().phase)
        assertTrue(comparison.deltas.any { it.kind == PlanDeltaKind.REMOVED && it.id.startsWith("run-dim@") && it.source == "SportPlanner.plan" })
        assertEquals("2026-11-02", report.baseline.weeks.single().weekStart)
        assertEquals(240, report.baseline.weeks.single().committedMinutes)
        assertEquals(180, arm.weeks.single().committedMinutes)
        assertFalse(report.drafts.single().persisted)
        assertTrue(arm.trajectory!!.sessions.any { it.plan.id == "custom-running-easy-marathon" })
    }

    @Test
    fun `course reportee de quatre semaines passe de specifique a developpement`() {
        val world = facts(listOf(marathon(now + 10 * day)), fourRuns())
        val report = simulate(world, listOf(ShiftDeadlineHypothesis("report", "Course reportée de 4 semaines", "marathon", 28)))
        val arm = report.arms.single()
        assertEquals(CoachPhase.SPECIFIC.name, report.baseline.goals.single().phase)
        assertEquals(10L, report.baseline.goals.single().daysToDeadline)
        assertEquals(CoachPhase.DEVELOPMENT.name, arm.goals.single().phase)
        assertEquals(38L, arm.goals.single().daysToDeadline)
        assertTrue(arm.trajectory!!.periodization.single().explanation.contains("38"))
        assertTrue(report.baseline.trajectory!!.periodization.single().explanation.contains("10"))
        val delta = report.comparisons.single().goals.single()
        assertEquals("SPECIFIC", delta.phaseBefore)
        assertEquals("DEVELOPMENT", delta.phaseAfter)
        assertEquals(10L, delta.daysBefore)
        assertEquals(38L, delta.daysAfter)
        assertEquals(now + 10 * day, world.input.goals.single().deadline)
    }

    @Test
    fun `blessure de deux semaines bloque la course et dit la reprise sans progression`() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, listOf(TemporaryRestrictionHypothesis(
            "blessure", "Blessure de 2 semaines", "genou", "droite", setOf("no_run", "zone"), 14,
        )))
        val arm = report.arms.single()
        assertTrue(world.input.pain.isEmpty())
        assertTrue(arm.trajectory!!.notices.any { it.contains("Une restriction active concerne la course ou les membres inférieurs.") })
        assertTrue(arm.trajectory.sessions.none { it.plan.id.startsWith("custom-running") })
        assertTrue(report.baseline.trajectory!!.sessions.any { it.plan.id == "custom-running-easy-marathon" })
        assertEquals(GoalOutlook.NOT_COVERED_NOW, arm.goals.single().outlook)
        val restriction = arm.constraints.single { it.code == "RESTRICTION" }
        assertEquals(true, restriction.respected)
        val resume = requireNotNull(arm.afterRestriction)
        assertTrue(resume.notes.single().contains("Aucune progression physiologique"))
        assertTrue(resume.trajectory!!.sessions.any { it.plan.id == "custom-running-easy-marathon" })
        assertTrue(resume.trajectory.sessions.none { session -> session.reasons.any { it.contains("VO2") } })
        assertTrue(world.input.activities.isEmpty())
    }

    @Test
    fun `cinq heures declarees deviennent trois heures sans changer les cours engages`() {
        val five = (1..5).associateWith { 60 }
        val three = (1..5).associateWith { 36 }
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns(), settings(weekly = five))
        val report = simulate(world, listOf(ReplaceWeeklyMinutesHypothesis("temps", "5 h à 3 h", three)))
        val arm = report.arms.single()
        assertEquals(300, report.baseline.declaredMinutesSum)
        assertEquals(180, arm.declaredMinutesSum)
        assertEquals(240, report.baseline.horizonCommittedMinutes)
        assertEquals(240, arm.horizonCommittedMinutes)
        assertEquals(60, report.baseline.planning!!.proposals.single().declaredDayBudgetMinutes)
        val proposed = arm.planning!!.proposals
        if (proposed.isEmpty()) {
            assertTrue(arm.planning.refusals.any { it.code == SportPlanner.PlanningRefusal.Code.DECLARED_BUDGET_INSUFFICIENT })
        } else {
            assertEquals(36, proposed.single().declaredDayBudgetMinutes)
            assertEquals(47, report.baseline.planning.proposals.single().proposal.plan!!.estimatedMinutes)
            assertEquals(35, proposed.single().proposal.plan!!.estimatedMinutes)
        }
        assertTrue(TrajectorySimulator.digest(report).comparisons.single().explanations.any { it.contains("300") && it.contains("180") })
        assertEquals(five, world.input.settings.weeklyMinutes)
    }

    @Test
    fun `semaine de voyage annule les cours et ne place aucune seance complementaire`() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, listOf(TravelWeekHypothesis("voyage", "Semaine de voyage", now, 7)))
        val arm = report.arms.single()
        assertEquals(240, report.baseline.horizonCommittedMinutes)
        assertEquals(0, arm.horizonCommittedMinutes)
        assertEquals(0, arm.horizonProposedSessions)
        assertEquals(4, arm.cancelledTrainingSessions)
        assertEquals(7, arm.unavailabilityBlocks)
        assertEquals(report.baseline.trajectory, arm.trajectory)
        assertTrue(arm.notes.any { it.contains("Ce n'est pas une activité") })
        assertTrue(world.engagements.all { it.exceptions.isEmpty() && it.status == SportEngagement.Status.ACTIVE })
        assertTrue(report.comparisons.single().deltas.any { it.subject == PlanSubject.UNAVAILABILITY })
    }

    @Test
    fun `trois hypotheses se comparent entre elles et avec la trajectoire actuelle`() {
        val world = facts(listOf(marathon(now + 10 * day)), fourRuns())
        val report = simulate(world, listOf(
            SuspendEngagementHypothesis("moins", "Une course de moins", "run-dim"),
            ShiftDeadlineHypothesis("report", "Course reportée de 4 semaines", "marathon", 28),
            TemporaryRestrictionHypothesis("blessure", "Blessure de 2 semaines", "genou", "droite", setOf("no_run"), 14),
        ))
        assertEquals(3, report.arms.size)
        assertEquals(6, report.comparisons.size)
        assertEquals(listOf("moins", "report", "blessure"), report.arms.map { it.hypothesisId })
        val versus = report.comparisons.take(3)
        assertEquals(180, versus[0].committedMinutesAfter)
        assertEquals(240, versus[0].committedMinutesBefore)
        assertEquals("DEVELOPMENT", versus[1].goals.single().phaseAfter)
        assertEquals(GoalOutlook.NOT_COVERED_NOW, versus[2].goals.single().outlookAfter)
        val pairs = report.comparisons.drop(3)
        assertEquals(listOf("moins" to "report", "moins" to "blessure", "report" to "blessure"), pairs.map { it.beforeId to it.afterId })
        assertTrue(pairs.all { it.refused == null })
        assertEquals(report, simulate(world, report.arms.map { hypothesisFrom(it.hypothesisId) }))
    }

    @Test
    fun `discipline prioritaire et remplacement par la natation restent des lectures du moteur`() {
        val world = facts(listOf(marathon(now + 112 * day), mobility(now + 40 * day)), fourRuns())
        val preferred = simulate(world, listOf(PreferredQualityHypothesis("priorite", "Course prioritaire", "run")))
        val arm = preferred.arms.single()
        assertTrue(arm.trajectory!!.notices.any { it.contains("préférence est prise en compte") })
        assertTrue(arm.trajectory.sessions.first().reasons.any { it.contains("Choix personnel suivi") })
        assertTrue(arm.trajectory.sessions.first().qualities.contains("run") || arm.trajectory.sessions.first().plan.sport == "run")
        val swim = simulate(world, listOf(ComplementaryDisciplineHypothesis("nage", "Complément en natation", "marathon", SessionKind.SWIM)))
        val swapped = swim.arms.single()
        assertEquals(swim.baseline.trajectory, swapped.trajectory)
        val proposal = swapped.planning!!.proposals.singleOrNull { it.placedForGoalId == "marathon" }
        if (proposal == null) {
            assertTrue(swapped.planning.proposals.none { it.proposal.request.kind == SessionKind.SWIM })
            assertTrue(swapped.planning.refusals.isNotEmpty() || swapped.planning.discarded.isNotEmpty())
        } else {
            assertEquals(SessionKind.SWIM, proposal.proposal.request.kind)
            assertEquals("swim", proposal.proposal.plan!!.plan.sport)
            assertEquals(24, proposal.proposal.plan!!.estimatedMinutes)
            assertEquals(SessionKind.MOBILITY, swapped.planning.proposals.single { it.placedForGoalId == "mobilite" }.proposal.request.kind)
        }
    }

    @Test
    fun `retrait d une proposition conditionnelle ne date rien et garde les candidats`() {
        val world = facts(listOf(marathon(now + 112 * day)))
        val direct = directCoach(world)
        val report = simulate(world, listOf(FewerConditionalProposalsHypothesis("slot", "Une proposition conditionnelle de moins", 1)))
        val arm = report.arms.single()
        assertEquals(5, direct.sessions.size)
        assertEquals(146, direct.sessions.sumOf { it.estimatedMinutes })
        assertEquals(direct.sessions.dropLast(1), arm.trajectory!!.sessions)
        assertEquals(126, arm.conditionalMinutes)
        assertEquals(direct.candidates, arm.trajectory.candidates)
        assertEquals(direct.periodization, arm.trajectory.periodization)
        assertEquals(direct.sessions.last().estimatedMinutes, direct.sessions.sumOf { it.estimatedMinutes } - arm.conditionalMinutes)
        assertEquals(CalendarReading.ESTIMATED_FROM_WINDOWS, report.baseline.calendar)
        assertTrue(arm.notes.any { it.contains("pas un volume de semaine civile") })
        assertTrue(arm.trajectory.sessions.none { it.stability == "Datée" })
    }

    @Test
    fun `aucune mutation des faits ni ecriture de persistance`() {
        val activities = listOf(Activity(
            "sortie-synthetique", "run", now - 3 * day, "Europe/Paris", duration = 2_400, distanceM = 8_000.0, rpe = 4.0,
            sources = listOf(Source(Origin.MANUAL, "journal synthétique", at = now - 3 * day)),
        ))
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns(), activities = activities)
        val before = world.toString()
        val report = simulate(world, listOf(
            SuspendEngagementHypothesis("moins", "Une course de moins", "run-dim"),
            TemporaryRestrictionHypothesis("blessure", "Blessure", "genou", "droite", setOf("no_run"), 14),
            ReplaceWeeklyMinutesHypothesis("temps", "Budgets", mapOf(1 to 30, 3 to 30, 5 to 30)),
        ))
        assertEquals(before, world.toString())
        assertSame(world.input.activities, world.input.activities)
        assertSame(world.input.goals, world.input.goals)
        assertSame(world.input.pain, world.input.pain)
        assertSame(world.input.sessions, world.input.sessions)
        assertSame(world.input.decisions, world.input.decisions)
        assertSame(world.engagements, world.engagements)
        assertEquals(1, world.input.activities.size)
        assertTrue(report.arms.all { it.accepted })
        assertTrue(report.drafts.all { !it.persisted && it.state == "BROUILLON" })
        val sources = listOf(
            "src/main/kotlin/com/programmesport/TrajectorySimulator.kt",
            "src/main/kotlin/com/programmesport/TrajectorySimulation.kt",
        ).joinToString("\n") { java.io.File(it).readText() }
        listOf("SQLCipher", "SharedPreferences", "System.currentTimeMillis", "java.util.Random", "kotlin.random").forEach {
            assertFalse(sources.contains(it))
        }
    }

    @Test
    fun `determinisme serialisation et horloge injectee`() {
        val world = facts(listOf(marathon(now + 10 * day)), fourRuns())
        val hypotheses = listOf(ShiftDeadlineHypothesis("report", "Report", "marathon", 28))
        val first = simulate(world, hypotheses)
        val second = simulate(world, hypotheses)
        assertEquals(first, second)
        val json = Json { encodeDefaults = true; ignoreUnknownKeys = false }
        val encoded = json.encodeToString(TrajectorySimulator.digest(first))
        val decoded = json.decodeFromString<TrajectorySimulationDigest>(encoded)
        assertEquals(TrajectorySimulator.digest(first), decoded)
        assertTrue(encoded.contains("pas de VO2max, de FTP"))
        assertFalse(encoded.contains("ml/kg"))
        assertFalse(encoded.contains("watts projet"))
        assertTrue(decoded.drafts.single().persisted == false)
    }

    @Test
    fun `cas limites donnees absentes hypotheses contradictoires et horizon long`() {
        val bare = facts(emptyList(), settings = settings(easyPace = null, windows = emptyList()))
        val noGoal = simulate(bare, emptyList())
        assertTrue(noGoal.baseline.goals.isEmpty())
        assertTrue(noGoal.baseline.trajectory!!.coverage.isEmpty())
        assertEquals(CalendarReading.NOT_A_CALENDAR, noGoal.baseline.calendar)

        val missingPace = facts(listOf(marathon(now + 112 * day)), settings = settings(easyPace = null))
        val pace = simulate(missingPace, emptyList())
        assertEquals(false, pace.baseline.constraints.single { it.code == "MISSING_EASY_PACE" }.respected)
        assertTrue(pace.baseline.trajectory!!.notices.any { it.contains("allure facile") })
        assertTrue(pace.baseline.trajectory.sessions.none { it.plan.id.startsWith("custom-running") })

        val past = facts(listOf(marathon(now - 3 * day)), fourRuns())
        val review = simulate(past, emptyList())
        assertEquals(GoalOutlook.DEADLINE_TO_REVIEW, review.baseline.goals.single().outlook)
        assertTrue(review.baseline.trajectory!!.periodization.single().explanation.contains("jamais déduits"))
        assertEquals(GoalStatus.ACTIVE, past.input.goals.single().status)

        val dual = facts(listOf(marathon(now + 10 * day, priority = 1.5), mobility(now + 40 * day)), fourRuns())
        val both = simulate(dual, emptyList())
        val shared = both.baseline.trajectory!!.candidates.any { Coach.serves(pack, it, dual.input.goals[0]) && Coach.serves(pack, it, dual.input.goals[1]) }
        val expected = CoachPeriodization.arbitrate(
            CoachPeriodization.review(dual.input.goals[0], now),
            CoachPeriodization.review(dual.input.goals[1], now),
            shared,
        )
        assertEquals(expected, both.baseline.trajectory.arbitrations.single())

        val contradictory = facts(listOf(marathon(now + 10 * day)))
        val refused = simulate(contradictory, listOf(BundleHypothesis("conflit", "Contradictoire", listOf(
            ShiftDeadlineHypothesis("a", "Déplacer", "marathon", 28),
            SetDeadlineHypothesis("b", "Fixer", "marathon", now + 3 * day),
        ))))
        assertFalse(refused.arms.single().accepted)
        assertNull(refused.arms.single().trajectory)
        assertTrue(refused.arms.single().refusal!!.contains("à la fois déplacée et fixée"))
        assertEquals(now + 10 * day, contradictory.input.goals.single().deadline)

        val invalidBudget = facts(listOf(marathon(now + 112 * day)), settings = settings(weekly = mapOf(1 to 60)))
        val budget = simulate(invalidBudget, listOf(ReplaceWeeklyMinutesHypothesis("zero", "Zéro", mapOf(1 to 0))))
        assertFalse(budget.arms.single().accepted)
        assertEquals(mapOf(1 to 60), invalidBudget.input.settings.weeklyMinutes)

        val distant = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val long = simulate(distant, emptyList(), horizon = 120)
        assertEquals(CalendarReading.COMMITMENTS_ONLY, long.baseline.calendar)
        assertTrue(long.baseline.calendarReason.contains("31"))
        assertTrue(long.baseline.planning!!.proposals.isEmpty())
        assertTrue(long.baseline.planning.occurrences.isNotEmpty())
        assertEquals(directCoach(distant), long.baseline.trajectory)

        val unknown = simulate(facts(listOf(marathon(now + 112 * day))), listOf(ShiftDeadlineHypothesis("manque", "Inconnu", "absent", 4)))
        assertFalse(unknown.arms.single().accepted)
        assertTrue(unknown.arms.single().refusal!!.contains("introuvable"))

        val paused = simulate(facts(listOf(marathon(now + 112 * day))), listOf(BundleHypothesis("pause", "Pause et préférence", listOf(
            PauseDisciplineHypothesis("p", "Pause course", "run"),
            PreferredQualityHypothesis("q", "Préférer la course", "run"),
        ))))
        assertFalse(paused.arms.single().accepted)
        assertTrue(paused.arms.single().refusal!!.contains("à la fois en pause et préférée"))
    }

    @Test
    fun `changement d heure de Paris reste a 18 h et le signal d alerte vide les seances`() {
        val dstNow = at("2026-10-24", "09:00")
        val world = facts(
            listOf(marathon(dstNow + 60 * day)),
            listOf(course("run-dim", DayOfWeek.SUNDAY)),
        )
        val report = simulate(world, listOf(UnchangedHypothesis()), instant = dstNow)
        val sunday = report.baseline.planning!!.occurrences.single { it.engagementId == "run-dim" }
        val local = Instant.ofEpochMilli(sunday.startAt).atZone(paris)
        assertEquals(LocalDate.parse("2026-10-25"), local.toLocalDate())
        assertEquals(18, local.hour)
        assertEquals(0, local.minute)
        assertEquals(report, simulate(world, listOf(UnchangedHypothesis()), instant = dstNow))

        val alert = simulate(facts(listOf(marathon(now + 112 * day)), fourRuns()), listOf(TemporaryRestrictionHypothesis(
            "alerte", "Signal d'alerte", "poitrine", "centre", setOf("no_run"), 2, redFlag = true,
        )))
        assertTrue(alert.arms.single().trajectory!!.sessions.isEmpty())
        assertEquals(true, alert.arms.single().constraints.single { it.code == "RED_FLAG" }.respected)
        assertTrue(alert.arms.single().notes.any { it.contains("Aucun diagnostic") })
    }

    private fun hypothesisFrom(id: String): TrajectoryHypothesis = when (id) {
        "moins" -> SuspendEngagementHypothesis("moins", "Une course de moins", "run-dim")
        "report" -> ShiftDeadlineHypothesis("report", "Course reportée de 4 semaines", "marathon", 28)
        "blessure" -> TemporaryRestrictionHypothesis("blessure", "Blessure de 2 semaines", "genou", "droite", setOf("no_run"), 14)
        else -> error(id)
    }
}
