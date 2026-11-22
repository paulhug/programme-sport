package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class D41UltraMethodsTest {
    private val pack = ContentPack.load()
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val requirementId = "a0/energy.ultra_endurance"
    private val fields = mapOf("scope_id" to UltraRunning.SCOPE, "cycle_start" to "2026-10-26",
        "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false", "fatigue_current_week" to "false",
        "race_distance_m" to "165000", "race_duration_hours" to null)
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 180,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
    private fun <T> entry(kind: String, id: String, value: T, encode: (T) -> String) =
        Entry("revision-$id", id, kind, at - 1000, at - 1000, "UTC", encode(value))
    private fun fixture(minutes: Int): Pair<PathRequirement, PathFacts> {
        val goal = Goal("ultra-goal", "Finir la Diagonale des Fous", null, "free", null, "", 1.0, null,
            GoalStatus.ACTIVE, at - 1000, at - 1000, ambitionConfiguration = AmbitionConfiguration(
                "Finir la Diagonale des Fous", pack.version, AmbitionProtocols.packFingerprint(pack),
                listOf(AmbitionProtocolChoice(requirementId, conditions = fields))))
        val activity = Activity("real-run", "run", at - 86_400_000, "UTC", duration = minutes * 60L,
            rpe = 4.0, sources = emptyList())
        val entries = listOf(entry("settings", "settings", settings) { Codec.json.encodeToString(it) },
            entry("goal", goal.id, goal) { Codec.json.encodeToString(it) },
            entry("activity", activity.id, activity) { Codec.json.encodeToString(it) }) +
            pack.equipment.map { e -> entry("equipment", e.id, e.copy(confirmed = true)) { Codec.json.encodeToString(it) } }
        assertEquals(emptyList<String>(), Journal.validate(entries))
        val facts = AmbitionAdoption.facts(pack, entries, at).copy(understandingConfirmed = true)
        val selected = D41UltraMethods.selection(goal.id, "revision-${goal.id}", requirementId)
        return PathRequirement(requirementId, 0, selected, null, RequirementImportance.DETERMINING, "Déclaration volontaire") to facts
    }

    @Test fun realUltraPrerequisiteWithoutKnownWeeklySupportDoesNotInventAnySupportingRuns() {
        val (r, f) = fixture(180)
        val offer = D41UltraMethods.evaluate(r, f)
        assertTrue(offer.plans.isEmpty())
        assertTrue(offer.blockersFr.any { it.contains("soutien réellement connu") })
        assertEquals(PathSeal.ACCOMPANIED, offer.seal)
        assertEquals(MethodBasis.CANONICAL_DECLARATION, offer.method!!.basis)
        assertTrue(offer.method!!.protocolIds.isEmpty())
        assertTrue(f.journal.tests.isEmpty())
        assertTrue(D41UltraMethods.inputsAdmitted(offer.method!!, f))
        assertTrue(PathMethods.admits(offer.method!!)) // The canonical configuration and transaction-time placement are connected.
    }

    @Test fun missingNinetyMinutesReturnsTheRealExistingBaseWithoutCreatingAnUltraTest() {
        val (r, f) = fixture(45)
        val offer = D41UltraMethods.evaluate(r, f)
        assertFalse(offer.plans.isEmpty())
        val direct = RunningPrograms.build(pack, f.journal.input.copy(goals = listOf(offer.goal!!)), emptyList(), at, offer.goal!!.id)
        assertEquals(direct.plans, offer.plans)
        assertEquals(PathSeal.ACCOMPANIED, offer.seal)
        assertTrue(offer.declarationCriteriaFr.any { it.contains("90 min") })
        assertTrue(offer.plans.filter { it.sport == "run" }.all { p -> p.steps.filter { it.exercise == "run" }.sumOf { it.seconds!! * it.sets } == 45 * 60 })
        assertEquals(setOf("goal", "activity"), offer.sources.map { it.kind }.toSet())
    }

    @Test fun changedOrDeletedDeclarationsAndUnbackedActivitiesCannotAuthorizeAPlan() {
        val (r, f) = fixture(180)
        val changed = r.copy(selection = r.selection.copy(conditions = r.selection.conditions + ("declaration_revision" to "stale")))
        assertTrue(D41UltraMethods.evaluate(changed, f).plans.isEmpty())
        assertFalse(D41UltraMethods.inputsAdmitted(D41UltraMethods.descriptor(r.selection)!!,
            f.copy(journal = f.journal.copy(entries = f.journal.entries.filter { it.kind != "activity" }))))
        assertFalse(D41UltraMethods.inputsAdmitted(D41UltraMethods.descriptor(r.selection)!!,
            f.copy(journal = f.journal.copy(entries = f.journal.entries.map { if (it.kind == "goal") it.copy(deleted = true) else it }))))
        assertNull(D41UltraMethods.context(fields + ("fatigue_current_week" to "computed-low")))
        assertNull(D41UltraMethods.descriptor(r.selection.copy(conditions = r.selection.conditions + ("free_note" to "180 minutes"))))
    }

    @Test fun canonicalRealHistoryAndExplicitFutureSupportUseD43WhileUnbackedSupportIsRejected() {
        val (r, f) = fixture(180)
        val history = Activity("second-real-easy", "run", at - 4 * 86_400_000L, "UTC", duration = 60 * 60L,
            rpe = 4.0, sources = emptyList())
        // Yesterday's real 3h run permits J2 at 99 min; 150 min of support keep J2 below 40%.
        val support = Activity("future-support", "run", at + 86_400_000L, "UTC", duration = 75 * 60L,
            rpe = 3.0, sources = emptyList(), state = ActivityState.PLANNED)
        val secondSupport = support.copy(id = "second-future-support", at = at + 2 * 86_400_000L)
        val rows = listOf(history, support, secondSupport).map { a ->
            Entry("revision-${a.id}", a.id, "activity", a.at, at - 500, "UTC", Codec.json.encodeToString(a))
        }
        assertEquals(emptyList<String>(), Journal.validate(f.journal.entries + rows))
        val facts = AmbitionAdoption.facts(pack, f.journal.entries + rows, at).copy(understandingConfirmed = true)
        val offer = D41UltraMethods.evaluate(r, facts)
        val running = offer.plans.single { it.sport == "run" }
        val seconds = running.steps.filter { it.exercise == "run" }.sumOf { it.seconds!! * it.sets }
        assertTrue(seconds > 0)
        assertTrue(seconds * 100L <= (150 * 60L + seconds) * 40)
        assertTrue(150 * 60L + seconds <= 240 * 60L * 110 / 100)
        assertTrue(offer.sources.any { it.id == support.id && it.revision == "revision-${support.id}" })
        assertTrue(offer.sources.all { it.at == null || it.at <= at })
        val fewerHeads = facts.journal.entries.filterNot { it.entity == support.id }
        val unbacked = facts.copy(canonicalRevision = AmbitionAdoption.revision(fewerHeads),
            journal = facts.journal.copy(entries = fewerHeads,
                input = facts.journal.input.copy(activities = facts.journal.input.activities + support)))
        assertFalse(D41UltraMethods.inputsAdmitted(offer.method!!, unbacked))
        assertTrue(D41UltraMethods.evaluate(r, unbacked).plans.isEmpty())
        val lessSupport = AmbitionAdoption.facts(pack, fewerHeads, at)
        assertTrue(D41UltraMethods.inputsAdmitted(offer.method!!, lessSupport))
        assertTrue(D41UltraMethods.evaluate(r, lessSupport).plans.isEmpty()) // Canonical, but its weekly margin is insufficient.
    }
}
