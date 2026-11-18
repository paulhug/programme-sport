package com.programmesport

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
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * Deuxième génération du simulateur. Profils synthétiques uniquement.
 * L'instant de référence est injecté. Aucune écriture.
 */
class TrajectorySimulatorV2Test {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val now = at("2026-11-02", "09:00")

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun marathon(deadline: Long, id: String = "marathon", priority: Double = 1.5, created: Long = now) =
        RunningGoals.timedGoal(pack, RunningGoalRequest(42_000.0, null, deadline), created, id, priority)
            .copy(name = "Marathon de synthèse")

    private fun goal(id: String, name: String, quality: String, deadline: Long, priority: Double = 1.0) = Goal(
        id, name, quality, quality, null, "qualité", priority, deadline, GoalStatus.ACTIVE, now, now,
    )

    private fun settings(
        weekly: Map<Int, Int>? = null,
        easyPace: Int? = 390,
        maxMinutes: Int? = 60,
        windows: List<String> = listOf("15:00", "23:00"),
        zone: String? = "Europe/Paris",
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
    ) = UserTrajectoryFacts(
        Input(activities, goals, pain, pack.equipment.map { it.copy(confirmed = true) }, settings),
        emptyList(), engagements,
    )

    private fun course(id: String, iso: DayOfWeek, minute: Int = 18 * 60, zone: String = "Europe/Paris") = SportEngagement(
        id, "Course $iso", "run", SportEngagement.Recurrence.RECURRENT, dayIso = iso.value,
        startMinute = minute, minutes = 60, zoneId = zone,
    )

    private fun fourRuns() = listOf(
        course("run-lun", DayOfWeek.MONDAY),
        course("run-mer", DayOfWeek.WEDNESDAY),
        course("run-ven", DayOfWeek.FRIDAY),
        course("run-dim", DayOfWeek.SUNDAY),
    )

    private fun simulate(world: UserTrajectoryFacts, hypotheses: List<TrajectoryHypothesis>, horizon: Int = 7, instant: Long = now) =
        TrajectorySimulator.simulate(pack, SimulationRequest(world, hypotheses, instant, horizon))

