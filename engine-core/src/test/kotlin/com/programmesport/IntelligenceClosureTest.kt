package com.programmesport

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Finalisation. Même journal synthétique pour la chaîne, les charges, les restrictions et la cohérence.
 * Aucune donnée personnelle.
 */
class IntelligenceClosureTest {
    private val pack = ContentPack.load()
    private val paris = ZoneId.of("Europe/Paris")
    private val sunday = at("2026-11-08", "10:00")

    @Test fun chaineChargesRestrictionsEtCoherence() {
        SelfMemory.clear()
        val journal = week()
        val started = System.nanoTime()
        val chapter = SelfModel.sundayChapter(pack, journal, sunday)
        val firstMs = (System.nanoTime() - started) / 1_000_000
        val again = System.nanoTime()
        val cached = SelfModel.sundayChapter(pack, journal, sunday)
        val secondMs = (System.nanoTime() - again) / 1_000_000
        println("P8final sundayChapter firstMs=$firstMs secondMs=$secondMs chapterHits=${SelfMemory.chapterHits} chapterMisses=${SelfMemory.chapterMisses}")
        assertEquals(1, SelfMemory.chapterMisses)
        assertEquals(1, SelfMemory.chapterHits)
        assertTrue(secondMs <= firstMs)
        assertEquals(chapter.closure.sourceDigest, cached.closure.sourceDigest)

        val closure = chapter.closure
        assertFalse(closure.executable)
        assertFalse(closure.stale)
        assertNull(closure.staleMotive)
        assertEquals(
            listOf("JOURNAL", "ANALYSIS", "RECOMMENDATION", "COMPARISON", "PROPOSITION", "INTENT", "VALIDATION"),
            closure.stages.map { it.name },
        )
        assertEquals("NOT_REQUESTED", closure.stages.first { it.name == "COMPARISON" }.motive)
        assertEquals("NOT_A_P4_COMMAND", closure.stages.first { it.name == "VALIDATION" }.motive)
        assertFalse(closure.compromise.compositeScore)
        assertTrue(closure.compromise.proseFr.contains("Aucun score"))
        assertEquals(listOf("course", "jambes"), closure.compromise.fates.map { it.goalId })
        assertTrue(closure.compromise.fates.all { it.fate in setOf("SERVED", "REDUCED", "DEFERRED") })
        assertTrue(closure.loads.none { it.inferredFromOtherExercise })
        assertTrue(closure.loads.filter { it.place == "EXCLUDED" && it.exerciseId == "squat" }.all {
            it.bodyweight && it.kilograms == null && it.origin == "COACH_STEP" && it.reason == "BODYWEIGHT_PRESCRIBED" && it.kindFr == "poids du corps"
        })
        val planned = closure.loads.single { it.place == "TOMORROW" && it.exerciseId == "back_squat" }
        assertEquals(70.0, planned.kilograms)
        assertEquals("PLANNED_TARGET", planned.origin)
        assertEquals("barre, charge totale", planned.kindFr)
        assertEquals("REUSED_FROM_THIS_STEP", planned.reason)
        assertTrue(closure.loads.none { it.exerciseId == "squat" && it.kilograms == 70.0 })
        assertTrue(closure.runs.all { it.paceUnit == "s/km" })
        assertTrue(closure.runs.filter { it.kind == "EASY" }.all { it.paceLowSecondsPerKm != null })
        assertTrue(closure.runs.filter { it.kind == "HYBRID_STATION" }.all { it.planId.contains("hyrox") })
        assertTrue(closure.sports.all { it.recordedOnce && !it.countedAsSecondSport })
        assertEquals(setOf("strength", "run"), closure.sports.map { it.sport }.toSet())
        assertFalse(closure.globalLoad.missingIsZero)
        assertFalse(closure.globalLoad.claimedAsObservation)
        assertEquals(EpistemicNature.DEDUCTION, closure.globalLoad.nature)
        assertTrue(closure.progressionGuards.any { it.code == "PAIN_DOES_NOT_REWRITE" && it.applies })
        assertFalse(closure.restrictions.inventedSubstitute)
        assertTrue(closure.restrictions.beforeDeclaration.contains("avant"))
        assertTrue(chapter.facts.exercises.any { it.eventId == "back_squat" })
        assertTrue(closure.cross.all { it.ok })
        assertEquals(
            listOf("accept_week", "refuse_week", "compare_hypotheses", "modify_constraint", "restore_previous_week"),
            closure.missingP4.map { it.capability },
        )
        assertTrue(closure.missingP4.all { it.contractFr.isNotBlank() })
        assertTrue(closure.copilotNoteFr.contains("ca9995f2"))
        assertTrue(closure.copilotNoteFr.contains("TomorrowPreview.loads"))
        assertFalse(chapter.writes)
        assertEquals(journal, week())

        val moved = journal.copy(input = journal.input.copy(activities = journal.input.activities.map { activity ->
            if (activity.id == "dans-la-semaine") activity.copy(at = at("2026-10-20", "18:00")) else activity
        }))
        val stale = WeekClosure.recheck(closure, pack, moved, sunday)
        assertTrue(stale.stale)
        assertFalse(stale.executable)
        assertEquals("JOURNAL_CHANGED", stale.staleMotive)
        val reread = SelfModel.sundayChapter(pack, moved, sunday)
        assertEquals(1, reread.facts.recordedActivities)
        assertEquals(listOf("run"), reread.closure.sports.map { it.sport })
        assertFalse(reread.closure.stale)
    }

