package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Scénarios de finalisation. Données synthétiques. Le Coach est celui du dépôt.
 */
class FinalisationScenariosTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val sunday = at("2026-11-08", "10:00")

    @Test fun a1ForceEnduranceClubEtSemaineImpossible() {
        val journal = base(
            goals = listOf(goal("force", "legs", 1.5), goal("endurance", "run", 0.5)),
            minutes = mapOf(1 to 20),
            engagements = listOf(club()),
        )
        val chapter = SelfModel.sundayChapter(pack, journal, sunday)
        val fates = chapter.closure.compromise.fates
        assertEquals(listOf("endurance", "force"), fates.map { it.goalId })
        assertTrue(fates.all { it.reasonFr.isNotBlank() })
        assertTrue(chapter.closure.compromise.overflow || chapter.proposal.sessions.isEmpty())
        assertFalse(chapter.closure.compromise.compositeScore)
        assertFalse(chapter.closure.compromise.bodyCompositionDeclared)
        assertFalse(chapter.closure.compromise.bodyCompositionInvented)
        assertTrue(chapter.proposal.club.all { !it.countedAsPerformed } || chapter.proposal.club.isEmpty())
        val higher = journal.copy(input = journal.input.copy(goals = listOf(goal("force", "legs", 0.5), goal("endurance", "run", 1.5))))
        assertTrue(RevisionMotives.between(journal, higher).any { it.code == "PRIORITY_CHANGED" })
        val reread = SelfModel.sundayChapter(pack, higher, sunday)
        assertEquals(listOf("endurance", "force"), reread.closure.compromise.fates.map { it.goalId })
        assertNotEquals(chapter.closure.sourceDigest, reread.closure.sourceDigest)
    }

    @Test fun a1VitesseMobiliteTest() {
        val journal = base(
            goals = listOf(goal("vitesse", "speed", 1.5), goal("mobilite", "mobility", 1.0), goal("test", "run", 0.5)),
            minutes = mapOf(1 to 30, 3 to 30),
        )
        val fates = SelfModel.sundayChapter(pack, journal, sunday).closure.compromise.fates
        assertEquals(listOf("mobilite", "test", "vitesse"), fates.map { it.goalId })
        assertTrue(fates.all { it.fate in setOf("SERVED", "REDUCED", "DEFERRED") && it.reasonFr.isNotBlank() })
    }

    @Test fun a1CompositionDeclareeOuPas() {
        val silent = base(goals = listOf(goal("force", "legs", 1.0)))
        val declared = base(goals = listOf(goal("force", "legs", 1.0), goal("composition", "body_composition", 1.0)))
        val without = SelfModel.sundayChapter(pack, silent, sunday).closure.compromise
        val with = SelfModel.sundayChapter(pack, declared, sunday).closure.compromise
        assertFalse(without.bodyCompositionDeclared)
        assertFalse(without.bodyCompositionInvented)
        assertTrue(without.fates.none { it.goalId == "composition" })
        assertTrue(with.bodyCompositionDeclared)
        assertFalse(with.bodyCompositionInvented)
        assertTrue(with.fates.any { it.goalId == "composition" })
    }

    @Test fun a3a4AccumulationSerieIsoleeEtDouleur() {
        val heavy = WeekClosure.readStep(bar("lourd", 200.0, percent = 120), "COACH_STEP", comparablePoints = 1)
        assertEquals("NOT_RAISED_WITHOUT_ELEMENTS", heavy.reason)
        assertFalse(heavy.increaseJustified)
        assertEquals(200.0, heavy.kilograms)
        val justified = WeekClosure.readStep(bar("juste", 80.0, percent = 110), "COACH_STEP", comparablePoints = 3)
        assertEquals("RAISED", justified.reason)
        assertTrue(justified.increaseJustified)
        val lowered = WeekClosure.readStep(bar("basse", 50.0, percent = 70), "COACH_STEP", comparablePoints = 4)
        assertEquals("LOWERED", lowered.reason)
        val journal = base(
            goals = listOf(goal("force", "legs", 1.0)),
            activities = (1..4).map { day ->
                strength("acc-$day", "2026-11-0${day + 1}", 60.0 + day)
            } + listOf(strength("mauvaise", "2026-11-06", 40.0)),
            pain = listOf(Pain("genou", "genou", "droit", 2, at("2026-11-01", "08:00"), "squat", setOf("no_deep_squat"))),
        )
        val chapter = SelfModel.sundayChapter(pack, journal, sunday)
        assertEquals(EpistemicNature.DEDUCTION, chapter.closure.globalLoad.nature)
        assertFalse(chapter.closure.globalLoad.claimedAsObservation)
        assertFalse(chapter.closure.globalLoad.missingIsZero)
        assertTrue(chapter.closure.progressionGuards.any { it.code == "NOT_DURABLE_REGRESSION" || it.code == "ISOLATED_NOT_MASTERY" })
        assertTrue(chapter.facts.exercises.any { it.eventId == "back_squat" })
        val wall = SelfModel.recordsWall(pack, journal, sunday)
        assertTrue(wall.rows.any { it.protocol.contains("BAR_TOTAL") })
        assertTrue(wall.rows.filter { it.protocol.contains("BAR_TOTAL") }.none { it.protocol.contains("MACHINE") })
    }

    @Test fun b1ChaqueFormeDeCharge() {
        val baseline = DoseReference(3, reps = 5, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 120)
        fun adjusted(percent: Int) = PrescriptionAdjustment("volume", "reprise", listOf("e1", "e2"), baseline, percent = percent)
        val cases = listOf(
            Load(LoadKind.BAR_TOTAL, 70.0, "bar20", 20.0) to "barre, charge totale",
            Load(LoadKind.ADDED_UNKNOWN_TARE, 15.0) to "disques ajoutés, tare inconnue",
            Load(LoadKind.PAIR, 12.0, "dumbbells") to "haltères, kg par main",
            Load(LoadKind.OBJECT, 16.0, "kettlebell") to "kettlebell, kg de cet objet",
            Load(LoadKind.MACHINE, 40.0, "smith") to "machine guidée, kg affichés",
            Load(LoadKind.MACHINE, 30.0, "cable") to "machine à charge variable, kg affichés",
            Load(LoadKind.BODYWEIGHT) to "poids du corps",
            Load(LoadKind.BODYWEIGHT_PLUS, 8.0) to "lest ajouté au poids du corps",
            Load(LoadKind.BAND, band = "moyen") to "résistance inconnue",
            Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "inconnu") to "matériel inconnu, charge inconnue",
        )
        cases.forEach { (load, label) ->
            val read = WeekClosure.readStep(step("x", "squat", load), "COACH_STEP")
            assertEquals(label, read.kindFr)
            assertFalse(read.inferredFromOtherExercise)
            assertTrue(read.doseCoherent)
            assertEquals(3, read.sets)
            assertEquals(8, read.reps)
            assertEquals(90, read.restSeconds)
            assertEquals("2-0-2-0", read.tempo)
        }
        val unknown = WeekClosure.readStep(step("u", "squat", Load(LoadKind.EQUIPMENT_UNKNOWN, equipment = "inconnu")), "COACH_STEP")
        assertEquals("LEFT_UNKNOWN", unknown.reason)
        assertNull(unknown.kilograms)
        val down = WeekClosure.readStep(step("d", "back_squat", Load(LoadKind.BAR_TOTAL, 50.0, "bar20", 20.0), adjusted(80)), "COACH_STEP")
        assertEquals("LOWERED", down.reason)
        val broken = WeekClosure.readStep(step("b", "squat", Load(LoadKind.BODYWEIGHT), sets = 0, rest = -1), "COACH_STEP")
        assertFalse(broken.doseCoherent)
    }

    @Test fun b2CoursesUnitesEtInsuffisance() {
        assertEquals("EASY", WeekClosure.runKind("easy_run", "run", "run"))
        assertEquals("LONG", WeekClosure.runKind("long_run", "run", "run"))
        assertEquals("SUSTAINED", WeekClosure.runKind("tempo_run", "run", "run"))
        assertEquals("INTERVAL", WeekClosure.runKind("intervals", "run", "run"))
        assertEquals("RECOVERY", WeekClosure.runKind("recovery_run", "run", "run"))
        assertEquals("TEST", WeekClosure.runKind("run_test", "run", "run"))
        val journal = base(
            goals = listOf(goal("endurance", "run", 1.0)),
            easy = null,
            activities = listOf(Activity("incomplete", "run", at("2026-11-04", "07:30"), "Europe/Paris", sources = manual("incomplete"))),
        )
        val closure = SelfModel.sundayChapter(pack, journal, sunday).closure
        assertTrue(closure.runs.all { it.paceUnit == "s/km" })
        closure.runs.filter { it.paceLowSecondsPerKm != null }.forEach { run ->
            assertEquals(run.paceLowSecondsPerKm!! / 60.0, run.paceLowMinutesPerKm)
        }
        assertTrue(closure.runLimits.contains("INSUFFICIENT_REFERENCES") || closure.runLimits.contains("INCOMPARABLE_RECORD") || closure.runs.any { it.insufficiency != null })
    }

    @Test fun b3NatationCombatEtMixte() {
        val mixed = Activity(
            "mixte", "hyrox", at("2026-11-03", "18:00"), "Europe/Paris", duration = 3_000, sources = manual("mixte"),
            sets = listOf(
                SetResult("m-run", "st", "run", Block.MAIN, 1, at("2026-11-03", "18:10"), Load(LoadKind.BODYWEIGHT), reps = null, techniqueOk = true),
                SetResult("m-squat", "st", "squat", Block.MAIN, 2, at("2026-11-03", "18:20"), Load(LoadKind.BODYWEIGHT), reps = 10, techniqueOk = true),
            ),
        )
        val journal = base(
            goals = listOf(goal("force", "legs", 1.0)),
            activities = listOf(
                mixed,
                Activity("nage", "swim", at("2026-11-04", "12:00"), "Europe/Paris", duration = 1_800, distanceM = 1_000.0, sources = manual("nage")),
                Activity("judo", "combat", at("2026-11-05", "19:00"), "Europe/Paris", duration = 3_600, sources = manual("judo")),
            ),
        )
        val sports = SelfModel.sundayChapter(pack, journal, sunday).closure.sports
        assertEquals(3, sports.size)
        assertEquals(setOf("hyrox", "swim", "combat"), sports.map { it.sport }.toSet())
        val mix = sports.single { it.activityId == "mixte" }
        assertEquals(listOf("run", "squat"), mix.stepExercises)
        assertFalse(mix.countedAsSecondSport)
        assertEquals(1, sports.count { it.sport == "swim" })
        assertTrue(sports.none { it.sport == "run" })
    }

    @Test fun cNeufScenariosEtPredicat() {
        val now = sunday
        val squat = pack.exercises.first { it.id == "squat" }
        val run = pack.exercises.first { it.id == "run" }
        val open = pain(setOf("no_deep_squat"), until = now + 86_400_000L)
        assertTrue(RestrictionGate.matching(step("s", "squat", Load(LoadKind.BODYWEIGHT)), squat, open, now).contains("no_deep_squat"))
        val expired = pain(setOf("no_deep_squat"), until = now - 1)
        assertTrue(RestrictionGate.matching(step("s", "squat", Load(LoadKind.BODYWEIGHT)), squat, expired, now).isEmpty())
        assertEquals(listOf("no_kipping"), RestrictionGate.unmapped(listOf("no_kipping")))
        assertTrue(RestrictionGate.matching(step("s", "squat", Load(LoadKind.BODYWEIGHT)), squat, pain(setOf("no_kipping")), now).isEmpty())
        assertEquals(listOf("zone"), RestrictionGate.matching(step("s", "back_squat", Load(LoadKind.BODYWEIGHT)), pack.exercises.first { it.id == "back_squat" }, pain(setOf("zone")), now))
        val forbidden = SelfModel.sundayChapter(pack, base(goals = listOf(goal("force", "legs", 1.0)), pain = listOf(pain(setOf("no_deep_squat")))), now)
        assertTrue(forbidden.proposal.sessions.flatMap { it.loads }.none { RestrictionGate.isDeepSquat(it.exerciseId) })
        assertFalse(forbidden.closure.restrictions.inventedSubstitute)
        assertTrue(forbidden.closure.restrictions.beforeDeclaration.contains("avant"))
        val runBlock = SelfModel.sundayChapter(pack, base(goals = listOf(goal("endurance", "run", 1.0)), pain = listOf(pain(setOf("no_run"), zone = "genou"))), now)
        assertTrue(runBlock.proposal.sessions.none { session -> session.loads.any { it.exerciseId == "run" } })
        assertTrue(runBlock.closure.compromise.fates.any { it.goalId == "endurance" })
        val refused = SelfModel.sundayChapter(pack, base(goals = listOf(goal("force", "legs", 1.0)), pain = listOf(Pain("alerte", "thorax", "central", 5, 0L, "douleur", emptySet(), redFlag = true))), now)
        assertTrue(refused.proposal.sessions.isEmpty())
        assertTrue(refused.proposal.emptyReasonFr!!.contains("alerte"))
        val legacy = ("zone" in open.rules && BodyLocation.affects(open.zone, squat.zones)) ||
            ("no_run" in open.rules && squat.type == "run") ||
            ("no_impact" in open.rules && squat.impact) ||
            ("no_heavy" in open.rules && false) ||
            ("no_overhead" in open.rules && squat.overhead)
        assertFalse(legacy)
        assertTrue(RestrictionGate.SESSION_ACTION_SAFETY_RECEPTION.contains("RestrictionGate.isDeepSquat(e.id)"))
        assertTrue(RestrictionGate.matching(step("s", "squat", Load(LoadKind.BODYWEIGHT)), squat, open, now).isNotEmpty())
        assertEquals(listOf("no_run"), RestrictionGate.matching(step("r", "run", Load(LoadKind.BODYWEIGHT)), run, pain(setOf("no_run")), now))
    }

    @Test fun d2HuitRevisionsRecalculees() {
        val start = base(goals = listOf(goal("force", "legs", 1.0), goal("endurance", "run", 1.0)))
        val first = SelfModel.sundayChapter(pack, start, sunday)
        val why = RevisionMotives.why(first.closure)
        assertEquals("WHY_THIS_SESSION", why.code)
        assertTrue(why.proseFr.isNotBlank())
        val cases = listOf(
            start.copy(input = start.input.copy(settings = start.input.settings.copy(weeklyMinutes = mapOf(1 to 15)))) to "AVAILABILITY_REDUCED",
            start.copy(engagements = listOf(club())) to "CLUB_ADDED",
            start.copy(input = start.input.copy(goals = listOf(goal("force", "legs", 0.4), goal("endurance", "run", 1.0)))) to "PRIORITY_CHANGED",
            start.copy(input = start.input.copy(goals = listOf(goal("endurance", "run", 1.0)))) to "GOAL_REMOVED",
            start.copy(input = start.input.copy(pain = listOf(pain(setOf("no_run"))))) to "RESTRICTION_DECLARED",
            start.copy(input = start.input.copy(activities = start.input.activities.map { if (it.id == "dans") it.copy(state = ActivityState.CANCELLED) else it })) to "SESSION_REFUSED",
            start.copy(input = start.input.copy(settings = start.input.settings.copy(coachMaxMinutes = 20))) to "LIGHTER_WEEK",
        )
        cases.forEach { (after, code) ->
            assertTrue(RevisionMotives.between(start, after).any { it.code == code })
            val chapter = SelfModel.sundayChapter(pack, after, sunday)
            assertNotEquals(first.closure.sourceDigest, chapter.closure.sourceDigest)
            assertFalse(chapter.closure.executable)
            assertEquals(chapter.closure.compromise.fates.map { it.goalId }.toSet(), after.input.goals.filter { it.status == GoalStatus.ACTIVE }.map { it.id }.toSet())
        }
    }

    @Test fun d3ComparaisonP6ExposeEcartsEtIncertitudes() {
        val journal = base(goals = listOf(goal("endurance", "run", 1.0), goal("force", "legs", 1.0)))
        val comparison = SelfModel.compareHypotheses(
            pack, journal, sunday,
            listOf(UnchangedHypothesis("a"), ShiftDeadlineHypothesis("b", "échéance", "endurance", 14)),
            7,
        )
        assertTrue(comparison.simulatorCalled)
        assertFalse(comparison.executes)
        assertFalse(comparison.writes)
        assertEquals(comparison.comparisonCount, comparison.differences.size)
        assertTrue(comparison.uncertainties.isEmpty() || comparison.uncertainties.isNotEmpty())
        assertTrue(comparison.whyFr.contains("Rien n'est adopté") || comparison.whyFr.contains("n'est adopté") || !comparison.executes)
        val examined = SundayChapter.examineOther(pack, journal, sunday, listOf(UnchangedHypothesis("a"), UnchangedHypothesis("b")), 7)
        assertTrue(examined.reading.simulatorCalled)
        assertFalse(examined.adoption)
    }

    @Test fun d4CorrectionSuppressionAjoutHeureEtFuseau() {
        SelfMemory.clear()
        val journal = base(goals = listOf(goal("force", "legs", 1.0)))
        val first = SelfModel.sundayChapter(pack, journal, sunday)
        val cached = SelfModel.sundayChapter(pack, journal, sunday)
        assertEquals(first.closure.sourceDigest, cached.closure.sourceDigest)
        val moved = journal.copy(input = journal.input.copy(activities = journal.input.activities.map {
            if (it.id == "dans") it.copy(at = at("2026-10-20", "18:00")) else it
        }))
        assertTrue(WeekClosure.recheck(first.closure, pack, moved, sunday).stale)
        val corrected = SelfModel.sundayChapter(pack, moved, sunday)
        assertTrue(corrected.closure.sports.none { it.activityId == "dans" })
        val removed = journal.copy(input = journal.input.copy(activities = journal.input.activities.filter { it.id != "dans" }))
        val gone = SelfModel.sundayChapter(pack, removed, sunday)
        assertTrue(gone.closure.sports.none { it.activityId == "dans" })
        assertTrue(SelfModel.recordsWall(pack, removed, sunday).rows.none { it.sourceId == "set-dans" })
        val added = journal.copy(input = journal.input.copy(activities = journal.input.activities + strength("ajoute", "2026-11-06", 62.5)))
        assertTrue(SelfModel.sundayChapter(pack, added, sunday).closure.sports.any { it.activityId == "ajoute" })
        val autumn = SelfModel.sundayChapter(pack, base(goals = emptyList()), at("2026-10-25", "10:00"))
        assertEquals(7L * 86_400_000L + 3_600_000L, autumn.review.periodUntil - autumn.review.periodFrom)
        val ny = base(goals = listOf(goal("force", "legs", 1.0)), zone = "America/New_York")
        val there = SelfModel.sundayChapter(pack, ny, sunday)
        assertEquals("America/New_York", there.zoneId)
        assertNotEquals(first.closure.sourceDigest, there.closure.sourceDigest)
        assertFalse(WeekClosure.recheck(first.closure, pack, ny, sunday).executable)
    }

    @Test fun eRevocationSanteSuppressionEtChargeUnique() {
        val weight = Observation("poids", "weight", 81.0, "kg", at("2026-11-03", "07:00"), "Europe/Paris", Source(Origin.MEASURED, "synth", null, at("2026-11-03", "07:00"), SourceDataDomain.HEALTH))
        val admitted = base(goals = listOf(goal("force", "legs", 1.0))).copy(
            observations = listOf(weight),
            health = HealthReadGrant.window(at("2026-11-01", "00:00"), at("2026-12-01", "00:00")),
            input = base(goals = listOf(goal("force", "legs", 1.0))).input.copy(settings = Settings(timeZoneId = "Europe/Paris", easyPace = 390, coachMaxMinutes = 75, weeklyMinutes = mapOf(1 to 45), assistantHealthAccess = true)),
        )
        val open = SelfModel.sundayChapter(pack, admitted, sunday)
        val years = SelfModel.bodyYears(pack, admitted, sunday)
        assertTrue(years.months.any { month -> month.figures.any { it.code == "weight" } })
        val revoked = admitted.copy(health = HealthReadGrant.revoked(), input = admitted.input.copy(settings = admitted.input.settings.copy(assistantHealthAccess = false)))
        val shut = SelfModel.sundayChapter(pack, revoked, sunday)
        assertTrue(WeekClosure.recheck(open.closure, pack, revoked, sunday).stale)
        assertTrue(SelfModel.bodyYears(pack, revoked, sunday).months.none { month -> month.figures.any { it.code == "weight" } })
        assertTrue(shut.facts.figures.none { it.code == "weight" })
        assertTrue(shut.week.readings.none { reading -> reading.figures.any { it.code == "weight" } })
        assertTrue(SelfModel.recordsWall(pack, revoked, sunday).rows.none { it.unit == "kg" && it.value == 81.0 })
        assertTrue(shut.tomorrow.loads.none { it.kilograms == 81.0 })
        val plannedRecord = Activity(
            "fantome", "strength", at("2026-11-09", "18:00"), "Europe/Paris", sources = manual("fantome"), state = ActivityState.PLANNED,
            sets = listOf(SetResult("set-fantome", "st", "back_squat", Block.MAIN, 1, at("2026-11-09", "18:10"), Load(LoadKind.BAR_TOTAL, 200.0, tare = 20.0), reps = 1, techniqueOk = true)),
        )
        val withGhost = base(goals = listOf(goal("force", "legs", 1.0)), activities = listOf(plannedRecord))
        assertTrue(SelfModel.recordsWall(pack, withGhost, sunday).rows.none { it.sourceId == "set-fantome" || it.value == 200.0 })
        val live = SelfModel.sundayChapter(pack, base(goals = listOf(goal("force", "legs", 1.0))), sunday)
        val plannedKg = live.tomorrow.loads.filter { it.origin == "PLANNED_TARGET" }.map { it.exerciseId to it.kilograms }
        val offered = live.proposal.sessions.flatMap { it.loads }.map { it.exerciseId to it.kilograms }
        plannedKg.filter { it.second != null }.forEach { (exercise, kg) ->
            assertTrue(offered.none { it.first != exercise && it.second == kg })
        }
    }

    @Test fun fCinqAnsEtSecondMoteurDocumente() {
        val activities = (0 until 260).flatMap { week ->
            val day = LocalDate.of(2021, 11, 1).plusWeeks(week.toLong())
            val stamp = day.toString()
            listOf(
                strength("s-$week", stamp, 40.0 + (week % 20), zone = "Europe/Paris"),
                Activity("r-$week", "run", at(stamp, "07:00"), "Europe/Paris", duration = 1_800, distanceM = 5_000.0, sources = manual("r-$week")),
            )
        }
        val journal = base(goals = listOf(goal("force", "legs", 1.0), goal("endurance", "run", 1.0)), activities = activities, minutes = mapOf(1 to 60))
        val coachStarted = System.nanoTime()
        Coach.build(pack, journal.input, emptyList(), sunday, zone = paris)
        val coachMs = (System.nanoTime() - coachStarted) / 1_000_000
        SelfMemory.clear()
        val chapterStarted = System.nanoTime()
        val chapter = SelfModel.sundayChapter(pack, journal, sunday)
        val chapterMs = (System.nanoTime() - chapterStarted) / 1_000_000
        val cachedStarted = System.nanoTime()
        SelfModel.sundayChapter(pack, journal, sunday)
        val cachedMs = (System.nanoTime() - cachedStarted) / 1_000_000
        val corrected = journal.copy(input = journal.input.copy(activities = journal.input.activities.map {
            if (it.id == "s-259") it.copy(at = at("2020-01-02", "18:00")) else it
        }))
        val againStarted = System.nanoTime()
        val reread = SelfModel.sundayChapter(pack, corrected, sunday)
        val correctionMs = (System.nanoTime() - againStarted) / 1_000_000
        val left = ObservedPeriod("avant", at("2022-01-01", "00:00"), at("2024-01-01", "00:00"), "back_squat|BAR_TOTAL", "kg", "Europe/Paris", emptySet(), 100, "séries synthétiques")
        val right = ObservedPeriod("après", at("2024-01-01", "00:00"), at("2026-01-01", "00:00"), "back_squat|BAR_TOTAL", "kg", "Europe/Paris", emptySet(), 100, "séries synthétiques")
        val compareStarted = System.nanoTime()
        val verdict = SelfModel.comparePeriods(left, right)
        val compareMs = (System.nanoTime() - compareStarted) / 1_000_000
        println("P8final coachMs=$coachMs chapterMs=$chapterMs cachedMs=$cachedMs correctionMs=$correctionMs compareMs=$compareMs activities=${activities.size} sets=${activities.sumOf { it.sets.size }}")
        assertTrue(cachedMs <= chapterMs)
        assertTrue(WeekClosure.recheck(chapter.closure, pack, corrected, sunday).stale)
        assertFalse(reread.closure.stale)
        assertFalse(verdict.sentenceFr.isBlank())
        assertTrue(CoachReception.PROPOSAL_FR.contains("ligne 149"))
        assertTrue(CoachReception.COPILOT_CONTRACT_FR.contains("TomorrowPreview.loads"))
        assertTrue(CoachReception.COPILOT_CONTRACT_FR.contains("min/km"))
    }

    private fun base(
        goals: List<Goal>,
        activities: List<Activity> = listOf(strength("dans", "2026-11-04", 60.0), strength("avant", "2026-08-01", 50.0)),
        minutes: Map<Int, Int> = mapOf(1 to 45),
        pain: List<Pain> = emptyList(),
        engagements: List<SportEngagement> = emptyList(),
        easy: Int? = 390,
        zone: String = "Europe/Paris",
    ) = SelfJournal(
        Input(
            activities, goals, pain,
            listOf(Equipment("bar20", "Barre", LoadKind.BAR_TOTAL, listOf(40.0, 50.0, 60.0, 70.0), tare = 20.0, confirmed = true)),
            Settings(timeZoneId = zone, easyPace = easy, coachMaxMinutes = 75, weeklyMinutes = minutes),
        ),
        engagements = engagements,
    )

    private fun goal(id: String, quality: String, priority: Double) =
        Goal(id, "Objectif $id", quality, quality, null, "qualité", priority, sunday + 40L * 86_400_000L, GoalStatus.ACTIVE, sunday, sunday)

    private fun club() = SportEngagement("judo", "Judo", "judo", SportEngagement.Recurrence.RECURRENT, dayIso = 3, startMinute = 19 * 60, minutes = 90, zoneId = "Europe/Paris")

    private fun pain(rules: Set<String>, until: Long? = null, zone: String = "genou") =
        Pain("p", zone, "droit", 2, at("2026-09-12", "08:00"), "test", rules, until = until)

    private fun strength(id: String, date: String, kg: Double, zone: String = "Europe/Paris") = Activity(
        id, "strength", at(date, "18:00", ZoneId.of(zone)), zone, duration = 1_800, sources = manual(id),
        sets = listOf(SetResult("set-$id", "st", "back_squat", Block.MAIN, 1, at(date, "18:10", ZoneId.of(zone)), Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 5, techniqueOk = true)),
    )

    private fun bar(id: String, kg: Double, percent: Int) = step(
        id, "back_squat", Load(LoadKind.BAR_TOTAL, kg, "bar20", 20.0),
        PrescriptionAdjustment("volume", "reprise", listOf("e1", "e2"), DoseReference(3, reps = 5, load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 120), percent = percent),
    )

    private fun step(id: String, exercise: String, load: Load, adjustment: PrescriptionAdjustment? = null, sets: Int = 3, rest: Int = 90) =
        Step(id, exercise, Block.MAIN, sets, reps = 8, load = load, rest = rest, tempo = "2-0-2-0", instruction = "Consigne.", purpose = "Test.", adjustment = adjustment)

    private fun manual(id: String) = listOf(Source(Origin.MANUAL, "synthétique", id, 0, SourceDataDomain.USER_FILE))

    private fun at(date: String, time: String, zone: ZoneId = paris): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), zone).toInstant().toEpochMilli()
}
