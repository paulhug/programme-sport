package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class ProactiveCoachFactsTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T23:30:00Z").toEpochMilli()
    private val plan = pack.templates.first { it.id == "foundation" }
    private fun world(sessions: List<Session> = emptyList(), activities: List<Activity> = emptyList(),
        zone: ZoneId = ZoneId.of("Europe/Paris"), goals: List<Goal> = emptyList()): AssistantWorld {
        val settings = Settings(timeZoneId = zone.id, easyPace = 390, weeklyMinutes = (1..7).associateWith { 45 }, windows = listOf("15:00", "23:00"))
        return AssistantWorld(pack,
        Input(activities, goals, emptyList(), pack.equipment.map { it.copy(confirmed = true) }, settings, sessions = sessions),
        goals, settings = settings, activities = activities, now = now, zone = zone, journalRevisions = listOf("head-a"))
    }
    private fun finished(id: String = "source") = SessionReducer.start(id, plan, now - 60_000)
        .copy(finished = now - 1_000, stage = Stage.ABORTED,
            actual = listOf(SetResult("result", plan.steps.first().id, plan.steps.first().exercise,
                plan.steps.first().block, 1, now - 10_000, Load(LoadKind.BODYWEIGHT), reps = 3)))

    @Test fun recapAndChatPrepareExactlyTheSameNextIntentWithoutInventingBudgetOrIncreasingLoad() {
        val source = finished()
        val w = world(listOf(source))
        val proposal = ProactiveCoachFacts.of(w, source.id)!!
        val fromChat = AssistantIntentOrchestrator.resolve(proposal.prompt, w, proposal.context)!!
        assertEquals(fromChat.actionBinding(), proposal.resolution.actionBinding())
        val next = proposal.resolution.intent as AssistantExecutableIntent.NextSession
        assertEquals(source.id, next.sourceSessionId)
        assertNull(next.requestedMinutes)
        assertTrue(proposal.evidence.any { it.contains("partiellement réalisée") })
        assertEquals(setOf("head-a"), proposal.heads)
        assertEquals(listOf(source), w.input.sessions)
    }

    @Test fun anOpenSessionTakesPriorityOverAnEarlierFinishedOneAndResumesTheExactSource() {
        val current = SessionReducer.start("live", plan, now)
        val w = world(listOf(finished(), current))
        val proposal = ProactiveCoachFacts.of(w)!!
        val request = (proposal.resolution.intent as AssistantExecutableIntent.Capability).request
        assertEquals(CapabilityRequest.Navigate("session", current.id), request)
        assertNull(ProactiveCoachFacts.of(w, current.id))
    }

    @Test fun correctionChangesTheProposalBindingAndMissingOrFutureSourcesCannotProduceARecapAction() {
        val source = finished()
        val original = ProactiveCoachFacts.of(world(listOf(source)), source.id)!!
        val changed = source.copy(actual = source.actual.map { it.copy(reps = 2) })
        val revised = ProactiveCoachFacts.of(world(listOf(changed)), source.id)!!
        assertNotEquals(original.resolution.actionBinding(), revised.resolution.actionBinding())
        assertNull(ProactiveCoachFacts.of(world(), source.id))
        assertNull(ProactiveCoachFacts.of(world(listOf(source.copy(finished = now + 1))), source.id))
    }

    @Test fun todayMeansTheDeclaredCivilDayAndOnlyAdoptedPlannedActivitiesReceiveThisAction() {
        // 23:30 UTC is already tomorrow in Paris.
        val sourceAt = Instant.parse("2026-11-14T08:00:00Z").toEpochMilli()
        val planned = Activity("planned", "strength", sourceAt, "Europe/Paris", sources = emptyList(), state = ActivityState.PLANNED)
        val w = world(activities = listOf(planned))
        assertEquals("today:planned", ProactiveCoachFacts.of(w)!!.id)
        assertNull(ProactiveCoachFacts.of(w.copy(zone = ZoneId.of("America/New_York"))))
        assertNull(ProactiveCoachFacts.of(world(activities = listOf(planned.copy(state = ActivityState.PROPOSED)))))
        assertNull(ProactiveCoachFacts.of(world(activities = listOf(planned.copy(state = ActivityState.CANCELLED)))))
    }

    @Test fun noKnownSportsFactProducesNoDecorativeOrHealthInventedRecommendation() {
        val w = world()
        assertNull(ProactiveCoachFacts.of(w))
        assertNull(ProactiveCoachFacts.of(w.copy(settings = w.settings.copy(assistantHealthAccess = true))))
    }
    private fun goal() = Goal("SYNTHETIC-run", "SYNTHETIC course", "run", "run_5k_seconds", null, "s", 1.0,
        now + 60L * 86_400_000, GoalStatus.ACTIVE, now, now)

    @Test fun anUnresolvedCurrentWeekOpensTheRealReviewInsteadOfPreparingAWritingDraft() {
        val old = Activity("SYNTHETIC-unresolved", "strength", now - 86_400_000, "Europe/Paris",
            sources = emptyList(), state = ActivityState.PLANNED)
        val w = world(activities = listOf(old), goals = listOf(goal()))
        val proposal = ProactiveCoachFacts.of(w)!!
        assertEquals("unresolved:${old.id}", proposal.id)
        assertEquals(CapabilityRequest.WeekReview, (proposal.resolution.intent as AssistantExecutableIntent.Capability).request)
        assertTrue(proposal.evidence.any { it.contains("ne prouve pas") })
        assertEquals(listOf(old), w.activities)
    }

    @Test fun anOlderWeekKeepsTheExactUnresolvedActivityInsteadOfOpeningAnUnrelatedCurrentReview() {
        val old = Activity("SYNTHETIC-old-week", "strength", now - 6 * 86_400_000, "Europe/Paris",
            sources = emptyList(), state = ActivityState.PLANNED)
        val proposal = ProactiveCoachFacts.of(world(activities = listOf(old), goals = listOf(goal())))!!
        assertEquals(CapabilityRequest.Navigate("activity", old.id),
            (proposal.resolution.intent as AssistantExecutableIntent.Capability).request)
        assertEquals(old.id, proposal.context!!.id)
    }

    @Test fun anActiveAmbitionPreparesAWeekThroughTheSameDomainButDoesNotAdoptIt() {
        val w = world(goals = listOf(goal()))
        val proposal = ProactiveCoachFacts.of(w)!!
        assertTrue(proposal.id.startsWith("week:"))
        assertEquals(CapabilityRequest.AdoptWeek, (proposal.resolution.intent as AssistantExecutableIntent.Capability).request)
        assertTrue(w.activities.isEmpty())
        assertTrue(w.input.sessions.isEmpty())
        assertEquals(GoalStatus.ACTIVE, w.goals.single().status)
    }

    @Test fun multipleLiveSourcesNeverFallThroughToACompletedOrWeekSuggestion() {
        val one = SessionReducer.start("SYNTHETIC-open-a", plan, now)
        assertNull(ProactiveCoachFacts.of(world(sessions = listOf(one, one.copy(id = "SYNTHETIC-open-b"), finished()), goals = listOf(goal()))))
    }

}
