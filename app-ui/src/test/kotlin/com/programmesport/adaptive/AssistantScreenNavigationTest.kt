package com.programmesport.adaptive

import com.programmesport.*
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/** Real intent and CapabilityCatalog admission for each typed screen source, including deleted IDs. */
class AssistantScreenNavigationTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val settings = Settings(timeZoneId = zone.id)
    private val session = SessionReducer.start("SYNTHETIC-nav-session", pack.templates.first(), now)
    private val activity = Activity("SYNTHETIC-nav-activity", "strength", now, zone.id, sources = emptyList(), state = ActivityState.PLANNED)
    private val route = RunningRoute("SYNTHETIC-nav-route", "SYNTHETIC source", GeoPoint(45.0, 6.0),
        listOf(GeoPoint(45.0, 6.0), GeoPoint(45.01, 6.0)), 1200.0, null, null, mode = RunMode.EASY, computedAt = now, closed = false, shape = RouteShape.POINT_TO_POINT,
        waypoints = listOf(RouteWaypoint("SYNTHETIC-arrival", "Arrivée synthétique", GeoPoint(45.01, 6.0))))
    private val protocol = pack.tests.first { it.guided != null }
    private val test = TestResult("SYNTHETIC-nav-test", protocol.id, 10.0, now, warmupDone = true, respected = true)
    private val goal = Goal("SYNTHETIC-nav-goal", "SYNTHETIC ambition", "strength", "exercise_pushup_reps", 10.0,
        "répétitions", 1.0, null, GoalStatus.ACTIVE, now, now)
    private fun world() = AssistantWorld(pack, Input(listOf(activity), listOf(goal), emptyList(), pack.equipment, settings,
        sessions = listOf(session, session.copy(id = "SYNTHETIC-decoy-session"))), listOf(goal, goal.copy(id = "SYNTHETIC-decoy-goal", name = "Autre ambition")),
        activities = listOf(activity, activity.copy(id = "SYNTHETIC-decoy-activity")), routes = listOf(route, route.copy(id = "SYNTHETIC-decoy-route")),
        tests = listOf(test, test.copy(id = "SYNTHETIC-decoy-test")), settings = settings, now = now, zone = zone)

    @Test fun eachScreenOpensItsExactChosenObjectAndNeverSubstitutesAnAvailableNeighbour() {
        val w = world()
        listOf(
            Triple("Ouvre cette séance", "session", session.id),
            Triple("Ouvre cette activité", "activity", activity.id),
            Triple("Ouvre ce parcours", "route", route.id),
            Triple("Ouvre ce test", "test", test.id),
            Triple("Ouvre cette ambition", "goal", goal.id),
        ).forEach { (prompt, kind, id) ->
            val context = AssistantContextSelection(kind, id)
            val resolved = AssistantIntentOrchestrator.resolve(prompt, w, context)!!
            val request = (resolved.intent as AssistantExecutableIntent.Capability).request
            assertEquals(CapabilityRequest.Navigate(kind, id), request)
            val result = CapabilityCatalog.execute(request, CapabilityContext(w, CapabilityCaller.INTERFACE, prompt))
            assertEquals(AssistantNavigation(kind, id), (result.value as CapabilityValue.Destination).navigation)
            val missing = AssistantIntentOrchestrator.resolve(prompt, w, AssistantContextSelection(kind, "SYNTHETIC-deleted"))
            assertNull(prompt, missing?.intent)
        }
    }

    @Test fun healthAndBackupOpenDeclaredDestinationsWithoutClaimingAHealthReadOrAnExport() {
        val w = world()
        val health = AssistantIntentOrchestrator.resolve("Ouvre Santé", w)!!
        val backup = AssistantIntentOrchestrator.resolve(AssistantScreenQuestions.backup.prompt, w)!!
        assertEquals(AssistantNavigation("health"), (health.intent as AssistantExecutableIntent.Destination).navigation)
        assertEquals(AssistantNavigation("backup"), (backup.intent as AssistantExecutableIntent.Destination).navigation)
        // Opening the backup flow never claims an export: the person chooses and confirms in that screen.
        assertTrue(backup.facts.toString(), backup.facts.any { it.contains("Aucun fichier") || it.contains("Tu choisis et confirmes dans cet écran") })
        assertTrue(health.facts.isEmpty())
        assertEquals(2, w.activities.size)
        assertEquals(2, w.input.sessions.size)
    }
}
