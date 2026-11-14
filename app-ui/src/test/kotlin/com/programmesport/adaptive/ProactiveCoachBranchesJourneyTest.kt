package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual Jour and domain hosts. Only the journal fixtures are synthetic; no replacement callback navigates. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProactiveCoachBranchesJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val zone = ZoneId.of("Europe/Paris")
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun await(tag: String) = compose.awaitOrDump(tag, 60_000) { has(tag) }
    private fun tap(tag: String) {
        await(tag)
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performClick()
    }
    private fun seed(model: AppModel, goal: Boolean = false, extra: suspend () -> Unit = {}) {
        val now = System.currentTimeMillis()
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings.serializer(), Settings(
                timeZoneId = zone.id, easyPace = 390, weeklyMinutes = (1..7).associateWith { 45 }, windows = listOf("15:00", "23:00"))))
            if (goal) {
                val active = Goal("SYNTHETIC-proactive-goal", "SYNTHETIC course", "run", "run_5k_seconds", null,
                    "s", 1.0, now + 60L * 86_400_000, GoalStatus.ACTIVE, now, now)
                model.repo.put("goal", active.id, Codec.json.encodeToString(Goal.serializer(), active))
                model.pack.equipment.forEach { item -> model.repo.put("equipment", item.id,
                    Codec.json.encodeToString(Equipment.serializer(), item.copy(confirmed = true))) }
            }
            extra()
        }
        compose.awaitOrDump("journal synthétique rendu", 30_000) { model.state.value.loaded && model.state.value.settings.timeZoneId == zone.id }
    }
    private fun today() {
        if (has("training-minimize")) tap("training-minimize")
        await("nav-today")
        tap("nav-today")
        await("proactive-daily-coach")
    }
    private fun sports(model: AppModel) = compose.repositoryFixture { model.repo.backup().entries.filter {
        it.kind in setOf("session", "activity", "decision", "goal", "test", "observation", "pain", "equipment")
    } }
    private fun planned(model: AppModel, id: String, day: LocalDate, hour: Int) = Activity(id, "strength",
        day.atTime(hour, 15).atZone(zone).toInstant().toEpochMilli(), zone.id, duration = 1800, sources = emptyList(),
        targets = model.pack.templates.single { it.id == "foundation" }.steps, state = ActivityState.PLANNED)

    @Test fun liveBranchResumesTheExactSessionWithoutARecapOrAnyJournalWrite() {
        val model = vm()
        val clock = model.activeSession.runtime.clock.now()
        val source = SessionReducer.start("SYNTHETIC-proactive-live", model.pack.templates.first(), clock.wall, clock)
        seed(model) { model.repo.start(source, Decision("SYNTHETIC-proactive-start", clock.wall, source.plan.id, emptyList())) }
        compose.runOnUiThread { model.activeSession.startFromVisibleUi(source.id) }
        compose.awaitOrDump("séance ouverte", 30_000) { has("training-live") || has("live-session-bar") }
        today()
        val before = sports(model)
        tap("proactive-coach-review")
        await("training-live")
        assertEquals(source, compose.repositoryFixture { Snapshot(model.repo.current(), true).live })
        assertEquals(before, sports(model))
        assertNull(model.actionDraft.value)
        // The live screen's own context also returns through the Assistant's central navigation.
        tap("training-ask")
        await("assistant-selected-context")
        compose.onNodeWithTag("assistant-input").performTextReplacement("Ouvre cette séance")
        tap("assistant-send")
        tap("assistant-action-review")
        await("training-live")
        assertEquals(source, compose.repositoryFixture { Snapshot(model.repo.current(), true).live })
        assertEquals(before, sports(model))
    }

    @Test fun plannedBranchOpensTheExactEarlierActivityAndDeletedPreviewIsRefused() {
        val model = vm()
        val day = LocalDate.now(zone)
        val first = planned(model, "SYNTHETIC-proactive-first", day, 14)
        val later = planned(model, "SYNTHETIC-proactive-later", day, 16)
        seed(model) {
            listOf(first, later).forEach { model.repo.put("activity", it.id, Codec.json.encodeToString(Activity.serializer(), it)) }
        }
        today()
        val before = sports(model)
        tap("proactive-coach-review")
        await("activity-record-details")
        compose.onNodeWithTag("activity-record-time").assertTextEquals(activityDateLabel(first))
        assertEquals(before, sports(model))
        compose.repositoryFixture { model.repo.delete("activity", first.id) }
        compose.awaitOrDump("source prévue supprimée", 30_000) { model.state.value.activities.none { it.id == first.id } }
        val deleted = sports(model)
        tap("activity-start-planned")
        compose.awaitOrDump("aperçu supprimé refusé", 30_000) { model.message.value?.contains("prévue a changé") == true }
        assertFalse(has("training-preview"))
        assertEquals(deleted, sports(model))
        assertEquals(listOf(later), compose.repositoryFixture { Snapshot(model.repo.current(), true).activities })
    }

    @Test fun unresolvedBranchReadsItsActualWeekOrOlderSourceWithoutPreparingAnAdoption() {
        val model = vm()
        val day = LocalDate.now(zone)
        val source = planned(model, "SYNTHETIC-proactive-unresolved", day.minusDays(1), 14)
        seed(model, goal = true) { model.repo.put("activity", source.id, Codec.json.encodeToString(Activity.serializer(), source)) }
        today()
        val before = sports(model)
        tap("proactive-coach-review")
        if (day.dayOfWeek == DayOfWeek.MONDAY) {
            await("activity-record-details")
            compose.onNodeWithTag("activity-record-time").assertTextEquals(activityDateLabel(source))
        } else await("week-review-current")
        assertNull(model.actionDraft.value)
        assertEquals(before, sports(model))
        assertEquals(ActivityState.PLANNED, compose.repositoryFixture { Snapshot(model.repo.current(), true).activities.single().state })
        assertTrue(compose.repositoryFixture { Snapshot(model.repo.current(), true).sessions.isEmpty() })
    }

    @Test fun ambitionBranchOpensRealWeekConfirmationAndDoesNotAdoptOnTheCardClick() {
        val model = vm()
        seed(model, goal = true)
        today()
        val before = sports(model)
        tap("proactive-coach-review")
        await("action-card-prepared")
        assertEquals("accept_week", model.actionDraft.value!!.capability)
        assertEquals(before, sports(model))
        assertTrue(compose.repositoryFixture { Snapshot(model.repo.current(), true).activities.isEmpty() })
        assertTrue(compose.repositoryFixture { Snapshot(model.repo.current(), true).sessions.isEmpty() })
        tap("action-dismiss")
        compose.openProductDestination("assistant")
        await("assistant-input")
        compose.onNodeWithTag("assistant-input").performTextReplacement("Ouvre ma semaine")
        tap("assistant-send")
        tap("assistant-action-review")
        await("week-review-current")
        assertNull(model.actionDraft.value)
        assertEquals(before, sports(model))
    }

    @Test fun switchingConversationClosesAReadiedNextSessionReviewWithoutWaitingForANewTurn() {
        val model = vm()
        val now = System.currentTimeMillis()
        val plan = model.pack.templates.single { it.id == "foundation" }
        val step = plan.steps.first { it.block == Block.MAIN }
        val source = SessionReducer.start("SYNTHETIC-proactive-switch", plan, now - 60_000).copy(stage = Stage.ABORTED,
            actual = listOf(SetResult("SYNTHETIC-switch-set", step.id, step.exercise, step.block, 1, now - 1000, step.load, reps = 3)), finished = now)
        seed(model) { model.repo.put("session", source.id, Codec.json.encodeToString(Session.serializer(), source)) }
        today()
        tap("proactive-coach-review")
        await("assistant-next-session-sheet")
        val before = sports(model)
        val originalConversation = model.assistantConversation.value
        val beforeTurns = compose.repositoryFixture { model.repo.conversationTurnCount(originalConversation) }
        compose.runOnUiThread { model.openAssistantConversation("SYNTHETIC-other-conversation") }
        compose.awaitOrDump("ancienne revue fermée au switch", 30_000) { !has("assistant-next-session-sheet") }
        assertEquals(beforeTurns, compose.repositoryFixture { model.repo.conversationTurnCount(originalConversation) })
        assertEquals(0L, compose.repositoryFixture { model.repo.conversationTurnCount("SYNTHETIC-other-conversation") }.toLong())
        assertEquals(before, sports(model))
        assertEquals(source, compose.repositoryFixture { Snapshot(model.repo.current(), true).sessions.single() })
    }
}
