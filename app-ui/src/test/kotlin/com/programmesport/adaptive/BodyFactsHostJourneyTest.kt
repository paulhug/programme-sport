package com.programmesport.adaptive

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.anatomy.*
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.*
import com.programmesport.experience.timeline.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** Real decoded Room facts and body UI; global recommendations deliberately arrive later. No latency claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class BodyFactsHostJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val anatomy = AnatomyV2.default.exercises
    private val now = 1_800_000_000_000L
    private val zone = ZoneId.of("UTC")
    private val at = now - 86_400_000L
    private val plan = pack.templates.first { it.steps.any { step -> step.exercise == "pushup" } }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun database() = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
    private fun seed(repo: Repository, allowed: Boolean = true, weight: Double = 80.0): Snapshot = compose.repositoryFixture {
        // A recorded set belongs to an actual step of its plan (journal validation).
        val step = plan.steps.first { it.exercise == "pushup" }
        val sets = listOf(SetResult("synthetic-host-set", step.id, "pushup", step.block, 1, at, Load(LoadKind.BODYWEIGHT), reps = 8))
        val activity = Activity("synthetic-host-session", "strength", at, "UTC", duration = 600,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC", at = at)), sets = sets)
        val session = Session(activity.id, plan, at, null, stage = Stage.COMPLETE, actual = sets, finished = at + 600_000)
        val observation = Observation("synthetic-host-weight", "weight", weight, "kg", at, "UTC", Source(Origin.MANUAL, "SYNTHETIC", at = at))
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, assistantHealthAccess = allowed)), now)
        repo.put("activity", activity.id, Codec.json.encodeToString(activity), at)
        repo.put("session", session.id, Codec.json.encodeToString(session), at)
        repo.put("observation", observation.id, Codec.json.encodeToString(observation), at)
        Snapshot(repo.current(), true)
    }
    @Test fun knownFactsAndRegionHistoryDoNotWaitForPlanningAndPendingFutureIsNeverPresentedAsAbsence() {
        val db = database(); val repo = Repository(db)
        try {
            val state = seed(repo)
            val facts = requireNotNull(bodyFactsWorld(state, pack, anatomy, now, zone))
            val window = BodyWindow.ending(BodySpan.WEEK, facts.today, null)
            val reading = DigitalBody.scene(facts, BodyLayer.LOAD, window, false)
            val target = reading.readings.first().id
            val region = mutableStateOf<String?>(null)
            val complete = mutableStateOf<SelfWorld?>(null)
            val openedPlans = mutableListOf<String>()
            val actions = mutableListOf<AskAction>()
            compose.setContent { MaterialTheme { Box(Modifier.size(360.dp, 760.dp)) {
                val known = rememberBodyFactsWorld(state, pack, anatomy, now = { now }, readAnatomy = { error("Known atlas must be reused") })
                DigitalBody2027(known, region.value, { region.value = it }, actions::add,
                    prepareFigure = { null }, storyWorld = complete.value, openPlan = openedPlans::add)
            } } }
            compose.awaitOrDump("exact factual body without planning", 20_000) { has("body-summary") && has("body-details") }
            compose.onNodeWithTag("body-summary").assertTextEquals(reading.summaryFr)
            compose.revealBodyTag("body-region-$target")
            compose.onNodeWithTag("body-region-$target").performScrollTo().performClick()
            compose.awaitOrDump("known region history before planning", 20_000) { has("region-exposure") }
            compose.onNodeWithTag("region-exposure", useUnmergedTree = true).assertTextEquals(requireNotNull(DigitalBody.story(facts, target)).exposureFr)
            // La fiche s'ouvre à mi-hauteur (recette 17/11) : on la tire vers le haut pour lire la suite.
            compose.onNodeWithTag("region-sheet").performTouchInput { swipeUp() }; compose.waitForIdle()
            compose.onNodeWithTag("region-history").performScrollToNode(hasTestTag("region-upcoming-reading"))
            compose.onNodeWithTag("region-upcoming-reading").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("region-history").performScrollToNode(hasTestTag("region-pending-honesty"))
            compose.onAllNodesWithText("Aucune séance à venir connue ne la sollicite.", substring = true).assertCountEquals(0)
            val futureAt = now + 86_400_000L
            val future = TimelineEvent("synthetic-known-proposal", Nature.PROPOSED, futureAt, facts.day(futureAt), Lane.STRENGTH,
                "SYNTHETIC prochaine séance", "Proposition réelle du banc", "SYNTHETIC planning", TimelineRef.ProposalRef(plan.id, false))
            compose.runOnIdle { complete.value = facts.copy(future = listOf(future), plans = mapOf(plan.id to plan)) }
            compose.awaitOrDump("current complete story", 20_000) { has("region-exposure") && !has("region-pending-honesty") }
            compose.onNodeWithTag("region-history").performScrollToIndex(0)
            compose.onNodeWithTag("region-history").performScrollToNode(hasTestTag("region-upcoming-${plan.id}"))
            compose.onNodeWithTag("region-upcoming-${plan.id}").performClick()
            assertEquals(listOf(plan.id), openedPlans)
            compose.onNodeWithTag("region-history").performScrollToIndex(0)
            compose.onNodeWithTag("region-history").performScrollToNode(hasTestTag("region-session-synthetic-host-session"))
            compose.onNodeWithTag("region-session-synthetic-host-session").performClick()
            assertTrue(actions.any { it == AskAction.Open(SelfNode.Session("synthetic-host-session")) })
            assertEquals("The original region remains the navigation parent", target, region.value)
        } finally { db.close() }
    }
    @Test fun aLateColdAtlasCannotPublishTheRetiredSnapshotOrHealthValuesAfterSameIdReplacementAndConsentWithdrawal() {
        val db = database(); val repo = Repository(db)
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        try {
            val original = seed(repo)
            val state = mutableStateOf(original)
            val readyAtlas = mutableStateOf<ExerciseAnatomyCatalog?>(null)
            val displayed = AtomicReference<SelfWorld?>()
            val cold: () -> ExerciseAnatomyCatalog = {
                assertNotSame(Looper.getMainLooper(), Looper.myLooper())
                entered.countDown(); check(release.await(30, TimeUnit.SECONDS)); anatomy
            }
            compose.setContent { MaterialTheme { Box(Modifier.size(360.dp, 760.dp)) {
                val world = rememberBodyFactsWorld(state.value, pack, readyAtlas.value, now = { now }, readAnatomy = cold)
                SideEffect { displayed.set(world) }
                DigitalBody2027(world, null, {}, {}, prepareFigure = { null }, storyWorld = null, openPlan = {})
            } } }
            compose.awaitOrDump("cold asset in flight", 20_000) { entered.count == 0L }
            val replacement = seed(repo, allowed = false, weight = 70.0)
            assertEquals(original.observations.single().id, replacement.observations.single().id)
            compose.runOnIdle { state.value = replacement; readyAtlas.value = anatomy }
            compose.awaitOrDump("new facts with known atlas", 20_000) { displayed.get() != null && has("body-summary") }
            assertFalse(displayed.get()!!.healthAllowed)
            assertTrue(displayed.get()!!.observations.isEmpty())
            release.countDown()
            compose.waitForIdle()
            assertFalse(displayed.get()!!.healthAllowed)
            assertTrue(displayed.get()!!.observations.isEmpty())
            assertEquals(replacement.activities, displayed.get()!!.activities)
        } finally { release.countDown(); db.close() }
    }
    @Test fun aColdAssetFailureIsExplicitAndAnAlreadyKnownAtlasCanRepairTheReadingWithoutAnotherDiskTask() {
        val db = database(); val repo = Repository(db)
        val calls = AtomicInteger()
        try {
            val state = seed(repo)
            val readyAtlas = mutableStateOf<ExerciseAnatomyCatalog?>(null)
            val reader: () -> ExerciseAnatomyCatalog = { calls.incrementAndGet(); error("SYNTHETIC missing atlas") }
            compose.setContent { MaterialTheme { Box(Modifier.size(360.dp, 760.dp)) {
                val known = rememberBodyFactsWorld(state, pack, readyAtlas.value, now = { now }, readAnatomy = reader)
                DigitalBody2027(known, null, {}, {}, prepareFigure = { null }, storyWorld = null, openPlan = {})
            } } }
            compose.awaitOrDump("explicit unavailable catalogue", 20_000) {
                compose.onAllNodesWithText("Le catalogue anatomique n'est pas chargé.").fetchSemanticsNodes().isNotEmpty()
            }
            val before = calls.get()
            compose.runOnIdle { readyAtlas.value = anatomy }
            val expected = DigitalBody.scene(requireNotNull(bodyFactsWorld(state, pack, anatomy, now, zone)), BodyLayer.LOAD,
                BodyWindow.ending(BodySpan.WEEK, java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate(), null), false)
            compose.awaitOrDump("exact repaired factual scene", 20_000) {
                compose.onAllNodesWithText(expected.summaryFr).fetchSemanticsNodes().isNotEmpty()
            }
            assertEquals(before, calls.get())
            compose.onNodeWithTag("body-summary").assertTextEquals(expected.summaryFr)
        } finally { db.close() }
    }
}
