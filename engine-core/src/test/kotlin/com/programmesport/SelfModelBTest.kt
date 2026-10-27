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
 * P8-B. Jeux synthétiques. Aucune donnée réelle. L'instant est injecté.
 * Les tests de P8-A restent dans SelfModelTest et ne sont pas assouplis.
 */
class SelfModelBTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val now = at("2026-11-04", "09:00")
    private val day = 86_400_000L

    @Test fun cycleCompletObservationConstatRevisionExplicationSuggestion() {
        val hypothesis = journal(listOf(squat("s1", "2026-11-02", 60.0)))
        val first = SelfModel.read(pack, hypothesis, now)
        val isolated = first.findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EvidenceStatus.HYPOTHESE, isolated.status)
        assertEquals(RepetitionLevel.ISOLATED, isolated.sample.repetition)

        val built = (0 until 4).map { index ->
            squat("c-$index", LocalDate.parse("2026-09-01").plusDays(21L * index).toString(), 50.0 + index * 2)
        }
        val constat = journal(built)
        val series = SelfModel.read(pack, constat, now).findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EvidenceStatus.CONSTAT, series.status)
        val reinforced = journal(built + squat("c-4", "2026-11-03", 58.0))
        val chronicle = SelfModel.chronicle(pack, listOf(hypothesis, constat, reinforced), now)
        assertTrue(chronicle.dataChanged)
        assertFalse(chronicle.reorderOnly)
        assertFalse(chronicle.persisted)
        val strength = chronicle.transitions.filter { it.method == "STRENGTH_SERIES" }
        assertTrue(strength.any { it.kind == TransitionKind.APPEARED || it.kind == TransitionKind.REINFORCED })
        assertTrue(strength.any { it.kind == TransitionKind.REINFORCED })
        assertTrue(strength.all { it.explanationFr.contains("pas un score") })
        assertTrue(strength.filter { it.kind != TransitionKind.UNCHANGED }.all { it.motivatedBy.isNotEmpty() })
        assertTrue(strength.flatMap { it.evidenceIds }.any { it.startsWith("set-") || it.startsWith("c-") || it.startsWith("s1") })

        val contradicted = journal(built.dropLast(1) + squat("c-3", "2026-11-02", 40.0))
        val contradiction = SelfModel.chronicle(pack, listOf(constat, contradicted), now)
        val contradictedStep = contradiction.transitions.single { it.method == "STRENGTH_SERIES" }
        assertEquals(TransitionKind.CONTRADICTED, contradictedStep.kind)
        assertTrue(contradictedStep.explanationFr.contains("conservée"))
        val kept = SelfModel.read(pack, contradicted, now)
        val broken = kept.findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EvidenceStatus.HYPOTHESE, broken.status)
        assertEquals(40.0, broken.values.first { it.code == "last" }.amount)
        assertTrue(kept.contracts.contradictions.any { it.kept && it.subject.contains("back_squat") })

        val cleared = journal(emptyList())
        val withdrawn = SelfModel.chronicle(pack, listOf(contradicted, cleared), now)
        assertEquals(TransitionKind.BECAME_INSUFFICIENT, withdrawn.transitions.single { it.method == "STRENGTH_SERIES" }.kind)
        assertTrue(withdrawn.transitions.single { it.method == "STRENGTH_SERIES" }.explanationFr.contains("plus positif"))
        val revision = SelfModel.revise(pack, contradicted, cleared, now)
        assertTrue(revision.recalculate.contains("STRENGTH_SERIES"))
        assertTrue(revision.disappeared.contains("c-3"))

        val activities = contradicted.input.activities
        val suggestions = SelfModel.read(pack, contradicted, now).suggestions
        assertTrue(suggestions.any { it.family == "REQUEST_TEST" })
        assertTrue(suggestions.all { !it.executes && it.confirmation == "P4_REQUIRED" && it.authority == "Codex-P4" })
        assertSame(activities, contradicted.input.activities)
        assertTrue(suggestions.none { it.motiveFr.contains("Gemma") })
        assertTrue(suggestions.none { it.motiveFr.contains("tu progresses mieux") })
    }

    @Test fun reordonnancementNestPasUnChangementDeDonnees() {
        val left = squat("a", "2026-10-01", 50.0)
        val right = squat("b", "2026-11-02", 55.0)
        val forward = journal(listOf(left, right))
        val backward = journal(listOf(right, left))
        val chronicle = SelfModel.chronicle(pack, listOf(forward, backward), now)
        assertFalse(chronicle.dataChanged)
        assertTrue(chronicle.reorderOnly)
        assertEquals(chronicle.beforeFingerprint, chronicle.afterFingerprint)
        assertEquals(SelfDiff.fingerprint(forward), chronicle.beforeFingerprint)
        assertTrue(chronicle.transitions.all { it.kind == TransitionKind.UNCHANGED })
        assertEquals(SelfModel.read(pack, forward, now).findings, SelfModel.read(pack, backward, now).findings)

        val changed = journal(listOf(left, squat("b", "2026-11-02", 70.0)))
        val real = SelfModel.chronicle(pack, listOf(forward, changed), now)
        assertTrue(real.dataChanged)
        assertFalse(real.reorderOnly)
        assertNotEquals(real.beforeFingerprint, real.afterFingerprint)
        assertTrue(real.transitions.any { it.method == "STRENGTH_SERIES" && it.kind != TransitionKind.UNCHANGED })
    }

    @Test fun comparaisonSolideEstExpliciteEtLeResteResteUneOrganisationObservee() {
        val solidLeft = period("gauche", 30, "run_5k", "s/km", setOf("pain:aucun"), 4, "quatre tests, même protocole")
        val solidRight = period("droite", 28, "run_5k", "s/km", setOf("pain:aucun"), 4, "quatre tests, autre fenêtre")
        val solid = SelfModel.comparePeriods(solidLeft, solidRight)
        assertTrue(solid.solid)
        assertTrue(solid.criteriaFr.containsAll(listOf("PERIODS_COMPARABLE", "PROTOCOL_IDENTICAL", "UNIT_IDENTICAL", "ZONE_IDENTICAL", "CONFOUNDERS_CONTROLLED", "MIN_POINTS")))
        assertTrue(solid.sentenceFr.contains("tu progresses mieux ainsi"))
        assertTrue(solid.sentenceFr.contains("pas une cause"))

        val thin = SelfModel.comparePeriods(solidLeft, solidRight.copy(points = 2))
        assertFalse(thin.solid)
        assertEquals(EvidenceStatus.INSUFFISANT, thin.status)
        assertTrue(thin.limits.contains("COMPARISON_NOT_SOLID"))
        assertTrue(thin.limits.contains("MIN_POINTS_NOT_MET"))
        assertTrue(thin.sentenceFr.contains("organisation a été observée"))
        assertFalse(thin.sentenceFr.contains("tu progresse"))

        val confounders = SelfModel.comparePeriods(solidLeft, solidRight.copy(confounders = setOf("pain:genou")))
        assertFalse(confounders.solid)
        assertTrue(confounders.limits.contains("CONFOUNDERS_UNCONTROLLED"))
        assertFalse(confounders.sentenceFr.contains("tu progresse"))

        val units = SelfModel.comparePeriods(solidLeft, solidRight.copy(unit = "min/km", protocol = "run_10k"))
        assertFalse(units.solid)
        assertTrue(units.limits.contains("UNIT_MISMATCH"))
        assertTrue(units.limits.contains("PROTOCOL_MISMATCH"))
        assertFalse(units.sentenceFr.contains("tu progresse"))
    }

    @Test fun habitudeObserveeNeDevientPasUnePreference() {
        val runs = listOf(run("r1", "2026-10-05", 5_000.0, 1_500), run("r2", "2026-10-12", 5_000.0, 1_500), run("r3", "2026-10-19", 5_000.0, 1_500))
        val plain = journal(runs)
        val observed = SelfModel.read(pack, plain, now)
        val frequency = observed.findings.single { it.method == "FREQUENCY" }
        assertEquals(RepetitionLevel.HABIT, frequency.sample.repetition)
        assertTrue(observed.findings.none { it.method == "PREFERENCE_DECLARED" })
        assertTrue(observed.contracts.preferences.isEmpty())
        assertNull(plain.input.settings.coachPreferredQuality)

        val chosen = plain.copy(input = plain.input.copy(settings = plain.input.settings.copy(coachPreferredQuality = "grip", coachPreferenceAt = now)))
        val declared = SelfModel.read(pack, chosen, now)
        val preference = declared.contracts.preferences.single()
        assertEquals("grip", preference.qualityId)
        assertFalse(preference.observedHabit)
        assertEquals("grip", declared.findings.single { it.method == "PREFERENCE_DECLARED" }.values.first { it.code == "quality" }.eventId)
        assertTrue(declared.findings.single { it.method == "PREFERENCE_DECLARED" }.whyFr.contains("explicitement choisie"))
        assertEquals(RepetitionLevel.HABIT, declared.findings.single { it.method == "FREQUENCY" }.sample.repetition)
        assertEquals("grip", chosen.input.settings.coachPreferredQuality)
    }

    @Test fun debriefResteCourtSansFaitNotableEtRicheQuandPlusieursConstatsExistent() {
        val beginner = SelfModel.debrief(pack, journal(listOf(squat("s1", "2026-11-02", 60.0))), now, "s1")
        assertTrue(beginner.findings.single().whyFr.contains("isolée"))
        assertTrue(beginner.cautious)
        assertFalse(beginner.scheduled)

        val missing = SelfModel.debrief(pack, journal(listOf(run("sans-distance", "2026-11-02", null, 1_800))), now, "sans-distance")
        assertNull(missing.findings.single().values.first { it.code == "pace_s_per_km" }.amount)
        assertTrue(missing.findings.single().limits.contains("PACE_NOT_COMPUTABLE"))

        val swim = Activity("nage", "swim", at("2026-10-20", "12:00"), "Europe/Paris", 1_800, sources = manual("nage"))
        val first = SelfModel.debrief(pack, journal(listOf(swim, squat("s0", "2026-10-28", 60.0))), now, "s0")
        assertTrue(first.findings.any { it.method == "QUALITY_FIRST" })
        assertTrue(first.findings.filter { it.method == "QUALITY_FIRST" }.all { it.status == EvidenceStatus.HYPOTHESE })

        val goal = Goal("jambes", "Jambes synthétiques", "legs", "legs", null, "qualité", 1.0, now + 40 * day, GoalStatus.ACTIVE, now, now)
        val pain = Pain("genou", "genou", "droite", null, at("2026-10-01", "08:00"), "effort", setOf("no_run"))
        val firstSquat = squat("s0", "2026-10-28", 60.0)
        val session = squat("s1", "2026-11-02", 70.0).copy(planned = mapOf("front_squat" to 3))
        val brief = SelfModel.debrief(pack, journal(listOf(swim, firstSquat, session), goals = listOf(goal), pain = listOf(pain)), now, "s1")
        val methods = brief.findings.map { it.method }.toSet()
        assertTrue(methods.contains("SESSION_DEBRIEF"))
        assertTrue(methods.contains("SESSION_DELTA"))
        assertTrue(methods.contains("SESSION_GOAL"))
        assertTrue(methods.contains("SESSION_PLAN_GAP"))
        assertTrue(methods.contains("SESSION_RESTRICTION"))
        val delta = brief.findings.single { it.method == "SESSION_DELTA" }
        assertEquals(EvidenceStatus.HYPOTHESE, delta.status)
        assertTrue(delta.whyFr.contains("pas une progression globale"))
        assertEquals(10.0, delta.values.first { it.code == "delta_kg" }.amount)
        assertTrue(brief.findings.none { it.whyFr.contains("tu progresses mieux") })
        assertFalse(brief.scheduled)
    }

    @Test fun briefDuJourEtRevueDuDimancheNeStockentRien() {
        val recent = squat("recent", "2026-11-03", 62.0)
        val old = squat("ancien", "2026-09-01", 50.0)
        val journal = journal(listOf(old, recent))
        val brief = SelfModel.dayBrief(pack, journal, now, at("2026-11-02", "09:00"))
        assertFalse(brief.short)
        assertTrue(brief.changed.any { it.sources.any { source -> source.id == "recent" || source.id == "set-recent" } })
        assertFalse(brief.changed.any { it.sources.any { source -> source.id == "ancien" } && it.sources.none { source -> source.id == "recent" || source.id == "set-recent" } })
        assertFalse(brief.persisted)
        assertFalse(brief.writes)
        assertFalse(brief.scheduled)
        assertTrue(brief.decisions.all { !it.executes })
        val quiet = SelfModel.dayBrief(pack, journal, now, now)
        assertTrue(quiet.short)
        assertTrue(quiet.whyFr.contains("Rien de nouveau"))
        assertEquals(brief, SelfModel.dayBrief(pack, journal, now, at("2026-11-02", "09:00")))

        val sunday = SelfModel.sundayReview(pack, journal(listOf(run("p", "2026-10-20", 4_000.0, 1_200), run("c", "2026-10-27", 4_000.0, 1_200))), now)
        assertEquals("2026-10-26", sunday.civilFrom)
        assertTrue(sunday.comparableToPrevious)
        assertEquals(1, sunday.recordedActivities)
        assertEquals(1, sunday.previousActivities)
        assertTrue(sunday.availability.any { it.eventId == "AVAILABILITY_UNKNOWN" && it.amount == null })
        assertFalse(sunday.persisted)
        assertFalse(sunday.scheduled)
        assertFalse(sunday.whyFr.contains("tu progresses mieux"))

        val budget = journal(emptyList()).let { it.copy(input = it.input.copy(settings = it.input.settings.copy(weeklyMinutes = mapOf(1 to 45)))) }
        val declared = SelfModel.sundayReview(pack, budget, now)
        assertTrue(declared.availability.any { it.code == "availability" && it.amount == 45.0 })
        assertTrue(declared.availability.none { it.code == "availability" && it.amount == 0.0 })
        assertFalse(declared.comparableToPrevious)
        assertTrue(declared.whyFr.contains("n'est pas une inactivité"))

        val onSunday = SelfModel.sundayReview(pack, journal(listOf(run("dim", "2026-11-01", 3_000.0, 900))), at("2026-11-01", "18:00"))
        assertEquals("2026-10-26", onSunday.civilFrom)
        assertEquals(1, onSunday.recordedActivities)
    }

    @Test fun revueLongueDitLesTransitionsSansChangerLeRefus() {
        val early = journal(listOf(squat("seul", "2026-11-02", 60.0)))
        val refused = SelfModel.longReview(pack, early, now, now - 400 * day, now)
        assertTrue(refused.refused)
        assertTrue(refused.transitions.isEmpty())
        val regular = (0 until 16).map { index ->
            squat("q-$index", LocalDate.parse("2026-11-02").minusDays((15 - index) * 60L).toString(), 50.0 + index * 2)
        }
        val later = journal(regular)
        val review = SelfModel.longReview(pack, later, now, at("2024-01-01", "00:00"), now, earlier = early)
        assertFalse(review.refused)
        assertTrue(review.transitions.any { it.method == "STRENGTH_SERIES" && it.kind == TransitionKind.REINFORCED })
        assertTrue(review.whyFr.contains("REINFORCED"))
        val evolved = SelfContractMaps.evolve(SelfModel.read(pack, later, now).contracts, SelfModel.chronicle(pack, listOf(early, later), now))
        assertTrue(evolved.evolution.any { it.kind == "REINFORCED" && it.motivatedBy.isNotEmpty() })
        assertTrue(evolved.questions.none { it.promptFr.contains("Gemma") })
        assertTrue(evolved.regions.all { it.physiologicalMeasurement == null })
    }

    @Test fun suggestionsCitentLeCoachEtLeSimulateurSansEcrire() {
        val goalRun = Goal("course", "Course synthétique", "run", "run", null, "qualité", 1.5, now + 120 * day, GoalStatus.ACTIVE, now, now)
        val goalLegs = Goal("jambes", "Jambes synthétiques", "legs", "legs", null, "qualité", 1.0, now + 40 * day, GoalStatus.ACTIVE, now, now)
        val activities = mutableListOf(run("r", "2026-11-02", 5_000.0, 1_500), squat("s", "2026-11-01", 60.0), run("b", "2026-10-02", 5_000.0, 1_600))
        activities.add(Activity("nage", "swim", at("2026-10-15", "12:00"), "Europe/Paris", 1_800, sources = manual("nage")))
        val pain = Pain("genou", "genou", "droite", null, now - 2 * day, "effort", setOf("no_run"))
        val journal = journal(activities, goals = listOf(goalRun, goalLegs), pain = listOf(pain))
        val report = SelfModel.read(pack, journal, now)
        val families = report.suggestions.map { it.family }.toSet()
        assertTrue(families.containsAll(setOf("REVIEW_GOAL", "REBALANCE_SESSIONS", "COMPARE_P6", "CLARIFY_RESTRICTION", "REQUEST_TEST")))
        assertTrue(report.suggestions.all { !it.executes && it.confirmation == "P4_REQUIRED" && it.recheckFr.isNotBlank() && it.limits.isNotEmpty() })
        assertTrue(report.proposals.all { !it.executes && it.authority == "Codex-P4" })
        val compare = report.suggestions.single { it.family == "COMPARE_P6" }
        assertTrue(compare.motiveFr.contains("CoachPeriodization"))
        assertFalse(compare.motiveFr.contains("2026-"))
        assertTrue(report.findings.any { it.method == "GOAL_ARBITRATION" && it.engine == "CoachPeriodization" })
        assertSame(activities, journal.input.activities)

        val hypotheses = SelfModel.compareHypotheses(
            pack, journal, now,
            listOf(UnchangedHypothesis(), PreferredQualityHypothesis("pref", "Qualité jambes", "legs")),
        )
        assertFalse(hypotheses.executes)
        assertFalse(hypotheses.persisted)
        assertFalse(hypotheses.writes)
        assertEquals("TrajectorySimulator", hypotheses.engine)
        assertTrue(hypotheses.acceptedIds.contains("inchangee"))
        assertFalse(hypotheses.whyFr.contains("tu progresses mieux"))
        assertEquals(activities.toList(), journal.input.activities)
    }

    @Test fun scenariosDifficilesConserventLaContradiction() {
        val worse = listOf(80.0, 85.0, 90.0, 60.0).mapIndexed { index, kg ->
            squat("w-$index", LocalDate.parse("2026-11-02").minusDays((3 - index) * 10L).toString(), kg)
        }
        val dropped = SelfModel.read(pack, journal(worse), now)
        val series = dropped.findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(EvidenceStatus.HYPOTHESE, series.status)
        assertEquals(CoherenceLevel.CONTRADICTORY, series.sample.coherence)
        assertEquals(60.0, series.values.first { it.code == "last" }.amount)
        assertEquals(4.0, series.values.first { it.code == "count" }.amount)
        assertTrue(dropped.contracts.contradictions.single { it.subject.contains("back_squat") }.kept)

        val goal = Goal("course", "Course synthétique", "run", "run", null, "qualité", 1.0, now + 120 * day, GoalStatus.ACTIVE, now - 10 * day, now - 10 * day)
        val activity = listOf(run("r", "2026-11-02", 5_000.0, 1_500))
        val deadlines = listOf(now + 120 * day, now + 90 * day, now + 30 * day).map { deadline ->
            journal(activity, goals = listOf(goal.copy(deadline = deadline, modified = deadline)))
        }
        val history = SelfModel.chronicle(pack, deadlines, now)
        assertTrue(history.dataChanged)
        val goalSteps = history.transitions.filter { it.subject == "goal:course" && it.kind != TransitionKind.UNCHANGED }
        assertEquals(2, goalSteps.size)
        assertTrue(goalSteps.all { it.kind == TransitionKind.RECALCULATED })
        assertEquals(listOf(1, 2), goalSteps.map { it.step })

        val imported = squat("imp", "2026-11-02", 80.0).copy(sources = listOf(Source(Origin.IMPORTED, "fichier", "rec-9", at("2026-11-02", "18:00"), SourceDataDomain.USER_FILE)))
        val corrected = squat("cor", "2026-11-02", 70.0).copy(corrected = true, sources = listOf(Source(Origin.MANUAL, "fichier", "rec-9", at("2026-11-02", "18:00"), SourceDataDomain.USER_FILE)))
        val fixed = SelfModel.read(pack, journal(listOf(imported, corrected)), now)
        assertEquals("cor", fixed.duplicates.single().keptId)
        assertEquals(listOf("imp"), fixed.duplicates.single().droppedIds)
        val fixedSeries = fixed.findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(70.0, fixedSeries.values.first { it.code == "last" }.amount)
        assertFalse(fixedSeries.values.any { it.amount == 80.0 })

        val copies = listOf("c", "a", "b").map { id ->
            squat(id, "2026-11-02", 80.0).copy(sources = listOf(Source(Origin.MANUAL, "fichier", "meme", at("2026-11-02", "18:00"), SourceDataDomain.USER_FILE)))
        }
        val deduped = SelfModel.read(pack, journal(copies), now)
        assertEquals("a", deduped.duplicates.single().keptId)
        assertEquals(listOf("b", "c"), deduped.duplicates.single().droppedIds)
        assertEquals(1.0, deduped.findings.single { it.method == "STRENGTH_SERIES" }.values.first { it.code == "count" }.amount)

        val shared = SelfModel.read(pack, journal(listOf(squat("barre", "2026-11-02", 80.0), press("presse", "2026-11-02", 100.0))), now)
        val legs = shared.findings.single { it.subject == "quality:legs" }
        assertTrue(legs.limits.contains("SHARED_QUALITY"))
        assertTrue(legs.whyFr.contains("pas une cause"))
        assertTrue(legs.sources.any { it.id == "barre" })
        assertTrue(legs.sources.any { it.id == "presse" })
        assertFalse(legs.whyFr.contains("tu progresses mieux"))

        val gap = SelfModel.read(pack, journal(listOf(run("avant", "2026-09-01", 5_000.0, 1_500), run("apres", "2026-10-20", 5_000.0, 1_500))), now)
        val frequency = gap.findings.single { it.method == "FREQUENCY" }
        assertTrue(frequency.values.first { it.code == "interruptions" }.amount!! >= 1.0)
        assertFalse(frequency.whyFr.lowercase().contains("paresse"))
        assertTrue(frequency.limits.contains("JOURNAL_SILENCE_IS_NOT_INACTIVITY"))

        val resolved = Pain("ancienne", "genou", "gauche", null, at("2026-08-01", "08:00"), "effort", setOf("no_run"), status = "resolved", until = at("2026-09-01", "08:00"))
        val painReport = SelfModel.read(pack, journal(listOf(squat("s", "2026-11-02", 60.0)), pain = listOf(resolved)), now)
        val constraint = painReport.findings.single { it.method == "CONSTRAINT_DECLARED" }
        assertTrue(constraint.limits.contains("PERIOD_ENDED"))
        assertEquals(EvidenceStatus.CONSTAT, constraint.status)
        assertTrue(painReport.toString().contains("ancienne"))

        val dated = (0 until 4).map { index -> squat("d-$index", LocalDate.parse("2026-01-01").plusDays(index * 30L).toString(), 50.0 + index) }
        val oldSeries = SelfModel.read(pack, journal(dated), now).findings.single { it.method == "STRENGTH_SERIES" }
        assertEquals(FreshnessLevel.DATED, oldSeries.sample.freshness)
        assertNotEquals(EvidenceStatus.CONSTAT, oldSeries.status)

        val ten = fiveK("t10", "2026-11-02", 9_999.0).copy(protocol = "run_10k", distanceM = 10_000.0)
        val five = (0 until 4).map { index -> fiveK("t-$index", LocalDate.parse("2026-11-02").minusDays((3 - index) * 10L).toString(), 1_500.0 - index * 20) }
        val protocols = SelfModel.read(pack, journal(emptyList(), tests = five + ten), now)
        val fiveFinding = protocols.findings.single { it.subject == "run:test:run_5k" }
        val tenFinding = protocols.findings.single { it.subject == "run:test:run_10k" }
        assertFalse(fiveFinding.values.any { it.amount == 9_999.0 })
        assertFalse(tenFinding.sources.any { it.id.startsWith("t-") })
        assertFalse(fiveFinding.sources.any { it.id == "t10" })

        val body = Activity(
            "corps", "strength", at("2026-11-02", "12:00"), "Europe/Paris", 1_200, sources = manual("corps"),
            sets = listOf(SetResult("set-corps", "st", "squat", Block.MAIN, 1, at("2026-11-02", "12:10"), Load(LoadKind.BODYWEIGHT), reps = 12, techniqueOk = true)),
        )
        val loads = SelfModel.read(pack, journal(listOf(squat("barre", "2026-11-02", 80.0), body)), now).contracts.declaredLoads
        assertEquals(80.0, loads.single { it.activityId == "barre" }.kilograms)
        assertNull(loads.single { it.activityId == "corps" }.kilograms)
        assertEquals(12, loads.single { it.activityId == "corps" }.reps)
    }

    @Test fun sommeilHorsFenetreNestPasLu() {
        val secretAt = now - day
        val sleep = Observation("sommeil", "sleep_hours", 7.5, "h", secretAt, "Europe/Paris", Source(Origin.MEASURED, "synth", null, secretAt, SourceDataDomain.HEALTH))
        val closed = journal(listOf(squat("visible", "2026-11-02", 60.0)), observations = listOf(sleep))
        val denied = SelfModel.read(pack, closed, now)
        assertFalse(denied.toString().contains("7.5"))
        assertTrue(denied.findings.none { it.method == "SLEEP_RECORDED" })
        val opened = closed.copy(health = HealthReadGrant.window(now - 2 * day, now))
        val allowed = SelfModel.read(pack, opened, now)
        val recorded = allowed.findings.single { it.method == "SLEEP_RECORDED" }
        assertEquals(7.5, recorded.values.single().amount)
        assertTrue(recorded.limits.contains("NOT_A_RECOVERY_DIAGNOSIS"))
        assertEquals(EvidenceStatus.HYPOTHESE, recorded.status)
        val revoked = opened.copy(input = opened.input.copy(settings = opened.input.settings.copy(assistantHealthAccess = false)))
        assertFalse(SelfModel.read(pack, revoked, now).toString().contains("7.5"))
        val changed = closed.copy(observations = listOf(sleep.copy(value = 3.25)))
        assertEquals(denied.findings, SelfModel.read(pack, changed, now).findings)
    }

    @Test fun grandsHistoriquesRestentIdentiquesAuSecondAppel() {
        measure(10_000)
        measure(20_000)
    }

    private fun measure(count: Int) {
        val activities = (0 until count).map { index ->
            val date = LocalDate.parse("2012-01-01").plusDays(index.toLong() % 1_400)
            val zone = if (index % 2 == 0) "Europe/Paris" else "America/New_York"
            val sport = listOf("run", "strength", "swim", "bike")[index % 4]
            val distance = if (sport == "run" && index % 17 != 0) 5_000.0 else null
            val sets = if (sport == "strength") {
                listOf(SetResult("set-$index", "st", "back_squat", Block.MAIN, 1, 0, Load(LoadKind.BAR_TOTAL, 60.0 + (index % 7), tare = 20.0), reps = 5, techniqueOk = true))
            } else emptyList()
            Activity(
                id = "n-$index", sport = sport, at = ZonedDateTime.of(date, LocalTime.of(18, 0), ZoneId.of(zone)).toInstant().toEpochMilli(),
                zone = zone, duration = 1_800, distanceM = distance, sources = listOf(Source(Origin.MANUAL, "synthétique", "row-$index", 0, SourceDataDomain.USER_FILE)),
                sets = sets,
            )
        }
        val goals = listOf(
            Goal("course", "Course synthétique", "run", "run", null, "qualité", 1.0, now + 100 * day, GoalStatus.ACTIVE, now, now),
            Goal("jambes", "Jambes synthétiques", "legs", "legs", null, "qualité", 1.0, now + 40 * day, GoalStatus.ACTIVE, now, now),
        )
        val entries = listOf(Entry("rev-1", "n-1", "update", now, now, "Europe/Paris", "{}"))
        val journal = journal(activities, goals = goals).copy(entries = entries)
        val corrected = journal.copy(input = journal.input.copy(activities = activities.dropLast(1)))
        System.gc()
        val before = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        val debriefMs = elapsed { SelfModel.debrief(pack, journal, now, "n-0") }
        val weekMs = elapsed { SelfModel.week(pack, journal, now) }
        val longMs = elapsed { SelfModel.longReview(pack, journal, now, at("2012-01-01", "00:00"), now) }
        val reviseMs = elapsed { SelfModel.revise(pack, journal, corrected, now) }
        val started = System.nanoTime()
        val first = SelfModel.read(pack, journal, now)
        val readMs = (System.nanoTime() - started) / 1_000_000
        System.gc()
        val after = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()
        println("P8b perf activites=$count debriefMs=$debriefMs weekMs=$weekMs longMs=$longMs reviseMs=$reviseMs readMs=$readMs memoireDeltaOctets=${after - before}")
        val second = SelfModel.read(pack, journal, now)
        assertEquals(first, second)
        val shuffled = SelfModel.read(pack, journal.copy(input = journal.input.copy(activities = activities.reversed())), now)
        assertEquals(first.findings, shuffled.findings)
        assertEquals(count, first.inventory.usable.first { it.kind == "activities_observed" }.count)
        assertTrue(debriefMs >= 0 && weekMs >= 0 && longMs >= 0 && reviseMs >= 0)
        assertFalse(first.persisted)
        assertFalse(first.writes)
        assertTrue(first.suggestions.all { !it.executes })
    }

    private fun elapsed(block: () -> Unit): Long {
        val started = System.nanoTime()
        block()
        return (System.nanoTime() - started) / 1_000_000
    }

    private fun period(label: String, days: Int, protocol: String, unit: String, confounders: Set<String>, points: Int, organization: String) =
        ObservedPeriod(label, 0, days * day, protocol, unit, "Europe/Paris", confounders, points, organization)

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