    @Test fun revisionsRecalculeesDepuisLeJournal() {
        val base = SelfJournal(Input(emptyList(), listOf(goal("jambes", "legs", 1.0)), emptyList(), emptyList(), Settings(timeZoneId = "Europe/Paris", coachMaxMinutes = 75, weeklyMinutes = mapOf(1 to 45))))
        val lighter = base.copy(input = base.input.copy(settings = base.input.settings.copy(weeklyMinutes = mapOf(1 to 30), coachMaxMinutes = 40)))
        val codes = RevisionMotives.between(base, lighter).map { it.code }
        assertTrue(codes.contains("AVAILABILITY_REDUCED"))
        assertTrue(codes.contains("LIGHTER_WEEK"))
        val withClub = base.copy(engagements = listOf(SportEngagement("judo", "Judo", "judo", SportEngagement.Recurrence.RECURRENT, dayIso = 3, startMinute = 19 * 60, minutes = 90, zoneId = "Europe/Paris")))
        assertTrue(RevisionMotives.between(base, withClub).any { it.code == "CLUB_ADDED" })
        val priority = base.copy(input = base.input.copy(goals = listOf(goal("jambes", "legs", 3.0))))
        assertTrue(RevisionMotives.between(base, priority).any { it.code == "PRIORITY_CHANGED" })
        val removed = base.copy(input = base.input.copy(goals = emptyList()))
        assertTrue(RevisionMotives.between(base, removed).any { it.code == "GOAL_REMOVED" })
        val restricted = base.copy(input = base.input.copy(pain = listOf(Pain("p", "genou", "droit", 2, 0L, "squat", setOf("no_deep_squat")))))
        assertTrue(RevisionMotives.between(base, restricted).any { it.code == "RESTRICTION_DECLARED" })
        val planned = Activity("seance", "strength", sunday, "Europe/Paris", sources = listOf(Source(Origin.MANUAL, "synthétique", "seance", 0, SourceDataDomain.USER_FILE)), state = ActivityState.PLANNED)
        val refused = base.copy(input = base.input.copy(activities = listOf(planned.copy(state = ActivityState.CANCELLED))))
        val withPlanned = base.copy(input = base.input.copy(activities = listOf(planned)))
        assertTrue(RevisionMotives.between(withPlanned, refused).any { it.code == "SESSION_REFUSED" })
        assertTrue(RevisionMotives.between(base, base).isEmpty())
    }

