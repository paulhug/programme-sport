package com.programmesport.chemin.c5

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c6.AmbitionProtocols
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Proposed follow-up coverage. Requires the complete D41/C6 admission patch, not the preparatory lot. */
class D41ConfigurationPlacementTest {
    private val pack = ContentPack.load()
    private val at = Instant.parse("2026-10-26T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val phrase = "Finir la Diagonale des Fous"
    private val requirement = CheminProjector.requirements(listOf(AmbitionUnderstanding.understand(phrase)), pack)
        .single { it.selection.capacityId == "energy.ultra_endurance" }
    private val fields = mapOf("scope_id" to UltraRunning.SCOPE, "cycle_start" to "2026-10-26",
        "fatigue_week" to "2026-10-26", "fatigue_previous_week" to "false", "fatigue_current_week" to "false",
        "race_distance_m" to "165000", "race_duration_hours" to null)
    private val settings = Settings(easyPace = 390, timeZoneId = "UTC", coachMaxMinutes = 180,
        weeklyMinutes = (1..7).associateWith { 180 }, windows = listOf("06:00", "23:00"))
    private fun activity(id: String, days: Int, minutes: Int, planned: Boolean = false) = Activity(id, "run",
        at - days * day, "UTC", duration = minutes * 60L, rpe = 3.0, sources = emptyList(),
        state = if (planned) ActivityState.PLANNED else ActivityState.COMPLETED)
    private fun row(a: Activity) = Entry("revision-${a.id}", a.id, "activity", a.at, at - 500,
        "UTC", Codec.json.encodeToString(a))
    private fun facts(): Pair<Goal, PathFacts> {
        val configuration = AmbitionProtocols.configure(phrase, pack,
            listOf(AmbitionProtocolChoice(requirement.id, conditions = fields)))
        val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174000", phrase, null, "free", null, "", 1.0,
            null, GoalStatus.ACTIVE, at - 1000, at - 1000, ambitionConfiguration = configuration)
        val runs = listOf(activity("prior-long-a", 7, 90), activity("prior-long-b", 4, 90),
            activity("prior-easy-a", 5, 60), activity("prior-easy-b", 1, 60),
            activity("support-a", -1, 60, true), activity("support-b", -2, 60, true), activity("support-c", -3, 60, true))
        val entries = runs.map(::row) + Entry("revision-goal", goal.id, "goal", at - 1000, at - 1000,
            "UTC", Codec.json.encodeToString(goal)) + Entry("revision-settings", "settings", "settings", at - 1000,
            at - 1000, "UTC", Codec.json.encodeToString(settings)) + pack.equipment.map { equipment ->
                Entry("revision-${equipment.id}", equipment.id, "equipment", at - 1000, at - 1000, "UTC",
                    Codec.json.encodeToString(equipment.copy(confirmed = true)))
            }
        assertEquals(emptyList<String>(), Journal.validate(entries))
        return goal to AmbitionAdoption.facts(pack, entries, at)
    }
    private fun candidate(goal: Goal, facts: PathFacts): PathSessionCandidate {
        val selection = AmbitionProtocols.selections(goal, facts).getValue(requirement.id)
        val offer = PathMethods.evaluate(listOf(requirement.copy(selection = selection)), facts).single()
        assertTrue(PathMethods.admits(requireNotNull(offer.method)))
        return PathSessionCandidate("SYNTHETIC-ultra-candidate", UltraRunning.METHOD, UltraRunning.VERSION,
            setOf(requirement.id), offer.plans.single { it.sport == "run" }, null, offer.sources, emptyList(), emptyList())
    }

    @Test fun formHasNoDefaultFatigueCycleOrMeasurementAndDraftCannotBorrowACanonicalHead() {
        val (_, f) = facts()
        val question = AmbitionProtocols.catalogue(f, phrase).single { it.requirement.id == requirement.id }
        assertNull(question.selected)
        assertTrue(question.options.isEmpty())
        assertEquals(UltraRunning.SCOPE, question.configurationScope)
        assertTrue(question.configurationFields.containsAll(setOf("cycle_start", "fatigue_week", "fatigue_previous_week", "fatigue_current_week")))
        val configured = AmbitionProtocols.configure(phrase, pack, listOf(AmbitionProtocolChoice(requirement.id, conditions = fields)))
        assertNull(AmbitionProtocols.selections(phrase, f, configured).getValue(requirement.id).scopeId)
        assertTrue(f.journal.tests.isEmpty())
        assertTrue(f.journal.input.activities.none(ActivityFacts::isIntent))
    }

    @Test fun canonicalConfigurationCanPlaceTodayAndCumulativePlannedDoseClosesTheSameCandidate() {
        val (goal, f) = facts()
        val c = candidate(goal, f)
        // The fixture's longest run is 90 min and yesterday's was 60: this is J1, not a 99-min J2.
        assertTrue(c.plan.steps.none { it.id.startsWith("ultra-j2-") })
        assertTrue(D41UltraMethods.placementBlockers(c, f, at + 60_000).isEmpty())
        val planned = activity("newly-placed-long", 0, 105, true).copy(at = at + 60_000,
            targets = c.plan.steps)
        val after = AmbitionAdoption.facts(pack, f.journal.entries + row(planned), at)
        assertTrue(D41UltraMethods.placementBlockers(c, after, at + 120_000).isNotEmpty())
    }

    @Test fun newActualLongVolumeAndFutureDayOrUndeclaredNextWeekRequireRecomposition() {
        val (goal, f) = facts()
        val c = candidate(goal, f)
        val completed = activity("new-real-long", 0, 105).copy(targets = c.plan.steps)
        val changed = AmbitionAdoption.facts(pack, f.journal.entries + row(completed), at)
        assertTrue(D41UltraMethods.placementBlockers(c, changed, at + 60_000).isNotEmpty())
        assertTrue(D41UltraMethods.placementBlockers(c, f, at + day).isNotEmpty())
        val nextWeek = AmbitionAdoption.facts(pack, f.journal.entries, at + 7 * day)
        assertTrue(D41UltraMethods.placementBlockers(c, nextWeek, nextWeek.at + 60_000).isNotEmpty())
    }
}
