package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P8-C. Mémoire analytique : refus d'horizon, natures épistémiques, cache mémoire,
 * invariants et historiques synthétiques. Les temps sont imprimés, jamais imposés.
 */
class SelfModelCTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val newYork = ZoneId.of("America/New_York")
    private val now = at("2026-11-04", "09:00")
    private val day = 86_400_000L

    @Test fun cacheTracksPackContentsAndSessionRevisionsWithoutChangingTheirIds() {
        val initial=journal(listOf(squat("cache-source","2026-11-02",60.0)))
        val baseline=SelfModel.read(pack,initial,now)
        val changed=pack.copy(qualities=pack.qualities.map {it.copy(name=it.name+" révisée")})
        assertFalse(SelfMemory.key(pack,initial,now)==SelfMemory.key(changed,initial,now))
        assertEquals(SelfModel.readUncached(changed,initial,now),SelfModel.read(changed,initial,now))
        assertNotSame(baseline,SelfModel.read(changed,initial,now))
        val session=Session("same-session",Plan("same-plan","Séance","strength",emptyList()),now,null)
        val before=initial.copy(input=initial.input.copy(sessions=listOf(session)))
        val after=before.copy(input=before.input.copy(sessions=listOf(session.copy(stage=Stage.PAUSED))))
        assertFalse(SelfMemory.key(pack,before,now)==SelfMemory.key(pack,after,now))
    }

    @After fun purge() = SelfMemory.clear()

    @Test fun horizonHorsPlageEstUnRefusType() {
        val journal = journal(listOf(squat("s", "2026-11-02", 60.0)))
        val hypotheses = listOf(UnchangedHypothesis(), PreferredQualityHypothesis("pref", "Qualité jambes", "legs"))
        listOf(0, -1, 1097).forEach { horizon ->
            val refused = SelfModel.compareHypotheses(pack, journal, now, hypotheses, horizon)
            assertEquals(HypothesisRequestRefusal.HORIZON_OUT_OF_RANGE, refused.refusal)
            assertFalse(refused.simulatorCalled)
            assertTrue(refused.acceptedIds.isEmpty())
            assertEquals(listOf("inchangee", "pref"), refused.refusedIds)
            assertEquals(0, refused.comparisonCount)
            assertFalse(refused.executes)
            assertFalse(refused.persisted)
            assertFalse(refused.writes)
            assertEquals("TrajectorySimulator", refused.engine)
            assertTrue(refused.whyFr.contains(horizon.toString()))
            assertTrue(refused.whyFr.contains("1..1096"))
            assertTrue(refused.whyFr.contains("Aucun horizon de repli"))
            assertFalse(refused.whyFr.contains("tu progresses mieux"))
        }
        assertEquals(journal.input.activities, journal.input.activities.toList())
        assertTrue(1096 in SelfLife.HYPOTHESIS_HORIZON_MIN..SelfLife.HYPOTHESIS_HORIZON_MAX)
        assertFalse(1097 in SelfLife.HYPOTHESIS_HORIZON_MIN..SelfLife.HYPOTHESIS_HORIZON_MAX)
    }

    @Test fun horizonLegalAppelleLeSimulateurSansEcrire() {
        val activities = listOf(squat("s", "2026-11-02", 60.0))
        val journal = journal(activities)
        val compared = SelfModel.compareHypotheses(
            pack, journal, now,
            listOf(UnchangedHypothesis(), PreferredQualityHypothesis("pref", "Qualité jambes", "legs")),
            7,
        )
        assertNull(compared.refusal)
        assertTrue(compared.simulatorCalled)
        assertTrue(compared.acceptedIds.contains("inchangee"))
        assertFalse(compared.executes)
        assertFalse(compared.persisted)
        assertFalse(compared.writes)
        assertSame(activities, journal.input.activities)
    }

    @Test fun chaqueValeurEtChaqueConstatPorteSaNature() {
        val run = run("manque", "2026-11-02", null, 1_800)
        val review = SelfModel.debrief(pack, journal(listOf(run)), now, "manque")
        val session = review.findings.single { it.method == "SESSION_DEBRIEF" }
        assertEquals(EpistemicNature.MEASUREMENT, session.nature)
        val pace = session.values.single { it.code == "pace_s_per_km" }
        assertNull(pace.amount)
        assertEquals(EpistemicNature.MEASUREMENT, pace.nature)
        assertTrue(session.values.none { it.amount == 0.0 })
        assertTrue(session.values.none { it.nature == EpistemicNature.ESTIMATION })
        val report = SelfModel.read(pack, journal(listOf(squat("s", "2026-11-02", 60.0), run), goals = listOf(goal("course", "run", now + 40 * day))), now)
        assertTrue(report.findings.none { it.nature == EpistemicNature.ESTIMATION })
        assertTrue(report.findings.flatMap { it.values }.none { it.nature == EpistemicNature.ESTIMATION })
        val series = report.findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EpistemicNature.DEDUCTION, series.nature)
        assertEquals(EpistemicNature.MEASUREMENT, series.values.single { it.code == "first" }.nature)
        assertEquals(EpistemicNature.DEDUCTION, series.values.single { it.code == "count" }.nature)
        val constraint = Pain("genou", "genou", "gauche", null, at("2026-10-01", "08:00"), "effort", setOf("no_run"))
        val declared = SelfModel.read(pack, journal(listOf(squat("s2", "2026-11-02", 60.0)), pain = listOf(constraint)), now)
        val restriction = declared.findings.single { it.method == "CONSTRAINT_DECLARED" }
        assertEquals(EpistemicNature.DECLARATION, restriction.nature)
        assertTrue(restriction.values.filter { it.code == "rule" }.all { it.nature == EpistemicNature.DECLARATION })
        assertTrue(declared.contracts.regions.all { it.physiologicalMeasurement == null })
        assertTrue(declared.contracts.fatigue.all { it.physiologicalMeasurement == null })
        assertTrue(declared.contracts.fatigue.none { it.nature == EpistemicNature.ESTIMATION })
        val anatomy = declared.contracts.fatigue.filter { it.engine == "AnatomicalLoad" }
        assertTrue(anatomy.all { it.nature == EpistemicNature.DEDUCTION })
        val painReading = declared.contracts.fatigue.single { it.engine == "journal" }
        assertEquals(EpistemicNature.DECLARATION, painReading.nature)
        assertNull(painReading.softwareIndex)
        assertEquals(listOf("genou"), painReading.declaredRestrictionIds)
    }

    @Test fun invariantsDeCroyance() {
        val isolated = SelfModel.read(pack, journal(listOf(squat("seul", "2026-11-02", 60.0))), now)
        val one = isolated.findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(RepetitionLevel.ISOLATED, one.sample.repetition)
        assertEquals(EvidenceStatus.HYPOTHESE, one.status)
        assertTrue(one.whyFr.contains("isolée"))
        assertTrue(isolated.contracts.preferences.isEmpty())
        assertTrue(isolated.findings.none { it.method == "PREFERENCE_DECLARED" })

        val mondays = listOf("2026-10-05", "2026-10-12", "2026-10-19").map { run("r-$it", it, 5_000.0, 1_500) }
        val habit = SelfModel.read(pack, journal(mondays), now)
        assertEquals(RepetitionLevel.HABIT, habit.findings.single { it.method == "FREQUENCY" }.sample.repetition)
        assertTrue(habit.findings.none { it.method == "PREFERENCE_DECLARED" })
        assertTrue(habit.contracts.preferences.isEmpty())

        val before = (0 until 4).map { squat("c-$it", LocalDate.parse("2026-09-01").plusDays(it * 21L).toString(), 50.0 + it) }
        val contradicted = before.dropLast(1) + squat("c-3", "2026-11-03", 40.0)
        val chronicle = SelfModel.chronicle(pack, listOf(journal(before), journal(contradicted)), now)
        val step = chronicle.transitions.single { it.method == "STRENGTH_SERIES" }
        assertEquals(TransitionKind.CONTRADICTED, step.kind)
        assertTrue(step.explanationFr.isNotBlank())
        assertTrue(step.motivatedBy.isNotEmpty())
        val kept = SelfModel.read(pack, journal(contradicted), now)
        assertEquals(40.0, kept.findings.single { it.method == "STRENGTH_SERIES" }.values.single { it.code == "last" }.amount)
        assertTrue(kept.contracts.contradictions.all { it.kept && it.whyFr.isNotBlank() })

        val removed = journal(before.dropLast(1))
        val afterRemoval = SelfModel.read(pack, removed, now)
        assertTrue(afterRemoval.findings.none { finding -> finding.sources.any { it.id == "c-3" || it.id == "set-c-3" } })

        val gap = SelfModel.read(pack, journal(listOf(run("avant", "2026-01-04", 5_000.0, 1_500), run("apres", "2026-11-02", 5_000.0, 1_480))), now)
        val frequency = gap.findings.single { it.method == "FREQUENCY" }
        assertTrue(frequency.values.single { it.code == "interruptions" }.amount!! >= 1.0)
        assertFalse(frequency.whyFr.lowercase().contains("régression"))
        assertTrue(gap.findings.flatMap { it.values }.none { it.code == "pace_s_per_km" && it.amount == 0.0 })
        assertTrue(frequency.limits.contains("JOURNAL_SILENCE_IS_NOT_INACTIVITY"))

        val five = fiveK("k5", "2026-11-02", 1_500.0)
        val ten = five.copy(id = "k10", protocol = "run_10k", value = 9_999.0, distanceM = 10_000.0, seconds = 9_999.0)
        val protocols = SelfModel.read(pack, journal(emptyList(), tests = listOf(five, ten)), now)
        val short = protocols.findings.single { it.subject == "run:test:run_5k" }
        val long = protocols.findings.single { it.subject == "run:test:run_10k" }
        assertFalse(short.values.any { it.amount == 9_999.0 })
        assertTrue(short.sources.none { it.id == "k10" })
        assertTrue(long.sources.none { it.id == "k5" })

        val secretAt = now - day
        val sleep = Observation("sommeil", "sleep_hours", 7.5, "h", secretAt, "Europe/Paris", Source(Origin.MEASURED, "synth", null, secretAt, SourceDataDomain.HEALTH))
        val closed = journal(listOf(squat("visible", "2026-11-02", 60.0)), observations = listOf(sleep))
        val denied = SelfModel.readUncached(pack, closed, now)
        assertFalse(denied.toString().contains("7.5"))
        assertTrue(denied.findings.none { it.method == "SLEEP_RECORDED" || it.method == "HEALTH_OBSERVATION" })
        val opened = closed.copy(health = HealthReadGrant.window(now - 2 * day, now))
        val allowed = SelfModel.readUncached(pack, opened, now)
        assertEquals(7.5, allowed.findings.single { it.method == "SLEEP_RECORDED" }.values.single().amount)
        val revoked = opened.copy(input = opened.input.copy(settings = opened.input.settings.copy(assistantHealthAccess = false)))
        val hidden = SelfModel.readUncached(pack, revoked, now)
        assertFalse(hidden.toString().contains("7.5"))
        assertTrue(hidden.findings.none { it.method == "SLEEP_RECORDED" })
        val tampered = closed.copy(observations = listOf(sleep.copy(value = 3.25)))
        assertEquals(denied.findings, SelfModel.readUncached(pack, tampered, now).findings)
    }

    @Test fun cacheMemoireInvalideSurLesEntreesCompletes() {
        val base = journal(listOf(squat("s", "2026-11-02", 60.0)))
        SelfMemory.clear()
        val fresh = SelfModel.readUncached(pack, base, now)
        val first = SelfModel.read(pack, base, now)
        val hit = SelfModel.read(pack, base, now)
        assertEquals(fresh, first)
        assertSame(first, hit)
        assertEquals(1, SelfMemory.size())

        val corrected = journal(listOf(squat("s", "2026-11-02", 70.0)))
        val afterCorrection = SelfModel.read(pack, corrected, now)
        assertNotSame(first, afterCorrection)
        assertEquals(SelfModel.readUncached(pack, corrected, now), afterCorrection)
        assertEquals(70.0, afterCorrection.findings.single { it.method == "STRENGTH_SERIES" }.values.single { it.code == "last" }.amount)

        val deleted = journal(emptyList())
        val afterDeletion = SelfModel.read(pack, deleted, now)
        assertTrue(afterDeletion.findings.none { finding -> finding.sources.any { it.id == "s" || it.id == "set-s" } })
        assertEquals(SelfModel.readUncached(pack, deleted, now), afterDeletion)

        val secretAt = now - day
        val weight = Observation("poids", "weight", 81.25, "kg", secretAt, "Europe/Paris", Source(Origin.MEASURED, "synth", null, secretAt, SourceDataDomain.HEALTH))
        val withheld = journal(listOf(squat("s", "2026-11-02", 60.0)), observations = listOf(weight))
        SelfMemory.clear()
        val hidden = SelfModel.read(pack, withheld, now)
        val hiddenAgain = SelfModel.read(pack, withheld.copy(observations = listOf(weight.copy(value = 82.5))), now)
        assertSame(hidden, hiddenAgain)
        assertFalse(hidden.toString().contains("81.25"))
        assertFalse(hiddenAgain.toString().contains("82.5"))
        val revoked = withheld.copy(input = withheld.input.copy(settings = withheld.input.settings.copy(assistantHealthAccess = false)))
        val afterRevocation = SelfModel.read(pack, revoked.copy(health = HealthReadGrant.window(now - 2 * day, now)), now)
        assertFalse(afterRevocation.toString().contains("81.25"))
        assertNotSame(hidden, afterRevocation)

        val moved = journal(listOf(squat("s", "2026-11-02", 60.0)), goals = listOf(goal("course", "run", now + 120 * day)))
        SelfMemory.clear()
        val goalBefore = SelfModel.read(pack, moved, now)
        val goalAfter = SelfModel.read(pack, journal(listOf(squat("s", "2026-11-02", 60.0)), goals = listOf(goal("course", "run", now + 30 * day))), now)
        assertNotSame(goalBefore, goalAfter)
        assertEquals(SelfModel.readUncached(pack, journal(listOf(squat("s", "2026-11-02", 60.0)), goals = listOf(goal("course", "run", now + 30 * day))), now), goalAfter)

        val otherZone = base.copy(input = base.input.copy(settings = base.input.settings.copy(timeZoneId = "America/New_York")))
        assertNotSame(SelfModel.read(pack, base, now), SelfModel.read(pack, otherZone, now))
        val preferred = base.copy(input = base.input.copy(settings = base.input.settings.copy(coachPreferredQuality = "grip", coachPreferenceAt = now)))
        val preference = SelfModel.read(pack, preferred, now)
        assertNotSame(first, preference)
        assertEquals(false, preference.contracts.preferences.single().observedHabit)
        assertTrue(preference.findings.single { it.method == "PREFERENCE_DECLARED" }.values.any { it.nature == EpistemicNature.DECLARATION })

        SelfMemory.clear()
        val older = journal(listOf(squat("a", "2026-11-02", 40.0)))
        val middle = journal(listOf(squat("b", "2026-11-02", 50.0)))
        val newer = journal(listOf(squat("c", "2026-11-02", 60.0)))
        SelfModel.read(pack, older, now)
        SelfModel.read(pack, middle, now)
        SelfModel.read(pack, newer, now)
        assertEquals(SelfMemory.CAPACITY, SelfMemory.size())
        assertNull(SelfMemory.get(SelfMemory.key(pack, older, now)))
        assertNotNull(SelfMemory.get(SelfMemory.key(pack, newer, now)))
    }

    @Test fun contratsRelientLesMoteursSansEcrire() {
        val activities = listOf(squat("s0", "2026-10-01", 60.0), squat("s1", "2026-11-02", 70.0), run("r", "2026-11-01", 5_000.0, 1_500))
        val journal = journal(activities, goals = listOf(goal("course", "run", now + 120 * day), goal("jambes", "legs", now + 40 * day)))
        val report = SelfModel.readUncached(pack, journal, now)
        assertTrue(report.contracts.progress.any { it.method == "STRENGTH_SERIES" && it.engine == "ObservationAnalytics" })
        assertTrue(report.contracts.coverage.any { it.engine == "CoachCoverage" && it.goalId == "course" })
        assertTrue(report.contracts.arbitrationReadings.all { it.engine == "CoachPeriodization" && it.whyFr.isNotBlank() })
        assertTrue(report.contracts.receptions.single { it.engine == "TrajectorySimulator" }.used == false)
        assertTrue(report.contracts.handoffs.isNotEmpty())
        assertTrue(report.contracts.handoffs.all { !it.executes && it.authority == "Codex-P4" })
        assertTrue(report.proposals.all { !it.executes })
        assertSame(activities, journal.input.activities)
        assertFalse(report.persisted)
        assertFalse(report.writes)
        val sunday = SelfModel.sundayReview(pack, journal, now)
        assertFalse(sunday.persisted)
        assertFalse(sunday.writes)
        assertFalse(sunday.scheduled)
        assertTrue(sunday.availability.none { it.amount == 0.0 })
        assertTrue(sunday.availability.filter { it.code == "availability" }.all { it.nature == EpistemicNature.DECLARATION })
    }

    @Test fun fuseauxHeureDeteEtAnnulation() {
        val springParis = at("2026-03-27", "12:00")
        val parisWeek = SelfModel.week(pack, journal(listOf(run("p", "2026-03-26", 5_000.0, 1_500))), springParis)
        assertEquals("2026-03-23", parisWeek.civilFrom)
        assertTrue(parisWeek.periodUntil - parisWeek.periodFrom != 7 * day)
        val springNewYork = at("2026-03-06", "12:00", newYork)
        val yorkWeek = SelfModel.week(
            pack,
            journal(listOf(run("y", "2026-03-05", 5_000.0, 1_500).copy(zone = "America/New_York")), zone = "America/New_York"),
            springNewYork,
        )
        assertEquals("2026-03-02", yorkWeek.civilFrom)
        assertEquals("America/New_York", yorkWeek.zoneId)
        assertTrue(yorkWeek.periodUntil - yorkWeek.periodFrom != 7 * day)

        val cancelled = squat("annule", "2026-11-02", 80.0).copy(state = ActivityState.CANCELLED)
        val kept = squat("garde", "2026-11-02", 60.0)
        val report = SelfModel.read(pack, journal(listOf(cancelled, kept)), now)
        assertTrue(report.findings.none { finding -> finding.sources.any { it.id == "annule" || it.id == "set-annule" } })
        assertEquals(1.0, report.findings.single { it.method == "FREQUENCY" }.values.single { it.code == "activities" }.amount)
    }

    @Test fun correctionsSuccessivesDoublonsEtObjectifsContraires() {
        val first = journal(listOf(squat("s", "2026-09-01", 50.0)))
        val second = journal(listOf(squat("s", "2026-09-01", 55.0), squat("t", "2026-10-13", 60.0)))
        val third = journal(listOf(squat("s", "2026-09-01", 40.0), squat("t", "2026-10-13", 60.0)))
        val chronicle = SelfModel.chronicle(pack, listOf(first, second, third), now)
        assertTrue(chronicle.dataChanged)
        assertTrue(chronicle.transitions.count { it.method == "STRENGTH_SERIES" } >= 2)
        assertTrue(chronicle.transitions.all { it.explanationFr.isNotBlank() })
        assertFalse(chronicle.persisted)

        val manual = squat("man", "2026-11-02", 70.0).copy(corrected = true, sources = listOf(Source(Origin.MANUAL, "fichier", "rec-9", at("2026-11-02", "18:00"), SourceDataDomain.USER_FILE)))
        val imported = squat("imp", "2026-11-02", 80.0).copy(sources = listOf(Source(Origin.IMPORTED, "fichier", "rec-9", at("2026-11-02", "18:00"), SourceDataDomain.USER_FILE)))
        val deduped = SelfModel.read(pack, journal(listOf(imported, manual)), now)
        assertEquals("man", deduped.duplicates.single().keptId)
        assertEquals(listOf("imp"), deduped.duplicates.single().droppedIds)
        assertFalse(deduped.findings.single { it.method == "STRENGTH_SERIES" }.values.any { it.amount == 80.0 })

        val report = SelfModel.read(
            pack,
            journal(listOf(run("r", "2026-11-02", 5_000.0, 1_500), squat("s", "2026-11-02", 60.0)), goals = listOf(goal("course", "run", now + 20 * day), goal("jambes", "legs", now + 200 * day))),
            now,
        )
        assertTrue(report.findings.any { it.method == "GOAL_ARBITRATION" })
        assertTrue(report.findings.none { it.whyFr.contains("garanti") })
        assertTrue(report.contracts.handoffs.all { !it.executes })
        assertTrue(report.proposals.none { it.executes })
    }

    @Test fun profilApres20000() {
        val journal = history(20_000, "c20", mixed = false)
        val input = journal.input.copy(activities = journal.input.activities.map { it.copy(notes = null) })
        val clock = java.time.Clock.fixed(java.time.Instant.ofEpochMilli(now), ZoneOffset.UTC)
        SelfMemory.clear()
        SelfModel.read(pack, journal, now)
        println("P8c split coachMs=${median { Coach.build(pack, input, journal.tests, now, zone = paris) }}")
        println("P8c split anatomyMs=${median { AnatomicalLoad.review(pack, input, now) }}")
        println("P8c split replayMs=${median { Engine(pack, clock).recommend(input) }}")
        println("P8c split prepareMs=${median { SelfCompute.prepare(pack, journal, now) }}")
        val prepared = SelfCompute.prepare(pack, journal, now)
        println("P8c split findingsMs=${median { SelfCompute.findings(prepared) }}")
        println("P8c split fingerprintMs=${median { SelfDiff.fingerprint(journal) }}")
        println("P8c split keyMs=${median { SelfMemory.key(pack, journal, now) }}")
        println("P8c cold readMs=${cold { SelfModel.read(pack, journal, now) }}")
        println("P8c warm readMs=${warm { SelfModel.read(pack, journal, now) }}")
        println("P8c cold debriefMs=${cold { SelfModel.debrief(pack, journal, now, "c20-0") }}")
        println("P8c cold weekMs=${cold { SelfModel.week(pack, journal, now) }}")
        println("P8c cold longMs=${cold { SelfModel.longReview(pack, journal, now, now - 4_000L * day, now) }}")
        println("P8c warm longMs=${warm { SelfModel.longReview(pack, journal, now, now - 4_000L * day, now) }}")
        val corrected = journal.copy(input = journal.input.copy(activities = journal.input.activities.dropLast(1)))
        println("P8c cold reviseMs=${cold { SelfModel.revise(pack, journal, corrected, now) }}")
        println("P8c warm reviseMs=${warm { SelfModel.revise(pack, journal, corrected, now) }}")
        SelfMemory.clear()
        System.gc()
        val before = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        val coldReport = SelfModel.read(pack, journal, now)
        System.gc()
        val after = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        println("P8c memoireDeltaOctets=${after - before}")
        SelfMemory.clear()
        assertEquals(coldReport, SelfModel.readUncached(pack, journal, now))
        val again = SelfModel.read(pack, journal, now)
        assertSame(again, SelfModel.read(pack, journal, now))
        assertEquals(coldReport.findings, SelfModel.read(pack, journal.copy(input = journal.input.copy(activities = journal.input.activities.reversed())), now).findings)
        assertTrue(coldReport.findings.none { it.nature == EpistemicNature.ESTIMATION })
        assertTrue(coldReport.contracts.fatigue.all { it.physiologicalMeasurement == null })
        assertTrue(coldReport.contracts.handoffs.all { !it.executes })
        assertFalse(coldReport.contracts.receptions.single { it.engine == "TrajectorySimulator" }.used)
    }

    @Test fun resistanceVingtMilleEtCinquanteMille() {
        resistance(20_000, "r20")
        resistance(50_000, "r50")
    }

    private fun resistance(count: Int, prefix: String) {
        val journal = history(count, prefix, mixed = true)
        SelfMemory.clear()
        val started = System.nanoTime()
        val report = SelfModel.read(pack, journal, now)
        val coldMs = (System.nanoTime() - started) / 1_000_000
        val warm = warm { SelfModel.read(pack, journal, now) }
        println("P8c resistance activites=$count coldReadMs=$coldMs warm=$warm")
        SelfMemory.clear()
        assertEquals(projection(report), projection(SelfModel.readUncached(pack, journal, now)))
        assertEquals("man-$prefix", report.duplicates.single().keptId)
        assertEquals(listOf("imp-$prefix"), report.duplicates.single().droppedIds)
        assertTrue(report.findings.none { finding -> finding.sources.any { it.id == "annule-$prefix" || it.id == "set-annule-$prefix" } })
        val observed = journal.input.activities.count { ActivityFacts.isObserved(it) && it.at <= now && it.id != "imp-$prefix" }
        assertEquals(observed.toDouble(), report.findings.single { it.method == "FREQUENCY" }.values.single { it.code == "activities" }.amount)
        assertTrue(report.findings.none { it.nature == EpistemicNature.ESTIMATION })
        assertTrue(report.findings.flatMap { it.values }.none { it.nature == EpistemicNature.ESTIMATION || (it.amount == 0.0 && it.code == "pace_s_per_km") })
        assertTrue(report.contracts.regions.all { it.physiologicalMeasurement == null })
        assertTrue(report.contracts.handoffs.all { !it.executes && it.authority == "Codex-P4" })
        assertTrue(report.findings.any { it.method == "GOAL_ARBITRATION" })
        assertFalse(report.persisted)
        assertFalse(report.writes)
        val revised = journal.copy(entries = journal.entries + Entry("rev-$prefix-plus", "$prefix-1", "update", now, now, "Europe/Paris", "{}"))
        assertNotSame(report, SelfModel.read(pack, revised, now))
    }

    private fun projection(report: SelfReport) = report.findings.map { finding ->
        finding.method + "|" + finding.subject + "|" + finding.status + "|" + finding.nature + "|" +
            finding.values.joinToString(",") { "${it.code}:${it.amount}:${it.nature}" } + "|" +
            finding.sources.joinToString(",") { it.id } + "|" + finding.limits.joinToString(",")
    }

    private fun cold(samples: Int = 3, block: () -> Unit): String {
        val values = LongArray(samples) {
            SelfMemory.clear()
            val started = System.nanoTime()
            block()
            (System.nanoTime() - started) / 1_000_000
        }
        return stats(values)
    }

    private fun warm(block: () -> Unit): String {
        SelfMemory.clear()
        block()
        return median { block() }
    }

    private fun median(samples: Int = 3, block: () -> Unit): String {
        val values = LongArray(samples) {
            val started = System.nanoTime()
            block()
            (System.nanoTime() - started) / 1_000_000
        }
        return stats(values)
    }

    private fun stats(values: LongArray): String {
        val sorted = values.sorted()
        val mid = sorted[sorted.size / 2]
        return "median=$mid min=${sorted.first()} max=${sorted.last()} n=${sorted.size} values=${sorted.joinToString(",")}"
    }

    private fun history(count: Int, prefix: String, mixed: Boolean): SelfJournal {
        val activities = ArrayList<Activity>(count + if (mixed) 1 else 0)
        for (index in 0 until count) {
            val date = LocalDate.parse("2012-01-01").plusDays(index.toLong() % 1_400)
            val zone = if (index % 2 == 0) "Europe/Paris" else "America/New_York"
            val sport = listOf("run", "strength", "swim", "bike")[index % 4]
            val distance = if (sport == "run" && index % 17 != 0) 5_000.0 else null
            val id = "$prefix-$index"
            val sets = if (sport == "strength") {
                listOf(SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, 0, Load(LoadKind.BAR_TOTAL, 60.0 + (index % 7), tare = 20.0), reps = 5, techniqueOk = true))
            } else emptyList()
            var activity = Activity(
                id = id, sport = sport, at = ZonedDateTime.of(date, LocalTime.of(18, 0), ZoneId.of(zone)).toInstant().toEpochMilli(),
                zone = zone, duration = 1_800, distanceM = distance,
                sources = listOf(Source(Origin.MANUAL, "synthétique", "row-$id", 0, SourceDataDomain.USER_FILE)),
                sets = sets,
            )
            if (mixed && index == 3) activity = activity.copy(state = ActivityState.CANCELLED, id = "annule-$prefix")
            if (mixed && index == 0) {
                val isolated = ZonedDateTime.of(LocalDate.parse("2011-06-15"), LocalTime.of(4, 13), paris).toInstant().toEpochMilli()
                activity = activity.copy(
                    id = "man-$prefix",
                    at = isolated,
                    corrected = true,
                    sources = listOf(Source(Origin.MANUAL, "fichier", "rec-$prefix", isolated, SourceDataDomain.USER_FILE)),
                )
            }
            activities += activity
        }
        if (mixed) {
            val host = activities.first { it.id == "man-$prefix" }
            activities += host.copy(
                id = "imp-$prefix",
                corrected = false,
                sources = listOf(Source(Origin.IMPORTED, "fichier", "rec-$prefix", host.at, SourceDataDomain.USER_FILE)),
            )
        }
        val goals = listOf(
            goal("course", "run", now + 100 * day),
            goal("jambes", "legs", now + 40 * day),
        )
        val entries = listOf(Entry("rev-$prefix", "$prefix-1", "update", now, now, "Europe/Paris", "{}"))
        return journal(activities, goals = goals).copy(entries = entries)
    }

    private fun journal(
        activities: List<Activity>,
        goals: List<Goal> = emptyList(),
        tests: List<TestResult> = emptyList(),
        observations: List<Observation> = emptyList(),
        pain: List<Pain> = emptyList(),
        zone: String? = "Europe/Paris",
        health: HealthReadGrant = HealthReadGrant.absent(),
    ) = SelfJournal(
        Input(activities, goals, pain, emptyList(), Settings(timeZoneId = zone, easyPace = 390, coachMaxMinutes = 60)),
        observations, tests, emptyList(), emptyList(), health,
    )

    private fun goal(id: String, quality: String, deadline: Long?) =
        Goal(id, "Objectif $id", quality, quality, null, "qualité", 1.0, deadline, GoalStatus.ACTIVE, now, now)

    private fun manual(id: String) = listOf(Source(Origin.MANUAL, "synthétique", id, 0, SourceDataDomain.USER_FILE))

    private fun squat(id: String, date: String, kg: Double) = Activity(
        id = id, sport = "strength", at = at(date, "18:00"), zone = "Europe/Paris", duration = 3_600, sources = manual(id),
        sets = listOf(SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, at(date, "18:10"), Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 5, techniqueOk = true)),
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
