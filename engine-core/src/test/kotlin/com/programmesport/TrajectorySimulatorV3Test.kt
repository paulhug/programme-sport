package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
 * Troisième génération. Profils synthétiques. L'instant est injecté. Aucune écriture.
 */
class TrajectorySimulatorV3Test {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val now = at("2026-11-02", "09:00")

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()

    private fun marathon(deadline: Long, instant: Long = now, id: String = "marathon") =
        RunningGoals.timedGoal(pack, RunningGoalRequest(42_000.0, null, deadline), instant, id, 1.5)
            .copy(name = "Marathon de synthèse")

    private fun goal(id: String, name: String, quality: String, deadline: Long, priority: Double = 1.0, instant: Long = now) = Goal(
        id, name, quality, quality, null, "qualité", priority, deadline, GoalStatus.ACTIVE, instant, instant,
    )

    private fun settings(
        weekly: Map<Int, Int>? = null,
        zone: String? = "Europe/Paris",
        windows: List<String> = listOf("15:00", "23:00"),
    ) = Settings(
        easyPace = 390, coachMaxMinutes = 60, windows = windows,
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

    private fun countWeekdays(start: LocalDate, days: Int, weekdays: Set<Int>): Int {
        var count = 0
        var cursor = start
        val end = start.plusDays(days.toLong())
        while (cursor.isBefore(end)) {
            if (cursor.dayOfWeek.value in weekdays) count += 1
            cursor = cursor.plusDays(1)
        }
        return count
    }

    @Test
    fun plusieursMoisDistinguentEngagementsOccurrencesEtZoneInconnue() {
        val world = facts(listOf(marathon(now + 200 * day)), fourRuns())
        val report = simulate(world, emptyList(), horizon = 400)
        val arm = report.baseline
        val reading = arm.horizonReading
        assertEquals(CalendarReading.COMMITMENTS_ONLY, arm.calendar)
        assertTrue(arm.planning!!.proposals.isEmpty())
        assertEquals(400, reading.requestedDays)
        assertEquals(400, reading.calculableDays)
        assertEquals(4, reading.recordedEngagements.size)
        val expected = countWeekdays(LocalDate.of(2026, 11, 2), 400, setOf(1, 3, 5, 7))
        assertEquals(expected, reading.occurrences.size)
        assertTrue(reading.occurrences.all { it.hour == 18 && it.minute == 0 && it.elapsedMinutes == 60 && !it.cancelled })
        assertTrue(reading.unavailability.isEmpty())
        assertTrue(reading.undatedProposals.isNotEmpty())
        assertTrue(reading.occurrences.none { row -> reading.undatedProposals.any { it.planId == row.engagementId } })
        assertEquals(listOf(UnknownBandCode.COMPLEMENTARY_NOT_CALCULATED), reading.unknown.map { it.code })
        assertEquals("2027-12-07", reading.unknown.single().untilDay)
        assertTrue(reading.deadlines.single().insideCalculable)
        assertEquals(report, simulate(world, emptyList(), horizon = 400))
    }

    @Test
    fun auDelaDe1096JoursLePrefixeResteCalculableEtLaSuiteInconnue() {
        val far = marathon(now + 1500 * day)
        val world = facts(listOf(far), fourRuns())
        val report = simulate(world, emptyList(), horizon = 2000)
        val arm = report.baseline
        assertEquals(CalendarReading.NOT_A_CALENDAR, arm.calendar)
        assertNull(arm.planning)
        val reading = arm.horizonReading
        assertEquals(1096, reading.calculableDays)
        assertEquals(2000, reading.requestedDays)
        val expected = countWeekdays(LocalDate.of(2026, 11, 2), 1096, setOf(1, 3, 5, 7))
        assertEquals(expected, reading.occurrences.size)
        assertTrue(reading.occurrences.none { it.day >= LocalDate.of(2026, 11, 2).plusDays(1096).toString() })
        assertTrue(reading.unknown.any { it.code == UnknownBandCode.BEYOND_CALCULABLE_HORIZON })
        assertTrue(reading.unknown.any { it.code == UnknownBandCode.COMPLEMENTARY_NOT_CALCULATED })
        assertTrue(reading.undatedProposals.isNotEmpty())
        assertFalse(reading.deadlines.single().insideCalculable)
        assertTrue(arm.calendarReason.contains("1096"))
        assertTrue(arm.calendarReason.contains("inconnue"))
    }

    @Test
    fun semainesCivilesChangementDHeureFinDeMoisFinDAnneeFuseauEtIndisponibilite() {
        val autumnNow = at("2026-10-23", "09:00")
        val autumn = facts(
            listOf(marathon(at("2026-11-20", "18:00"), autumnNow)),
            listOf(course("run-dim", DayOfWeek.SUNDAY)),
        )
        val autumnReport = simulate(autumn, emptyList(), horizon = 16, instant = autumnNow)
        val sundays = autumnReport.baseline.horizonReading.occurrences.filter { it.engagementId == "run-dim" }
        assertEquals(listOf("2026-10-25", "2026-11-01"), sundays.map { it.day })
        sundays.forEach { row ->
            assertEquals(18, row.hour)
            assertEquals(0, row.minute)
            assertEquals(60, row.elapsedMinutes)
            assertEquals(row.at + 60 * 60_000L, row.at + row.elapsedMinutes * 60_000L)
            val utc = Instant.ofEpochMilli(row.at).atZone(ZoneOffset.UTC)
            assertEquals(17, utc.hour)
            assertEquals(DayOfWeek.SUNDAY, utc.dayOfWeek)
        }

        val january = at("2026-01-30", "09:00")
        val month = simulate(
            facts(listOf(marathon(at("2026-03-01", "18:00"), january)), listOf(course("run-ven", DayOfWeek.FRIDAY))),
            emptyList(), horizon = 10, instant = january,
        )
        assertEquals(listOf("2026-01-30", "2026-02-06"), month.baseline.horizonReading.occurrences.map { it.day })
        assertTrue(month.baseline.horizonReading.occurrences.all { it.hour == 18 && it.zoneId == "Europe/Paris" })

        val december = at("2026-12-28", "09:00")
        val year = simulate(
            facts(listOf(marathon(at("2027-02-01", "18:00"), december)), listOf(course("run-lun", DayOfWeek.MONDAY))),
            emptyList(), horizon = 14, instant = december,
        )
        assertEquals(listOf("2026-12-28", "2027-01-04"), year.baseline.horizonReading.occurrences.map { it.day })
        assertTrue(year.baseline.horizonReading.occurrences.all { it.hour == 18 })

        val midnight = at("2026-11-02", "00:30")
        val deadline = at("2026-11-02", "22:00")
        val zonedWorld = facts(
            listOf(marathon(deadline, midnight)),
            listOf(course("run-minuit", DayOfWeek.MONDAY, minute = 30)),
        )
        val before = simulate(zonedWorld, emptyList(), instant = midnight)
        val after = simulate(zonedWorld, listOf(DeclareZoneHypothesis("fuseau", "New York", "America/New_York")), instant = midnight)
        val beforeRow = before.baseline.horizonReading.occurrences.single()
        val afterRow = after.arms.single().horizonReading.occurrences.single()
        assertEquals(beforeRow.at, afterRow.at)
        assertEquals("2026-11-02", beforeRow.day)
        assertEquals(0, beforeRow.hour)
        assertEquals(30, beforeRow.minute)
        assertEquals("Europe/Paris", afterRow.zoneId)
        assertEquals(LocalDate.of(2026, 11, 1), Instant.ofEpochMilli(afterRow.at).atZone(ZoneOffset.UTC).toLocalDate())
        assertEquals(0L, before.baseline.goals.single().daysToDeadline)
        assertEquals(CoachPhase.EVENT_DAY, before.baseline.trajectory!!.periodization.single().phase)
        assertEquals(1L, after.arms.single().goals.single().daysToDeadline)
        assertEquals(CoachPhase.FRESHNESS, after.arms.single().trajectory!!.periodization.single().phase)
        assertEquals("America/New_York", after.arms.single().horizonReading.planningZoneId)
        assertEquals(deadline, zonedWorld.input.goals.single().deadline)
        assertEquals("Europe/Paris", zonedWorld.engagements.single().zoneId)

        val away = simulate(
            autumn,
            listOf(TravelWeekHypothesis("voyage", "Semaine d'automne", autumnNow, 7)),
            horizon = 16,
            instant = autumnNow,
        ).arms.single()
        val awaySunday = away.horizonReading.occurrences.filter { it.engagementId == "run-dim" }
        assertTrue(awaySunday.any { it.day == "2026-10-25" && it.cancelled })
        assertTrue(awaySunday.any { it.day == "2026-11-01" && !it.cancelled && it.hour == 18 })
        assertTrue(away.horizonReading.unavailability.isNotEmpty())
        assertTrue(away.horizonReading.unavailability.all { it.sport == "unavailable" })
        assertEquals(DayOfWeek.MONDAY.value, StructuredAvailability.dayOfWeek(midnight, paris))
        assertEquals(DayOfWeek.SUNDAY.value, StructuredAvailability.dayOfWeek(midnight))
        assertTrue(TrajectoryCalendarPaths.historicalDefault.any { it.contains("filterByToday") })
        assertTrue(TrajectoryCalendarPaths.declaredZone.any { it.contains("DeclareZoneHypothesis") })
    }

    @Test
    fun contraintesCombineesNeSeffacentPasEtLesCausesRestentTypees() {
        val deadline = now + 120 * day
        val activities = listOf(
            activity("fait-1", now - 3 * day, "Europe/Paris", Origin.MANUAL),
            activity("fait-2", now - 40 * day, "America/New_York", Origin.IMPORTED),
            activity("fait-3", now - 200 * day, "Europe/Paris", Origin.MANUAL),
        )
        val weekly = mapOf(1 to 60, 3 to 60, 5 to 60, 7 to 60)
        val world = facts(
            listOf(
                marathon(deadline),
                goal("force", "Force relative", "strength", deadline),
                goal("prehension", "Préhension", "grip", deadline),
            ),
            fourRuns() + SportEngagement(
                "judo", "Judo club", "judo", SportEngagement.Recurrence.RECURRENT,
                dayIso = DayOfWeek.THURSDAY.value, startMinute = 19 * 60, minutes = 90, zoneId = "Europe/Paris",
            ),
            settings(weekly = weekly),
            activities,
        )
        val bundle = BundleHypothesis("combine", "Contraintes combinées", listOf(
            ReplaceWeeklyMinutesHypothesis("budget", "Lundi court", mapOf(1 to 10, 3 to 60, 5 to 60, 7 to 60)),
            TemporaryRestrictionHypothesis("genou", "Genou", "genou", "droite", setOf("no_run"), 14),
            WithoutEquipmentHypothesis("materiel", "Sans matériel"),
            ShiftDeadlineHypothesis("proche", "Échéance rapprochée", "marathon", -102),
            AddRecurringEngagementHypothesis(
                "nage", "Natation",
                SportEngagement("swim", "Natation club", "swim", SportEngagement.Recurrence.RECURRENT, dayIso = DayOfWeek.TUESDAY.value, startMinute = 16 * 60, minutes = 45, zoneId = "Europe/Paris"),
            ),
        ))
        val report = simulate(world, listOf(bundle))
        val arm = report.arms.single()
        assertTrue(arm.accepted)
        assertEquals(deadline, world.input.goals.first().deadline)
        assertTrue(world.input.pain.isEmpty())
        assertFalse(world.withoutEquipment)
        assertEquals(weekly, world.input.settings.weeklyMinutes)
        assertEquals(5, world.engagements.size)
        assertEquals(activities, world.input.activities)
        assertEquals(120L, report.baseline.goals.first { it.goalId == "marathon" }.daysToDeadline)
        assertEquals("DEVELOPMENT", report.baseline.goals.first { it.goalId == "marathon" }.phase)
        assertEquals(18L, arm.goals.first { it.goalId == "marathon" }.daysToDeadline)
        assertEquals("SPECIFIC", arm.goals.first { it.goalId == "marathon" }.phase)
        assertEquals(240, report.baseline.declaredMinutesSum)
        assertEquals(190, arm.declaredMinutesSum)
        assertEquals(330, report.baseline.horizonCommittedMinutes)
        assertEquals(375, arm.horizonCommittedMinutes)
        assertTrue(arm.horizonReading.recordedEngagements.any { it.id == "swim" })
        assertTrue(arm.horizonReading.recordedEngagements.any { it.id == "run-lun" })
        assertTrue(arm.constraints.any { it.code.contains("RESTRICTION") || it.text.contains("no_run") || it.text.contains("Restriction") })
        assertTrue(arm.trajectory!!.notices.any { it.contains("sans matériel") })
        assertTrue(arm.trajectory.arbitrations.size >= 3)
        assertTrue(arm.horizonReading.undatedProposals.none { it.planId.startsWith("custom-running") })
        val cause = report.causes.single()
        assertEquals(
            listOf(
                CauseCode.REDUCED_AVAILABILITY, CauseCode.SPORT_RESTRICTION, CauseCode.EQUIPMENT_UNAVAILABLE,
                CauseCode.CLOSER_DEADLINE, CauseCode.ADDED_ENGAGEMENT,
            ),
            cause.declared,
        )
        assertEquals(CauseCode.CLOSER_DEADLINE, cause.effects.single { it.subject == "echeance" && "marathon" in it.references }.code)
        assertEquals(CauseCode.REDUCED_AVAILABILITY, cause.effects.single { it.subject == "budget-declare" }.code)
        assertEquals(CauseCode.ADDED_ENGAGEMENT, cause.effects.single { it.subject == "engagements" }.code)
        assertEquals(CauseCode.INDETERMINATE, cause.effects.single { it.subject == "propositions-conditionnelles" }.code)
        assertTrue(cause.unchanged.any { it.code == CauseCode.REALIZED_ACTIVITY })
        assertTrue(cause.effects.none { it.textFr.contains("VO2") || it.textFr.contains("ml/kg") })

        val refused = simulate(world, listOf(BundleHypothesis("partiel", "Refus", listOf(
            ShiftDeadlineHypothesis("proche", "Échéance", "marathon", -20),
            SuspendEngagementHypothesis("manque", "Inconnu", "absent"),
        )))).arms.single()
        assertFalse(refused.accepted)
        assertNull(refused.trajectory)
        assertTrue(refused.refusal!!.contains("introuvable"))
        assertEquals(deadline, world.input.goals.first().deadline)
        assertEquals(5, world.engagements.size)
    }

    @Test
    fun adoptionDistingueUneSourceNonLueEtNautorisePasLAncienResultat() {
        val activity = activity("fait", now - day, "Europe/Paris", Origin.MANUAL)
        val world = facts(listOf(marathon(now + 112 * day)), fourRuns(), activities = listOf(activity))
        val request = SimulationRequest(world, listOf(SuspendEngagementHypothesis("moins", "Dimanche", "run-dim")), now, 7)
        val report = TrajectorySimulator.simulate(pack, request)
        val card = TrajectoryAdoption.card(request, report, "moins")
        assertFalse(card.persisted)
        assertNull(card.refusalReason)
        assertTrue(card.sources.any { it.source == FactSource.ACTIVITY_NOTES && !it.readByEngine })
        assertTrue(card.sources.any { it.source == FactSource.GOALS && it.readByEngine })
        val same = TrajectoryAdoption.verify(card, world, now, 7)
        assertTrue(same.matches)
        val noted = world.copy(input = world.input.copy(activities = listOf(activity.copy(notes = "marge personnelle"))))
        val irrelevant = TrajectoryAdoption.verify(card, noted, now, 7)
        assertFalse(irrelevant.matches)
        assertEquals(listOf(FactSource.ACTIVITY_NOTES), irrelevant.irrelevantChanges)
        assertTrue(irrelevant.relevantChanges.isEmpty())
        assertTrue(irrelevant.reason.contains("recalcul"))
        assertTrue(irrelevant.reason.contains("pas une autorisation"))
        val moved = world.copy(input = world.input.copy(goals = world.input.goals.map { it.copy(deadline = now + 10 * day) }))
        val relevant = TrajectoryAdoption.verify(card, moved, now, 7)
        assertFalse(relevant.matches)
        assertEquals(listOf(FactSource.GOALS), relevant.relevantChanges)
        assertEquals(now + 112 * day, world.input.goals.single().deadline)
        assertNull(world.input.activities.single().notes)
    }

    @Test
    fun dixMilleActivitesSurPlusieursAnneesRestentDeterministes() {
        val dates = mutableListOf<Long>()
        var cursor = now - day
        while (dates.size < 10_000) {
            val local = Instant.ofEpochMilli(cursor).atZone(paris).toLocalDate()
            val gap = !local.isBefore(LocalDate.of(2024, 6, 1)) && local.isBefore(LocalDate.of(2024, 8, 1))
            if (!gap) dates += cursor
            cursor -= day
        }
        val activities = dates.mapIndexed { index, at ->
            activity(
                "synth-$index", at,
                if (index % 2 == 0) "Europe/Paris" else "America/New_York",
                if (index % 3 == 0) Origin.IMPORTED else Origin.MANUAL,
            )
        }
        val world = facts(
            listOf(marathon(now + 200 * day), goal("force", "Force relative", "strength", now + 80 * day)),
            fourRuns(),
            activities = activities,
        )
        val hypotheses = listOf(
            UnchangedHypothesis("vide", "Inchangée"),
            ShiftDeadlineHypothesis("proche", "Plus tôt", "marathon", -30),
            TemporaryRestrictionHypothesis("genou", "Genou", "genou", "droite", setOf("no_run"), 14),
        )
        val runtime = Runtime.getRuntime()
        System.gc()
        val beforeBytes = runtime.totalMemory() - runtime.freeMemory()
        val started = System.nanoTime()
        val first = simulate(world, hypotheses)
        val elapsedMs = (System.nanoTime() - started) / 1_000_000
        System.gc()
        val afterBytes = runtime.totalMemory() - runtime.freeMemory()
        println("P6v3 perf activites=10000 hypotheses=3 ms=$elapsedMs memoireDeltaOctets=${afterBytes - beforeBytes}")
        assertEquals(first, simulate(world, hypotheses))
        assertEquals(10_000, world.input.activities.size)
        assertTrue(first.arms.all { it.accepted })
        assertTrue(elapsedMs >= 0)
    }

    private fun activity(id: String, at: Long, zone: String, origin: Origin) = Activity(
        id, "run", at, zone, 1_800, 5_000.0,
        sources = listOf(Source(origin, "synthétique", at = at)),
    )
}
