package com.programmesport.adaptive

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Main, Room et runtime réels ; un ancien aperçu ne reçoit jamais de nouvelles autorités. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SessionPreviewFreshnessJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun tap(tag: String) {
        compose.awaitOrDump(tag, 30_000) { has(tag) }
        val node = compose.onNodeWithTag(tag)
        runCatching { node.performScrollTo() }
        node.performScrollTo().assertIsDisplayed().performClick()
    }
    private fun click(): () -> Boolean = requireNotNull(compose.onNodeWithTag("training-start")
        .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
    private fun seed(): Activity {
        val model = vm()
        val plan = model.pack.templates.single { it.id == "foundation" }
        val source = Activity("SYNTHETIC-preview-source", "strength", System.currentTimeMillis(), "Europe/Paris",
            sources = emptyList(),
            targets = listOf(plan.steps.first { it.block == Block.WARMUP },
                plan.steps.single { it.exercise == "wall_pushup" }, plan.steps.last { it.block == Block.COOLDOWN }),
            state = ActivityState.PLANNED)
        compose.repositoryFixture {
            model.repo.reset()
            model.repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = source.zone, coachMaxMinutes = 45)))
            model.repo.put("activity", source.id, Codec.json.encodeToString(source), source.at)
        }
        compose.awaitOrDump("prévu canonique", 30_000) { model.state.value.activities.any { it == source } }
        return source
    }
    private fun open(source: Activity) {
        compose.openProductDestination("training")
        tap("training-home-history")
        tap("activity-history-detail-${source.id}")
        tap("activity-start-planned")
        compose.awaitOrDump("aperçu exact", 30_000) { has("training-preview") && !has("training-preview-stale") }
    }
    private fun assertUnstarted(source: Activity) {
        assertNull(vm().state.value.live)
        assertTrue(vm().state.value.sessions.isEmpty())
        assertEquals(source, vm().state.value.activities.single { it.id == source.id })
    }

    @Test fun budgetChangedThenRotationKeepsOldPreviewStaleAndExplicitReopenStartsOnce() {
        val source = seed()
        open(source)
        val oldClick = click()
        compose.repositoryFixture { vm().repo.put("settings", "preferences",
            Codec.json.encodeToString(Settings(timeZoneId = source.zone, coachMaxMinutes = 20))) }
        compose.awaitOrDump("budget modifié", 30_000) { has("training-preview-stale") }
        compose.runOnIdle { oldClick() }
        compose.onNodeWithTag("training-start").assertIsNotEnabled()
        assertUnstarted(source)
        compose.activityRule.scenario.recreate()
        compose.awaitOrDump("aperçu périmé conservé après rotation", 30_000) { has("training-preview-stale") }
        assertUnstarted(source)
        tap("training-preview-return")
        open(source)
        val freshClick = click()
        compose.runOnIdle { freshClick(); freshClick() }
        compose.awaitOrDump("un seul départ", 30_000) { vm().state.value.live?.id == source.id && !vm().busy.value }
        val live = requireNotNull(vm().state.value.live)
        assertEquals(WeekActions.adoptedPlan(source), live.plan)
        assertTrue(live.actual.isEmpty())
        assertNull(live.finished)
        assertEquals(1, vm().state.value.sessions.size)
        assertEquals(source.copy(state = ActivityState.STARTED), vm().state.value.activities.single())
        val persisted = compose.repositoryFixture { Snapshot(vm().repo.current(), true) }
        assertEquals(1, persisted.sessions.size)
        assertEquals(1, persisted.decisions.count { it.applied })
    }

    @Test fun samePlannedIdentityWithChangedPrescriptionRequiresNewPreviewAndRetainsNewDose() {
        val source = seed()
        open(source)
        val oldClick = click()
        val changed = source.copy(targets = source.targets.map {
            if (it.block == Block.MAIN) it.copy(reps = 9, rest = 45, rir = 3) else it
        })
        assertNotEquals(source.targets, changed.targets)
        compose.repositoryFixture { vm().repo.put("activity", changed.id, Codec.json.encodeToString(changed), changed.at) }
        compose.awaitOrDump("prescription modifiée", 30_000) { has("training-preview-stale") }
        compose.runOnIdle { oldClick() }
        assertUnstarted(changed)
        tap("training-preview-return")
        open(changed)
        tap("training-start")
        compose.awaitOrDump("départ nouvelle dose", 30_000) { vm().state.value.live?.id == changed.id && !vm().busy.value }
        assertEquals(WeekActions.adoptedPlan(changed), vm().state.value.live!!.plan)
        assertTrue(vm().state.value.live!!.actual.isEmpty())
    }

    @Test fun equipmentConventionChangedAndCancelledPreviewWritesNoSessionOrDecision() {
        val source = seed()
        open(source)
        val oldClick = click()
        val gear = vm().pack.equipment.first { it.kind == LoadKind.BAR_TOTAL }.copy(confirmed = true, tare = 17.5)
        compose.repositoryFixture { vm().repo.put("equipment", gear.id, Codec.json.encodeToString(gear)) }
        compose.awaitOrDump("convention modifiée", 30_000) { has("training-preview-stale") }
        val afterEquipment = compose.repositoryFixture { vm().repo.backup().entries }
        compose.runOnIdle { oldClick() }
        assertUnstarted(source)
        tap("training-preview-return")
        compose.awaitOrDump("aperçu annulé", 30_000) { !has("training-preview") }
        compose.runOnIdle { oldClick() }
        assertEquals(afterEquipment, compose.repositoryFixture { vm().repo.backup().entries })
        assertUnstarted(source)
    }
}