    @Test
    fun leFilNeDatePasLesPropositionsConditionnelles() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, emptyList())
        val timeline = TrajectoryTimeline.read(report.baseline, world, paris, 7)
        val conditional = timeline.items.filter { it.kind == FilItemKind.CONDITIONAL_PROPOSAL }
        assertEquals(5, conditional.size)
        assertTrue(conditional.all { it.day == null && !it.ghostOnFil && it.standing == ValueStanding.CONDITIONAL_PROPOSAL })
        val dated = timeline.items.filter { it.kind == FilItemKind.DATED_ENGAGEMENT && it.ghostOnFil }
        assertEquals(4, dated.size)
        assertTrue(dated.all { it.day != null && it.low == 60.0 && it.high == 60.0 && it.standing == ValueStanding.DECLARED_CONSEQUENCE })
        val deadline = timeline.items.single { it.kind == FilItemKind.GOAL_DATE }
        assertNotNull(deadline.day)
        assertNull(deadline.low)
        assertFalse(deadline.ghostOnFil)
        assertTrue(timeline.items.none { it.kind == FilItemKind.CONDITIONAL_PROPOSAL && it.ghostOnFil })
        assertTrue(conditional.first().methodFr.contains("Aucune date"))
        assertTrue(dated.first().origin == "SportPlanner.plan")
    }

    @Test
    fun unCoursDeMinuitResteLeJourCivilDeclare() {
        val instant = at("2026-11-02", "00:30")
        val deadline = at("2026-11-02", "22:00")
        val world = facts(listOf(marathon(deadline, created = instant)), listOf(course("run-minuit", DayOfWeek.MONDAY, minute = 30)))
        val report = simulate(world, listOf(UnchangedHypothesis()), instant = instant)
        val occurrence = report.baseline.planning!!.occurrences.single()
        val civil = Instant.ofEpochMilli(occurrence.startAt).atZone(paris)
        val utc = Instant.ofEpochMilli(occurrence.startAt).atZone(ZoneOffset.UTC)
        assertEquals(LocalDate.of(2026, 11, 2), civil.toLocalDate())
        assertEquals(0, civil.hour)
        assertEquals(30, civil.minute)
        assertEquals(LocalDate.of(2026, 11, 1), utc.toLocalDate())
        assertEquals("2026-11-02", report.baseline.weeks.single().weekStart)
        val civilDays = GoalDates.days(deadline, instant, paris)
        val systemDays = GoalDates.days(deadline, instant, ZoneId.systemDefault())
        assertEquals(civilDays, report.baseline.goals.single().daysToDeadline)
        assertEquals(CoachPhase.EVENT_DAY, report.baseline.trajectory!!.periodization.single().phase)
        val unzoned = Coach.build(pack, world.input, world.tests, instant)
        if (systemDays != civilDays) {
            assertEquals(systemDays, unzoned.periodization.single().daysToDeadline)
            assertTrue(unzoned.periodization.single().phase != CoachPhase.EVENT_DAY)
        }
        assertEquals(report, simulate(world, listOf(UnchangedHypothesis()), instant = instant))
    }

    @Test
    fun horizonLongEngagementsRecurrentsSansSeanceImaginaire() {
        val world = facts(listOf(marathon(now + 200 * day)), fourRuns())
        val report = simulate(world, emptyList(), horizon = 100)
        assertEquals(CalendarReading.COMMITMENTS_ONLY, report.baseline.calendar)
        assertTrue(report.baseline.planning!!.proposals.isEmpty())
        val start = LocalDate.of(2026, 11, 2)
        val end = start.plusDays(100)
        var expected = 0
        var cursor = start
        while (cursor.isBefore(end)) {
            if (cursor.dayOfWeek.value in setOf(1, 3, 5, 7)) expected += 1
            cursor = cursor.plusDays(1)
        }
        assertEquals(expected, report.baseline.horizonCommittedSessions)
        assertEquals(expected * 60, report.baseline.horizonCommittedMinutes)
        assertTrue(report.baseline.notes.any { it.contains("incertitude") })
        report.baseline.planning.occurrences.forEach { occurrence ->
            val local = Instant.ofEpochMilli(occurrence.startAt).atZone(paris)
            assertEquals(18, local.hour)
            assertTrue(local.toLocalDate().dayOfWeek.value in setOf(1, 3, 5, 7))
        }
        val tooFar = simulate(world, emptyList(), horizon = 2000)
        assertEquals(CalendarReading.NOT_A_CALENDAR, tooFar.baseline.calendar)
        assertNull(tooFar.baseline.planning)
        val noEngagement = simulate(facts(listOf(marathon(now + 200 * day))), emptyList(), horizon = 100)
        assertEquals(CalendarReading.NOT_A_CALENDAR, noEngagement.baseline.calendar)
        assertNull(noEngagement.baseline.planning)
        val timeline = TrajectoryTimeline.read(report.baseline, world, paris, 100)
        assertTrue(timeline.items.any { it.kind == FilItemKind.UNKNOWN_HORIZON && it.standing == ValueStanding.NOT_CALCULABLE })
        assertTrue(timeline.items.none { it.kind == FilItemKind.DATED_COMPLEMENTARY })
    }

    @Test
    fun changementDHeurePrintempsLeCoursResteA18h() {
        val instant = at("2027-03-26", "09:00")
        val world = facts(listOf(marathon(instant + 40 * day, created = instant)), listOf(course("run-dim", DayOfWeek.SUNDAY)))
        val report = simulate(world, emptyList(), horizon = 14, instant = instant)
        val sunday = report.baseline.planning!!.occurrences.filter { it.engagementId == "run-dim" }
        assertEquals(2, sunday.size)
        sunday.forEach { occurrence ->
            val local = Instant.ofEpochMilli(occurrence.startAt).atZone(paris)
            assertEquals(DayOfWeek.SUNDAY, local.dayOfWeek)
            assertEquals(18, local.hour)
            assertEquals(0, local.minute)
        }
        assertEquals(LocalDate.of(2027, 3, 28), Instant.ofEpochMilli(sunday.first().startAt).atZone(paris).toLocalDate())
    }

    @Test
    fun moinsDeDisponibiliteGardeLesEngagementsEtDitLesExpositions() {
        val weekly = mapOf(1 to 60, 3 to 60, 5 to 60, 7 to 60)
        val reduced = mapOf(1 to 10, 3 to 60, 5 to 60, 7 to 60)
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns(), settings(weekly = weekly))
        val report = simulate(world, listOf(ReplaceWeeklyMinutesHypothesis("trois", "Lundi trop court", reduced)))
        val reading = TrajectoryReadings.availability(report.baseline, report.arms.single())
        assertTrue(reading.engagementsUnchanged)
        assertEquals(listOf("run-dim", "run-lun", "run-mer", "run-ven"), reading.unchangedEngagementIds)
        assertEquals(240, report.baseline.horizonCommittedMinutes)
        assertEquals(240, report.arms.single().horizonCommittedMinutes)
        assertEquals(240, report.baseline.declaredMinutesSum)
        assertEquals(190, report.arms.single().declaredMinutesSum)
        assertEquals(5, report.baseline.conditionalSessionCount)
        assertEquals(5, report.arms.single().conditionalSessionCount)
        assertTrue(reading.presentableConditionalPlanIds.isNotEmpty())
        assertTrue(reading.exposures.all { it.conditionalBefore == it.conditionalAfter })
        assertTrue(reading.statements.any { it.topic == "disponibilite" && it.standing == ValueStanding.DECLARED_CONSEQUENCE })
        assertTrue(reading.statements.any { it.standing == ValueStanding.CONDITIONAL_PROPOSAL })
        assertTrue(reading.exposures.first().text.contains("pas une perte de forme") || reading.exposures.first().text.contains("Aucune baisse"))
        assertEquals(world.input.settings.weeklyMinutes, weekly)
    }

    @Test
    fun unBudgetDeSeanceRetireDesPropositionsSansToucherAuxCours() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, listOf(SessionBudgetHypothesis("court", "Séances plus courtes", 36)))
        val reading = TrajectoryReadings.availability(report.baseline, report.arms.single())
        assertTrue(reading.engagementsUnchanged)
        assertEquals(240, report.arms.single().horizonCommittedMinutes)
        // Le classement reste de cinq places : les courses faciles de 37 min sortent, les places se remplissent avec ce qui tient.
        assertEquals(5, report.baseline.conditionalSessionCount)
        assertEquals(5, report.arms.single().conditionalSessionCount)
        assertEquals(146, report.baseline.conditionalMinutes)
        assertEquals(112, report.arms.single().conditionalMinutes)
        assertTrue(reading.exposures.any { it.conditionalAfter < it.conditionalBefore && it.text.contains("pas une perte de forme") })
        assertTrue(reading.presentableConditionalPlanIds.none { it.startsWith("custom-running-easy") })
        assertTrue(reading.presentableConditionalPlanIds.contains("custom-running-support-marathon"))
    }

    @Test
    fun ajouterLaNatationOccupeDuTempsSansGainPhysiologique() {
        val swim = SportEngagement(
            "nage", "Natation club", "swim", SportEngagement.Recurrence.RECURRENT,
            dayIso = DayOfWeek.TUESDAY.value, startMinute = 16 * 60, minutes = 45, zoneId = "Europe/Paris",
        )
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, listOf(AddRecurringEngagementHypothesis("nage-hebdo", "Natation hebdomadaire", swim)))
        val reading = TrajectoryReadings.addedDiscipline(report.baseline, report.arms.single(), "nage")
        assertEquals(240, reading.committedMinutesBefore)
        assertEquals(285, reading.committedMinutesAfter)
        assertEquals(4, world.engagements.size)
        assertTrue(report.arms.single().notes.any { it.contains("Aucune amélioration physiologique") })
        assertTrue(reading.statements.any { it.standing == ValueStanding.DECLARED_CONSEQUENCE && it.text.contains("physiologique") })
        assertTrue(reading.statements.any { it.standing == ValueStanding.ESTIMATE })
        val timeline = TrajectoryTimeline.read(report.arms.single(), world.copy(engagements = world.engagements + swim), paris, 7)
        assertTrue(timeline.items.any { it.sport == "swim" && it.kind == FilItemKind.DATED_ENGAGEMENT && it.day == LocalDate.of(2026, 11, 3) })
    }

    @Test
    fun echeanceRapprocheeRecalculeLaPeriodeSansPromettreLaReussite() {
        val deadline = now + 120 * day
        val world = facts(listOf(marathon(deadline)), fourRuns())
        val report = simulate(world, listOf(ShiftDeadlineHypothesis("proche", "Échéance rapprochée", "marathon", -102)))
        val reading = TrajectoryReadings.deadline(report.baseline, report.arms.single(), "marathon")
        assertEquals("DEVELOPMENT", reading.phaseBefore)
        assertEquals(120L, reading.daysBefore)
        assertEquals("SPECIFIC", reading.phaseAfter)
        assertEquals(18L, reading.daysAfter)
        assertTrue(reading.statements.single().text.contains("Aucune réussite"))
        assertTrue(reading.statements.single().standing == ValueStanding.EXACT_CALCULATION)
        assertEquals(deadline, world.input.goals.single().deadline)
        assertFalse(reading.statements.single().text.contains("VO2"))
    }

    @Test
    fun restrictionCourseRetireLesPropositionsEtLaisseDireCeQuiNeSeCalculePas() {
        val mobility = goal("mobilite", "Mobilité de synthèse", "mobility", now + 80 * day, 0.5)
        val world = facts(listOf(marathon(now + 112 * day), mobility), fourRuns())
        val report = simulate(world, listOf(TemporaryRestrictionHypothesis(
            "genou", "Genou deux semaines", "genou", "droite", setOf("no_run", "zone"), 14,
        )))
        val reading = TrajectoryReadings.restriction(report.baseline, report.arms.single())
        assertTrue(reading.removedConditionalPlanIds.any { it.startsWith("custom-running") })
        assertTrue(reading.remainingConditionalPlanIds.none { it.startsWith("custom-running") })
        assertEquals(true, reading.respected)
        assertTrue(reading.notCalculable.any { it.contains("forme") })
        assertTrue(reading.statements.any { it.standing == ValueStanding.NOT_CALCULABLE })
        assertTrue(reading.statements.any { it.standing == ValueStanding.EXACT_CALCULATION && it.topic == "blocage" })
        assertTrue(world.input.pain.isEmpty())
    }

    @Test
    fun objectifsConcurrentsExposentLArbitrageSansCompatibiliteCertaine() {
        val deadline = now + 90 * day
        val club = SportEngagement(
            "judo", "Judo club", "judo", SportEngagement.Recurrence.RECURRENT,
            dayIso = DayOfWeek.THURSDAY.value, startMinute = 19 * 60, minutes = 90, zoneId = "Europe/Paris",
        )
        val world = facts(
            listOf(
                marathon(deadline),
                goal("force", "Force relative", "strength", deadline, 1.0),
                goal("prehension", "Préhension", "grip", deadline, 1.0),
            ),
            fourRuns() + club,
        )
        val report = simulate(world, emptyList())
        val reading = TrajectoryReadings.competition(report.baseline)
        assertEquals(listOf("force", "marathon", "prehension"), reading.goalIds.sorted())
        assertTrue(reading.arbitrations.size >= 3)
        assertTrue(reading.statements.any { it.text.contains("compatibilité physiologique") && it.standing == ValueStanding.NOT_CALCULABLE })
        assertTrue(reading.blockers.any { it.contains("Préhension") || it.contains("repère") || it.contains("test") })
        assertEquals(90, report.baseline.planning!!.occurrences.count { it.engagementId == "judo" }.let { it * 90 })
        assertTrue(report.baseline.trajectory!!.arbitrations.all { it.explanation.isNotBlank() })
    }

    @Test
    fun adoptionExigeUnRecalculSiLesFaitsChangentEtNEcritRien() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val request = SimulationRequest(world, listOf(SuspendEngagementHypothesis("moins", "Une course de moins", "run-dim")), now, 7)
        val report = TrajectorySimulator.simulate(pack, request)
        val card = TrajectoryAdoption.card(request, report, "moins")
        assertFalse(card.persisted)
        assertEquals(listOf("suspendre run-dim"), card.changedParameters)
        assertTrue(card.proposedDifferences.any { it.contains("run-dim") })
        assertTrue(card.preconditions.any { it.contains("recalcul") })
        val same = TrajectoryAdoption.verify(card, world, now, 7)
        assertTrue(same.matches)
        val changed = world.copy(input = world.input.copy(goals = world.input.goals.map { it.copy(deadline = now + 10 * day) }))
        val stale = TrajectoryAdoption.verify(card, changed, now, 7)
        assertFalse(stale.matches)
        assertTrue(stale.reason.contains("recalcul"))
        assertEquals(now + 112 * day, world.input.goals.single().deadline)
        assertEquals(TrajectoryAdoption.fingerprint(world, now, 7), card.factsFingerprint)
        assertEquals(TrajectoryAdoption.fingerprint(world, now, 7), TrajectoryAdoption.fingerprint(world, now, 7))
    }

    @Test
    fun volumesVidesNombreuxEtIncompletsRestentDeterministes() {
        val empty = facts(emptyList(), settings = settings(easyPace = null, windows = emptyList(), zone = null))
        val emptyReport = simulate(empty, emptyList())
        assertEquals(emptyReport, simulate(empty, emptyList()))
        // Audit C : sans fuseau déclaré, le simulateur suit le fuseau de l'appareil.
        assertEquals(java.time.ZoneId.systemDefault().id, emptyReport.zoneId)
        val timeline = TrajectoryTimeline.read(emptyReport.baseline, empty, ZoneOffset.UTC, 7)
        assertTrue(timeline.items.any { it.standing == ValueStanding.MISSING || it.standing == ValueStanding.NOT_CALCULABLE })

        val few = activities(400)
        val many = activities(2000)
        val baseGoals = listOf(marathon(now + 112 * day), goal("force", "Force relative", "strength", now + 80 * day))
        val worldFew = facts(baseGoals, fourRuns(), activities = few)
        val worldMany = facts(baseGoals, fourRuns(), activities = many)
        val hypotheses = listOf(
            SuspendEngagementHypothesis("moins", "Dimanche", "run-dim"),
            ShiftDeadlineHypothesis("proche", "Plus tôt", "marathon", -40),
            TemporaryRestrictionHypothesis("genou", "Genou", "genou", "droite", setOf("no_run"), 14),
        )
        val started = System.nanoTime()
        val first = simulate(worldFew, hypotheses)
        val fewNanos = System.nanoTime() - started
        val manyStarted = System.nanoTime()
        val heavy = simulate(worldMany, listOf(UnchangedHypothesis()))
        val manyNanos = System.nanoTime() - manyStarted
        assertEquals(first, simulate(worldFew, hypotheses))
        assertEquals(heavy, simulate(worldMany, listOf(UnchangedHypothesis())))
        assertSame(few, worldFew.input.activities)
        assertSame(many, worldMany.input.activities)
        assertEquals(400, worldFew.input.activities.size)
        assertEquals(2000, worldMany.input.activities.size)
        assertTrue(fewNanos > 0 && manyNanos > 0)
        println("P6v2 perf activités=400 hypothèses=3 ms=${fewNanos / 1_000_000} activités=2000 hypothèses=1 ms=${manyNanos / 1_000_000}")
        assertTrue(first.arms.all { it.accepted })
        assertFalse(heavy.baseline.notes.any { it.contains("VO2max") && it.contains("ml/kg") })
    }

    @Test
    fun lesFaitsSuffisentARemplirFutureArmSansDateInventee() {
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns())
        val report = simulate(world, emptyList())
        val arm = report.baseline
        val timeline = TrajectoryTimeline.read(arm, world, paris, 7)
        assertEquals("Engagements datés", arm.calendarPhraseFr)
        assertNull(arm.refusedFr)
        assertNull(arm.calendarGapFr)
        assertTrue(arm.provenance.lineFr.contains("Coach.build"))
        assertTrue(arm.provenance.lineFr.contains("SportPlanner.plan"))
        val coachStatuses = setOf(
            "Couverture complète disponible",
            "Couverture complète partielle",
            "Non couvert maintenant",
            "Prescription incomplète écartée",
        )
        assertTrue(arm.goals.all { it.coverage in coachStatuses })
        assertEquals(arm.goals.map { it.name to it.coverage }, arm.goalsFr())
        assertTrue(arm.goalsFr().none { sLooksLikeOutlook(it.second) })
        assertEquals(arm.trajectory!!.sessions.map { it.plan.name to it.estimatedMinutes }, arm.conditionalPairs())
        assertEquals(arm.conditionalSessionCount, arm.conditionalPairs().size)
        val conditional = timeline.items.filter { it.kind == FilItemKind.CONDITIONAL_PROPOSAL }
        assertTrue(conditional.all { it.day == null && it.at == null && it.planId != null && it.low != null })
        assertEquals(arm.trajectory.sessions.map { it.plan.id }, conditional.map { it.planId })

        val training = arm.planning!!.occurrences.filter {
            !it.cancelled && !it.engagementId.startsWith(TrajectorySimulator.TRAVEL_PREFIX)
        }
        val dated = timeline.items.filter { it.kind == FilItemKind.DATED_ENGAGEMENT && it.ghostOnFil }
        assertEquals(training.map { (it.movedTo ?: it).engagementId }, dated.map { it.engagementId })
        assertEquals(training.map { (it.movedTo ?: it).startAt }, dated.map { it.at })
        assertTrue(dated.all { it.day != null && it.unit == "min" && it.low == 60.0 })
        val proposals = arm.planning.proposals
        val complementary = timeline.items.filter { it.kind == FilItemKind.DATED_COMPLEMENTARY }
        assertEquals(proposals.map { it.slot.startAt }, complementary.map { it.at })
        assertEquals(proposals.map { it.proposal.plan?.plan?.id }, complementary.map { it.planId })
        assertTrue(proposals.isNotEmpty())
        assertTrue(timeline.items.none { it.kind == FilItemKind.GOAL_DATE && it.ghostOnFil })
        assertTrue(timeline.items.none { it.kind == FilItemKind.UNAVAILABILITY && it.ghostOnFil })

        val refused = simulate(world, listOf(BundleHypothesis("conflit", "Contradictoire", listOf(
            ShiftDeadlineHypothesis("a", "Déplacer", "marathon", 28),
            SetDeadlineHypothesis("b", "Fixer", "marathon", now + 3 * day),
        )))).arms.single()
        assertEquals("Hypothèse refusée : aucun calendrier calculé.", refused.calendarPhraseFr)
        assertTrue(refused.refusedFr!!.contains("à la fois déplacée et fixée"))
        assertNull(refused.calendarGapFr)
        assertTrue(refused.conditionalPairs().isEmpty())
        assertTrue(refused.goalsFr().isEmpty())

        val long = simulate(world, emptyList(), horizon = 100).baseline
        assertEquals(CalendarReading.COMMITMENTS_ONLY.phraseFr, long.calendarPhraseFr)
        assertNull(long.refusedFr)
        assertEquals(long.calendarReason, long.calendarGapFr)
        assertTrue(long.calendarGapFr!!.contains("31"))
        assertTrue(long.conditionalPairs().isNotEmpty())
        val longTimeline = TrajectoryTimeline.read(long, world, paris, 100)
        assertTrue(longTimeline.items.any { it.kind == FilItemKind.DATED_ENGAGEMENT && it.ghostOnFil && it.at != null })
        assertTrue(longTimeline.items.none { it.kind == FilItemKind.DATED_COMPLEMENTARY })

        val away = simulate(world, listOf(TravelWeekHypothesis("voyage", "Semaine de voyage", now, 7))).arms.single()
        val awayTimeline = TrajectoryTimeline.read(away, world, paris, 7)
        val blocked = awayTimeline.items.filter { it.kind == FilItemKind.UNAVAILABILITY }
        assertTrue(blocked.isNotEmpty())
        assertTrue(blocked.all { !it.ghostOnFil && it.at != null && it.engagementId!!.startsWith(TrajectorySimulator.TRAVEL_PREFIX) })
        val cancelled = awayTimeline.items.filter { it.kind == FilItemKind.DATED_ENGAGEMENT && !it.ghostOnFil }
        assertTrue(cancelled.isNotEmpty())
        assertTrue(cancelled.all { it.low == null && it.at != null })
    }

    private fun sLooksLikeOutlook(value: String) =
        value in GoalOutlook.entries.map { it.name }

    private fun activities(count: Int) = List(count) { index ->
        val at = now - (index + 1) * day
        Activity(
            "synth-$index",
            if (index % 2 == 0) "run" else "strength",
            at,
            "Europe/Paris",
            1_800,
            if (index % 2 == 0) 5_000.0 else null,
            sources = listOf(Source(if (index % 5 == 0) Origin.IMPORTED else Origin.MANUAL, "synthétique", at = at)),
        )
    }
}