    @Test fun genreDeCourseEtCharge() {
        assertEquals("EASY", WeekClosure.runKind("easy_run", "run", "run"))
        assertEquals("LONG", WeekClosure.runKind("long_run", "run", "run"))
        assertEquals("INTERVAL", WeekClosure.runKind("intervals", "run", "run"))
        assertEquals("RECOVERY", WeekClosure.runKind("recovery_run", "run", "run"))
        assertEquals("TEST", WeekClosure.runKind("run_test", "run", "run"))
        assertEquals("SUSTAINED", WeekClosure.runKind("tempo", "run", "run"))
        assertEquals("HYBRID_STATION", WeekClosure.runKind("custom-hyrox-jambes", "hyrox", "run"))
        assertEquals("NOT_A_RUN", WeekClosure.runKind("legs", "strength", "squat"))
        assertEquals("barre, charge totale", WeekClosure.kindFr("BAR_TOTAL"))
        assertEquals("haltères, kg par main", WeekClosure.kindFr("PAIR"))
        assertEquals("résistance inconnue", WeekClosure.kindFr("BAND"))
        assertEquals("lest ajouté au poids du corps", WeekClosure.kindFr("BODYWEIGHT_PLUS"))
    }

    private fun week(): SelfJournal {
        val activities = listOf(
            Activity(
                "avant", "strength", at("2026-08-01", "18:00"), "Europe/Paris", duration = 1_800,
                sources = manual("avant"),
                sets = listOf(SetResult("set-avant", "st", "back_squat", Block.MAIN, 1, at("2026-08-01", "18:10"), Load(LoadKind.BAR_TOTAL, 50.0, tare = 20.0), reps = 5, techniqueOk = true)),
            ),
            Activity(
                "dans-la-semaine", "strength", at("2026-11-02", "18:00"), "Europe/Paris", duration = 1_800,
                sources = manual("dans-la-semaine"),
                sets = listOf(SetResult("set-semaine", "st", "back_squat", Block.MAIN, 1, at("2026-11-02", "18:10"), Load(LoadKind.BAR_TOTAL, 60.0, tare = 20.0), reps = 5, techniqueOk = true)),
            ),
            Activity("course", "run", at("2026-11-04", "07:30"), "Europe/Paris", duration = 1_800, distanceM = 5_000.0, sources = manual("course")),
            Activity(
                "demain", "strength", at("2026-11-09", "18:00"), "Europe/Paris", duration = 2_400,
                sources = manual("demain"), state = ActivityState.PLANNED,
                targets = listOf(Step("demain-main", "back_squat", Block.MAIN, 5, reps = 5, load = Load(LoadKind.BAR_TOTAL, 70.0, "bar20", 20.0), rest = 180, instruction = "Barre sur le dos.", purpose = "Force.")),
            ),
        )
        return SelfJournal(
            Input(
                activities,
                listOf(goal("jambes", "legs", 1.0), goal("course", "run", 0.5)),
                listOf(Pain("genou", "genou", "droit", 2, at("2026-09-12", "08:00"), "squat", setOf("no_deep_squat"))),
                listOf(Equipment("bar20", "Barre", LoadKind.BAR_TOTAL, listOf(50.0, 60.0, 70.0), tare = 20.0, confirmed = true)),
                Settings(timeZoneId = "Europe/Paris", easyPace = 390, coachMaxMinutes = 75, weeklyMinutes = mapOf(1 to 45)),
            ),
            observations = listOf(Observation("poids", "weight", 80.0, "kg", at("2026-11-03", "07:00"), "Europe/Paris", Source(Origin.MEASURED, "synth", null, at("2026-11-03", "07:00"), SourceDataDomain.HEALTH))),
            engagements = listOf(SportEngagement("judo", "Judo", "judo", SportEngagement.Recurrence.RECURRENT, dayIso = 3, startMinute = 19 * 60, minutes = 90, zoneId = "Europe/Paris")),
        )
    }

    private fun goal(id: String, quality: String, priority: Double) =
        Goal(id, "Objectif $id", quality, quality, null, "qualité", priority, sunday + 40L * 86_400_000L, GoalStatus.ACTIVE, sunday, sunday)

    private fun manual(id: String) = listOf(Source(Origin.MANUAL, "synthétique", id, 0, SourceDataDomain.USER_FILE))

    private fun at(date: String, time: String): Long =
        ZonedDateTime.of(LocalDate.parse(date), LocalTime.parse(time), paris).toInstant().toEpochMilli()
}
