package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Jeux synthétiques du modèle de soi. Aucune donnée réelle. L'instant est injecté.
 */
class SelfModelTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val now = at("2026-11-04", "09:00")
    private val day = 86_400_000L

    @Test fun debutantUneSerieNeFaitPasUneHabitude() {
        val journal = journal(listOf(squat("s1", "2026-11-02", 60.0)))
        val report = SelfModel.read(pack, journal, now)
        val series = report.findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EvidenceStatus.HYPOTHESE, series.status)
        assertEquals(RepetitionLevel.ISOLATED, series.sample.repetition)
        assertEquals(60.0, series.values.first { it.code == "first" }.amount)
        assertTrue(series.whyFr.contains("isolée"))
        assertTrue(series.whyFr.contains("pas une cause"))
        val long = SelfModel.longReview(pack, journal, now, now - 400 * day, now)
        assertTrue(long.refused)
        assertEquals(EvidenceStatus.INSUFFISANT, long.findings.single().status)
        assertTrue(long.whyFr.contains("Refus de conclure"))
        val brief = SelfModel.debrief(pack, journal, now, "s1")
        assertTrue(brief.cautious)
        assertFalse(brief.scheduled)
        assertTrue(brief.findings.single().whyFr.contains("isolée"))
    }

    @Test fun plusieursAnneesDeSquatComparableSontUnConstat() {
        val count = 16
        val activities = (0 until count).map { index ->
            squat("sq-$index", LocalDate.parse("2026-11-02").minusDays((count - 1L - index) * 60L).toString(), 50.0 + index * 2)
        }
        val report = SelfModel.read(pack, journal(activities), now)
        val series = report.findings.single { it.method == "STRENGTH_SERIES" && it.subject.contains("back_squat") }
        assertEquals(EvidenceStatus.CONSTAT, series.status)
        assertEquals(50.0, series.values.first { it.code == "first" }.amount)
        assertEquals(80.0, series.values.first { it.code == "last" }.amount)
        assertEquals(16.0, series.values.first { it.code == "count" }.amount)
        assertEquals(CoherenceLevel.COHERENT, series.sample.coherence)
        assertTrue(series.limits.contains("E1RM_NOT_PUBLISHED"))
        assertFalse(series.whyFr.contains("VO2"))
        val long = SelfModel.longReview(pack, journal(activities), now, at("2024-01-01", "00:00"), now)
        assertFalse(long.refused)
        assertTrue(long.findings.any { it.id == series.id })
    }

    @Test fun machineEtBarreNeSontPasLesMemesKilos() {
        val activities = listOf(
            squat("bar", "2026-11-02", 80.0),
            press("machine", "2026-11-02", 100.0),
        )
        val report = SelfModel.read(pack, journal(activities), now)
        val subjects = report.findings.filter { it.method == "STRENGTH_SERIES" }.map { it.subject }
        assertEquals(2, subjects.size)
        assertTrue(subjects.any { it.contains("MACHINE") })
        assertTrue(subjects.any { it.contains("BAR_TOTAL") })
        assertTrue(report.findings.filter { it.method == "STRENGTH_SERIES" }.all { it.whyFr.contains("pas les mêmes kilos") })
        assertTrue(report.findings.none { finding ->
            val kilos = finding.values.mapNotNull { it.amount }
            80.0 in kilos && 100.0 in kilos
        })
    }

    @Test fun serieContradictoireResteUneHypothese() {
        val loads = listOf(80.0, 50.0, 90.0, 40.0)
        val activities = loads.mapIndexed { index, kg -> squat("c-$index", LocalDate.parse("2026-11-02").minusDays((loads.lastIndex - index) * 10L).toString(), kg) }
        val series = SelfModel.read(pack, journal(activities), now).findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EvidenceStatus.HYPOTHESE, series.status)
        assertEquals(CoherenceLevel.CONTRADICTORY, series.sample.coherence)
        assertTrue(series.limits.contains("CONTRADICTORY_SERIES"))
    }

    @Test fun courseRecuperationNestPasUnTestEtLeTerrainLimite() {
        val easy = (0 until 4).map { index ->
            run("easy-$index", LocalDate.parse("2026-11-02").minusDays((3 - index) * 10L).toString(), 5_000.0, 1_500L - index * 20)
        }
        val recovery = run("recup", "2026-10-20", 5_000.0, 1_800L).copy(context = "recovery")
        val tests = (0 until 4).map { index ->
            fiveK("t-$index", LocalDate.parse("2026-11-02").minusDays((3 - index) * 10L).toString(), 1_500.0 - index * 20)
        }
        val report = SelfModel.read(pack, journal(easy + recovery, tests = tests), now)
        val outing = report.findings.single { it.method == "RUN_SERIES" && it.subject.startsWith("run:outing") }
        assertEquals(EvidenceStatus.TENDANCE_CONDITIONNELLE, outing.status)
        assertTrue(outing.limits.contains("TERRAIN_UNKNOWN"))
        val test = report.findings.single { it.method == "RUN_SERIES" && it.subject == "run:test:run_5k" }
        assertEquals(EvidenceStatus.CONSTAT, test.status)
        assertEquals(300.0, test.values.first { it.code == "first" }.amount)
        assertEquals(288.0, test.values.first { it.code == "last" }.amount)
        val excluded = report.findings.single { it.method == "RUN_EXCLUDED" }
        assertTrue(excluded.limits.contains("RECOVERY_NOT_A_TEST"))
        assertFalse(outing.sources.any { it.id == "recup" })
    }

    @Test fun distanceAbsenteNeDevientPasZero() {
        val activity = run("sans-distance", "2026-11-02", null, 1_800L)
        val report = SelfModel.read(pack, journal(listOf(activity)), now)
        assertTrue(report.inventory.missing.any { it.code == "DISTANCE_ABSENT" && it.count == 1 })
        assertTrue(report.findings.flatMap { it.values }.none { it.code == "pace_s_per_km" && it.amount == 0.0 })
        assertTrue(report.findings.flatMap { it.values }.none { it.code == "distance_m" && it.amount == 0.0 })
        val brief = SelfModel.debrief(pack, journal(listOf(activity)), now, "sans-distance")
        val pace = brief.findings.single().values.first { it.code == "pace_s_per_km" }
        assertNull(pace.amount)
        assertTrue(brief.findings.single().limits.contains("PACE_NOT_COMPUTABLE"))
    }

    @Test fun frequenceDitLesInterruptionsSansJugement() {
        val dates = listOf("2024-01-08", "2024-01-10", "2024-03-20", "2024-06-01", "2025-01-06", "2026-11-02")
        val sports = listOf("run", "strength", "swim", "bike", "run", "swim")
        val activities = dates.zip(sports).mapIndexed { index, (date, sport) ->
            Activity(id = "f-$index", sport = sport, at = at(date, "18:00"), zone = "Europe/Paris", duration = 1_800, sources = manual(index.toString()))
        }
        val report = SelfModel.read(pack, journal(activities), now)
        val frequency = report.findings.single { it.method == "FREQUENCY" }
        assertTrue(frequency.values.first { it.code == "interruptions" }.amount!! >= 1.0)
        assertEquals(listOf("bike", "run", "strength", "swim"), frequency.values.filter { it.code == "family" }.mapNotNull { it.eventId }.sorted())
        val text = frequency.whyFr.lowercase()
        assertFalse(text.contains("paresse"))
        assertFalse(text.contains("échec"))
        assertFalse(text.contains("tu devrais"))
        assertTrue(frequency.limits.contains("JOURNAL_SILENCE_IS_NOT_INACTIVITY"))
    }

    @Test fun objectifsConcurrentsExposentLaPhaseSansPromesse() {
        val goalRun = Goal("course", "Course synthétique", "run", "run", null, "qualité", 1.5, now + 120 * day, GoalStatus.ACTIVE, now, now)
        val goalLegs = Goal("jambes", "Jambes synthétiques", "legs", "legs", null, "qualité", 1.0, now + 40 * day, GoalStatus.ACTIVE, now, now)
        val grip = Goal("prise", "Préhension", "grip", "grip", null, "qualité", 1.0, null, GoalStatus.ACTIVE, now, now)
        val report = SelfModel.read(pack, journal(listOf(run("r", "2026-11-02", 5_000.0, 1_500), squat("s", "2026-11-01", 60.0)), goals = listOf(goalRun, goalLegs, grip)), now)
        assertTrue(report.contracts.regions.isNotEmpty())
        val arbitration = report.findings.single { it.method == "GOAL_ARBITRATION" && it.subject.contains("course") && it.subject.contains("jambes") }
        assertEquals("CoachPeriodization", arbitration.engine)
        assertFalse(arbitration.whyFr.contains("garanti"))
        val gripFinding = report.findings.single { it.subject == "goal:prise" }
        assertEquals(EvidenceStatus.INSUFFISANT, gripFinding.status)
        assertTrue(gripFinding.limits.contains("LITTLE_EXPOSURE"))
        assertTrue(report.contracts.regions.all { it.physiologicalMeasurement == null })
        assertTrue(report.proposals.all { !it.executes && it.confirmation == "P4_REQUIRED" && it.authority == "Codex-P4" })
        assertFalse(report.writes)
        assertFalse(report.persisted)
    }

    @Test fun correctionRetroactiveRetireLaTendance() {
        val full = (0 until 6).map { index -> squat("sq-$index", LocalDate.parse("2026-11-02").minusDays((5 - index) * 14L).toString(), 60.0 + index * 5) }
        val before = journal(full)
        val after = journal(full.takeLast(1))
        val revision = SelfModel.revise(pack, before, after, now)
        assertTrue(revision.disappeared.containsAll(listOf("sq-0", "sq-1", "sq-2", "sq-3", "sq-4")))
        assertTrue(revision.unsupportedTrends.isNotEmpty())
        assertTrue(revision.recalculate.contains("STRENGTH_SERIES"))
        val third = journal(emptyList())
        val chain = SelfModel.chain(pack, listOf(before, after, third), now)
        assertEquals(2, chain.size)
        assertTrue(chain[1].disappeared.contains("sq-5"))
        val kept = SelfModel.read(pack, after, now).findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EvidenceStatus.HYPOTHESE, kept.status)
    }

    @Test fun importEtSaisieManuelleDuMemeEntrainementNeComptentPasDeuxFois() {
        val imported = squat("imp", "2026-11-02", 80.0).copy(sources = listOf(Source(Origin.IMPORTED, "fichier", "rec-1", at("2026-11-02", "18:00"), SourceDataDomain.USER_FILE)))
        val manual = squat("man", "2026-11-02", 80.0).copy(sources = listOf(Source(Origin.MANUAL, "fichier", "rec-1", at("2026-11-02", "18:00"), SourceDataDomain.USER_FILE)))
        val neighborManual = squat("autre", "2026-11-03", 70.0)
        val report = SelfModel.read(pack, journal(listOf(imported, manual, neighborManual)), now)
        assertEquals(1, report.duplicates.size)
        assertEquals("SAME_SOURCE", report.duplicates.single().rule)
        assertEquals("man", report.duplicates.single().keptId)
        assertEquals(listOf("imp"), report.duplicates.single().droppedIds)
        val series = report.findings.single { it.method == "STRENGTH_SERIES" && it.subject.contains("BAR_TOTAL") }
        assertEquals(2.0, series.values.first { it.code == "count" }.amount)
        assertFalse(series.sources.any { it.id.startsWith("set-imp") })
    }

    @Test fun semaineCivileSuitLeFuseauDeclare() {
        val instant = at("2026-11-02", "00:30")
        val activity = run("minuit", "2026-11-02", 3_000.0, 900).copy(at = instant)
        val parisWeek = SelfModel.week(pack, journal(listOf(activity), zone = "Europe/Paris"), instant)
        val yorkWeek = SelfModel.week(pack, journal(listOf(activity), zone = "America/New_York"), instant)
        assertEquals("2026-11-02", parisWeek.civilFrom)
        assertEquals("2026-10-26", yorkWeek.civilFrom)
        val autumn = at("2026-10-23", "12:00")
        val week = SelfModel.week(pack, journal(emptyList(), zone = "Europe/Paris"), autumn)
        assertEquals("2026-10-19", week.civilFrom)
        assertNotEquals(7 * day, week.periodUntil - week.periodFrom)
        val course = SportEngagement("cours", "Course club", "run", SportEngagement.Recurrence.RECURRENT, dayIso = 1, startMinute = 18 * 60, minutes = 60, zoneId = "Europe/Paris")
        val done = run("fait", "2026-11-02", 5_000.0, 1_800).copy(at = at("2026-11-02", "18:00"))
        val respected = SelfModel.week(pack, journal(listOf(done), engagements = listOf(course)), now)
        assertTrue(respected.findings.first().values.any { it.code == "engagement" && it.unit == "RESPECTED" && it.eventId == "cours" })
    }

    @Test fun santeHorsFenetreNestPasLueEtNeFuitPas() {
        val secretAt = now - day
        val outsideAt = now - 100 * day
        val health = Observation("poids", "weight", 81.25, "kg", secretAt, "Europe/Paris", Source(Origin.MEASURED, "synth", null, secretAt, SourceDataDomain.HEALTH))
        val outside = Observation("hors", "weight", 66.66, "kg", outsideAt, "Europe/Paris", Source(Origin.MEASURED, "synth", null, outsideAt, SourceDataDomain.HEALTH))
        val hidden = run("secret-act", "2026-11-03", 424242.0, 99).copy(
            sources = listOf(Source(Origin.IMPORTED, "synth", "secret-row", secretAt, SourceDataDomain.HEALTH)),
            notes = "SECRET-SANTE-NOTE",
        )
        val pain = Pain("douleur", "genou", "droite", null, now - 2 * day, "course", setOf("no_run"), note = "SECRET-DOULEUR", medicalAdvice = "SECRET-MEDICAL")
        val closed = journal(listOf(hidden, squat("visible", "2026-11-02", 60.0)), observations = listOf(health, outside), pain = listOf(pain))
        val denied = SelfModel.read(pack, closed, now)
        assertFalse(denied.toString().contains("81.25"))
        assertFalse(denied.toString().contains("66.66"))
        assertFalse(denied.toString().contains("SECRET-SANTE-NOTE"))
        assertFalse(denied.toString().contains("SECRET-DOULEUR"))
        assertFalse(denied.toString().contains("SECRET-MEDICAL"))
        assertFalse(denied.toString().contains("424242"))
        assertTrue(denied.withheldHealth >= 3)
        assertEquals("SECRET-SANTE-NOTE", hidden.notes)
        assertEquals("SECRET-DOULEUR", pain.note)
        val opened = closed.copy(health = HealthReadGrant.window(now - 2 * day, now))
        val allowed = SelfModel.read(pack, opened, now)
        assertTrue(allowed.toString().contains("81.25"))
        assertFalse(allowed.toString().contains("66.66"))
        val revoked = opened.copy(input = opened.input.copy(settings = opened.input.settings.copy(assistantHealthAccess = false)))
        val blocked = SelfModel.read(pack, revoked, now)
        assertFalse(blocked.toString().contains("81.25"))
        val changedValue = closed.copy(observations = listOf(health.copy(value = 82.5), outside))
        assertEquals(SelfModel.read(pack, closed, now).findings, SelfModel.read(pack, changedValue, now).findings)
    }

    @Test fun memesEntreesMemeInstantMemeResultatEtSansMutation() {
        val activities = mutableListOf(squat("a", "2026-11-02", 70.0), run("b", "2026-10-02", 5_000.0, 1_600))
        val original = activities.toList()
        val journal = journal(activities)
        val first = SelfModel.read(pack, journal, now)
        val second = SelfModel.read(pack, journal, now)
        assertEquals(first, second)
        assertEquals(original, activities)
        assertSame(activities, journal.input.activities)
        val shuffled = journal(activities.reversed())
        assertEquals(first.findings, SelfModel.read(pack, shuffled, now).findings)
    }

    @Test fun quatreMilleActivitesRestentDeterministes() {
        val activities = (0 until 4_000).map { index ->
            val date = LocalDate.parse("2022-01-01").plusDays(index.toLong() % 1_400)
            val zone = if (index % 2 == 0) "Europe/Paris" else "America/New_York"
            val sport = listOf("run", "strength", "swim", "bike")[index % 4]
            val distance = if (sport == "run" && index % 17 != 0) 5_000.0 else null
            Activity(
                id = "n-$index", sport = sport, at = ZonedDateTime.of(date, LocalTime.of(18, 0), ZoneId.of(zone)).toInstant().toEpochMilli(),
                zone = zone, duration = 1_800, distanceM = distance,
                sources = listOf(Source(if (index % 5 == 0) Origin.IMPORTED else Origin.MANUAL, "synthétique", "row-$index", 0, SourceDataDomain.USER_FILE)),
            )
        }
        val journal = journal(activities)
        System.gc()
        val before = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        val started = System.nanoTime()
        val first = SelfModel.read(pack, journal, now)
        val elapsed = (System.nanoTime() - started) / 1_000_000
        System.gc()
        val after = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        println("P8a perf activites=4000 ms=$elapsed memoireDeltaOctets=${after - before}")
        val second = SelfModel.read(pack, journal, now)
        assertEquals(first, second)
        assertEquals(4_000, first.inventory.usable.first { it.kind == "activities_observed" }.count)
        assertTrue(elapsed >= 0)
    }

    private fun journal(
        activities: List<Activity>,
        goals: List<Goal> = emptyList(),
        tests: List<TestResult> = emptyList(),
        observations: List<Observation> = emptyList(),
        pain: List<Pain> = emptyList(),
        engagements: List<SportEngagement> = emptyList(),
        zone: String? = "Europe/Paris",
        health: HealthReadGrant = HealthReadGrant.absent(),
    ) = SelfJournal(
        Input(activities, goals, pain, emptyList(), Settings(timeZoneId = zone, easyPace = 390, coachMaxMinutes = 60)),
        observations, tests, emptyList(), engagements, health,
    )

    private fun manual(id: String) = listOf(Source(Origin.MANUAL, "synthétique", id, 0, SourceDataDomain.USER_FILE))

    private fun squat(id: String, date: String, kg: Double) = Activity(
        id = id, sport = "strength", at = at(date, "18:00"), zone = "Europe/Paris", duration = 3_600, sources = manual(id),
        sets = listOf(SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, at(date, "18:10"), Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 5, techniqueOk = true)),
    )

    private fun press(id: String, date: String, kg: Double) = Activity(
        id = id, sport = "strength", at = at(date, "19:00"), zone = "Europe/Paris", duration = 2_400, sources = manual(id),
        sets = listOf(SetResult("set-$id", "st", "leg_press", Block.MAIN, 1, at(date, "19:10"), Load(LoadKind.MACHINE, kg), reps = 8, techniqueOk = true)),
    )

    private fun run(id: String, date: String, distance: Double?, seconds: Long) = Activity(
        id = id, sport = "run", at = at(date, "07:30"), zone = "Europe/Paris", duration = seconds, distanceM = distance, sources = manual(id),
    )

    private fun fiveK(id: String, date: String, seconds: Double) = TestResult(
        id = id, protocol = "run_5k", value = seconds, at = at(date, "09:00"), warmupDone = true, respected = true,
        conditions = BenchmarkConditions("parcours synthétique", warmupDose = 1, course = BenchmarkCourse("piste", true, true, 360, 390)),
        distanceM = 5_000.0, seconds = seconds,
    )

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()
}
