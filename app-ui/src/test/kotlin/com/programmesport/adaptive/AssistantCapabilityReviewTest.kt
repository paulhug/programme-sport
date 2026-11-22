package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class AssistantCapabilityReviewTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val goal = Goal("SYNTHETIC-goal", "Courir régulièrement", "aerobic", "distance", 10000.0,
        "m", 1.0, now + 30 * 86_400_000L, GoalStatus.ACTIVE, now, now)
    private fun world() = AssistantWorld(pack,
        Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(timeZoneId = zone.id)), listOf(goal),
        now = now, zone = zone, journalRevisions = listOf("SYNTHETIC-head"))
    private fun execute(request: CapabilityRequest) = CapabilityCatalog.execute(request,
        CapabilityContext(world(), CapabilityCaller.INTERFACE, ""))

    @Test fun actualWeekReviewOpensTheReadingHostAndNeverPreparesAnEmptyWrite() {
        val request = CapabilityRequest.WeekReview
        val result = execute(request)
        assertTrue(result.message, result.value is CapabilityValue.WeekReview && result.succeeded)
        var opened = 0
        val writes = mutableListOf<CapabilityRequest>()
        val destinations = mutableListOf<AssistantNavigation>()
        presentAssistantCapability(request, result, destinations::add, { opened++ }, writes::add, { fail(it) })
        assertEquals(1, opened)
        assertTrue(writes.isEmpty())
        assertTrue(destinations.isEmpty())
        val question = AssistantScreenQuestions.week(Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), zone)
        val resolved = AssistantIntentOrchestrator.resolve(question.prompt, world(), question.selection)!!
        assertEquals(request, (resolved.intent as AssistantExecutableIntent.Capability).request)
        assertEquals(AssistantActions.REVIEW, resolved.plan(question.prompt).actions.single().kind)
    }

    @Test fun aHistoricalSelectedPeriodNeverOpensTheCurrentWeekByReplacingItsSource() {
        val past = AssistantScreenQuestions.week(Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusWeeks(1), zone)
        val resolved = AssistantIntentOrchestrator.resolve(past.prompt, world(), past.selection)
        assertTrue(resolved == null || resolved.intent == null)
    }

    @Test fun readsAndUnavailableHostsCannotFallThroughToDraftPreparation() {
        var prepared = 0
        var explained = 0
        listOf(CapabilityRequest.Goals, CapabilityRequest.Programs, CapabilityRequest.WeekReview).forEach { request ->
            val result = execute(request)
            assertTrue(result.message, result.succeeded)
            presentAssistantCapability(request, result, { fail("Unexpected navigation") }, null,
                { prepared++ }, { explained++ })
        }
        assertEquals(0, prepared)
        assertEquals(3, explained)
    }

    @Test fun exactDestinationsAreReadOnlyAndDeletedSourcesCannotOpenAnotherObject() {
        val source = SessionReducer.start("SYNTHETIC-source", pack.templates.first(), now)
        val request = CapabilityRequest.Navigate("session", source.id)
        val w = world().copy(input = world().input.copy(sessions = listOf(source)))
        val result = CapabilityCatalog.execute(request, CapabilityContext(w, CapabilityCaller.INTERFACE, ""))
        val destinations = mutableListOf<AssistantNavigation>()
        var writes = 0
        presentAssistantCapability(request, result, destinations::add, { fail("Unexpected week") }, { writes++ }, { fail(it) })
        assertEquals(listOf(AssistantNavigation("session", source.id)), destinations)
        val gone = CapabilityCatalog.execute(request, CapabilityContext(world(), CapabilityCaller.INTERFACE, ""))
        assertEquals(CapabilityError.NOT_FOUND, gone.error)
        presentAssistantCapability(request, gone, { fail("Deleted source opened") }, null, { writes++ }, {})
        assertEquals(0, writes)
    }

    @Test fun aRealPreparedGoalChangeStillReachesTheExistingConfirmationPath() {
        val request = CapabilityRequest.PauseGoal(goal.id)
        val result = execute(request)
        assertTrue(result.message, result.succeeded)
        val prepared = mutableListOf<CapabilityRequest>()
        presentAssistantCapability(request, result, { fail("Unexpected navigation") }, { fail("Unexpected week") }, prepared::add, { fail(it) })
        assertEquals(listOf(request), prepared)
        assertEquals(GoalStatus.ACTIVE, goal.status)
    }
    @Test fun anOldRelativeWeekButtonCannotSilentlyBecomeAnotherCivilWeek() {
        val old = AssistantIntentOrchestrator.resolve("Ouvre ma semaine", world())!!
        val after = AssistantIntentOrchestrator.resolve("Ouvre ma semaine", world().copy(now = now + 7 * 86_400_000))!!
        assertNotNull((old.intent as AssistantExecutableIntent.Capability).readScope)
        assertNotEquals(old.actionBinding(), after.actionBinding())
    }

}
