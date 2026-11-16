package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.anatomy.*
import com.programmesport.experience.body.*
import com.programmesport.experience.copilot.SelfWorld
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** Same rendered body/journal fixture with atlas work deliberately held off Main.
 * Proves the readiness dependency and exact gestures, never a physical latency/FPS threshold.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DigitalBodyGeometryReadinessTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val anatomy = AnatomyV2.default
    private val now = 1_800_000_000_000L
    private val at = now - 86_400_000L
    private val sets = listOf(SetResult("synthetic-body-set", "synthetic-step", "pushup", Block.MAIN, 1, at, Load(LoadKind.BODYWEIGHT), reps = 8))
    private val world = SelfWorld(pack = pack, anatomy = anatomy.exercises, now = now, zone = ZoneId.of("UTC"), healthAllowed = true,
        observations = listOf(Observation("synthetic-body-weight", "weight", 80.0, "kg", at, "UTC", Source(Origin.MANUAL, "SYNTHETIC mesure", at = at))),
        sessions = listOf(Session("synthetic-body-session", Plan("synthetic-plan", "SYNTHETIC séance", "strength", emptyList()),
            at, null, stage = Stage.COMPLETE, actual = sets, finished = at + 600_000)),
        activities = listOf(Activity("synthetic-body-session", "strength", at, "UTC", duration = 600,
            sources = listOf(Source(Origin.MANUAL, "SYNTHETIC source", at = at)), sets = sets)))
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun tapRightArm() {
        compose.onNodeWithTag("digital-body").performScrollToIndex(0)
        val atlas = TodayAnatomy.shared.renderer.atlas
        val shape = atlas[BodyView.ANTERIOR].shapes.first {
            it.site.structure == StructureId.muscle("biceps_brachii") && it.site.side == BodySide.RIGHT
        }
        val figure = compose.onNodeWithTag("body-silhouette").performScrollTo().assertIsDisplayed()
        val size = figure.fetchSemanticsNode().size
        val box = compileHolo(emptyList()).viewBox
        val viewport = requireNotNull(AndroidSceneViewport.create(box.left, box.top, box.right, box.bottom, size.width.toFloat(), size.height.toFloat()))
        val point = requireNotNull(viewport.screen(shape.hit.centroid.x, shape.hit.centroid.y))
        figure.performTouchInput { click(Offset(point.first, point.second)) }
    }
    @Test fun actualSilhouetteAndKnownReadingsAreDrawnBeforeAtlasWorkAndAnEarlyTapKeepsItsExactRegion() {
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        val firstImage = AtomicReference<BodyFirstImage?>()
        val region = mutableStateOf<String?>(null)
        val opened = CopyOnWriteArrayList<String?>()
        val prepare: (AnatomyTaxonomy, Bounds) -> BodyFigureGeometry = { taxonomy, bounds ->
            assertNotSame(Looper.getMainLooper(), Looper.myLooper())
            entered.countDown(); check(release.await(30, TimeUnit.SECONDS))
            compileBodyFigureGeometry(taxonomy, bounds)
        }
        try {
            compose.setContent { CompositionLocalProvider(LocalBodyImageSoftwareWitness provides true) { MaterialTheme { Box(Modifier.size(360.dp, 760.dp)) {
                DigitalBody2027(world, region.value, { opened += it; region.value = it }, {},
                    prepareGeometry = prepare, onFirstImage = { firstImage.compareAndSet(null, it) }, openPlan = {})
            } } } }
            // Robolectric reports a hardware window yet never draws it: draw the real view tree once in software.
            compose.awaitOrDump("silhouette composed while atlas work is held", 20_000) { entered.count == 0L && has("body-silhouette") }
            compose.onNodeWithTag("digital-body-figure").captureToImage()
            compose.awaitOrDump("raster really drawn while atlas work is held", 20_000) {
                entered.count == 0L && firstImage.get() != null && has("body-silhouette") && has("body-summary")
            }
            assertTrue(firstImage.get()!!.frame.silhouette)
            assertFalse(firstImage.get()!!.detailsComposed)
            assertEquals(1L, release.count)
            compose.onNodeWithTag("body-details").assertDoesNotExist()
            val expected = DigitalBody.scene(world, BodyLayer.LOAD, BodyWindow.ending(BodySpan.WEEK, world.today, null), false)
            compose.onNodeWithTag("body-summary").assertTextEquals(expected.summaryFr)
            tapRightArm()
            compose.assertTagShowsText("body-touch-preparing", "Ton toucher")
            compose.runOnIdle { assertTrue("No region may be guessed before its hit geometry", opened.isEmpty()) }
            release.countDown()
            compose.awaitOrDump("the original physical tap resolves its actual atlas region", 20_000) {
                opened == listOf("region:upper_arm")
            }
            compose.runOnIdle { assertEquals("region:upper_arm", region.value) }
        } finally { release.countDown() }
    }
    @Test fun replacingTheWorldAndWithdrawingConsentDiscardPendingTouchWhileReusingOnlyPublicGeometry() {
        val entered = CountDownLatch(1); val release = CountDownLatch(1); val calls = AtomicInteger()
        val snapshot = mutableStateOf<SelfWorld?>(world)
        val region = mutableStateOf<String?>(null)
        val opened = CopyOnWriteArrayList<String?>()
        val prepare: (AnatomyTaxonomy, Bounds) -> BodyFigureGeometry = { taxonomy, bounds ->
            calls.incrementAndGet(); entered.countDown(); check(release.await(30, TimeUnit.SECONDS))
            compileBodyFigureGeometry(taxonomy, bounds)
        }
        try {
            compose.setContent { MaterialTheme { Box(Modifier.size(360.dp, 760.dp)) {
                DigitalBody2027(snapshot.value, region.value, { opened += it; region.value = it }, {}, prepareGeometry = prepare, openPlan = {})
            } } }
            compose.awaitOrDump("first picture before geometry", 20_000) { entered.count == 0L && has("body-silhouette") }
            tapRightArm()
            val replacement = world.copy(now = now + 60_000, activities = emptyList(), sessions = emptyList(), healthAllowed = false, observations = emptyList())
            compose.runOnIdle { snapshot.value = null }
            compose.onNodeWithTag("digital-body-loading").assertExists()
            compose.onNodeWithTag("body-summary").assertDoesNotExist()
            compose.runOnIdle { snapshot.value = replacement }
            compose.awaitOrDump("new exact empty reading before geometry", 20_000) { has("body-silhouette") && has("body-empty") }
            release.countDown()
            compose.awaitOrDump("new world touch controls ready", 20_000) { has("body-details") && !has("body-touch-preparing") }
            compose.runOnIdle {
                assertTrue("A tap on the retired world cannot open the new world's region", opened.isEmpty())
                assertNull(region.value)
                assertEquals("Only public geometry is reused through the null-world gap", 1, calls.get())
            }
            val expected = DigitalBody.scene(replacement, BodyLayer.LOAD, BodyWindow.ending(BodySpan.WEEK, replacement.today, null), false)
            compose.onNodeWithTag("body-empty").assertTextEquals(requireNotNull(expected.emptyFr))
        } finally { release.countDown() }
    }
    @Test fun geometryFailureKeepsExactReadingsAndAnExplicitRetryRestoresTheActualSilhouetteTouch() {
        val calls = AtomicInteger()
        val region = mutableStateOf<String?>(null)
        val prepare: (AnatomyTaxonomy, Bounds) -> BodyFigureGeometry = { taxonomy, bounds ->
            if (calls.incrementAndGet() == 1) error("SYNTHETIC geometry failure")
            compileBodyFigureGeometry(taxonomy, bounds)
        }
        compose.setContent { MaterialTheme { Box(Modifier.size(360.dp, 760.dp)) {
            DigitalBody2027(world, region.value, { region.value = it }, {}, prepareGeometry = prepare, openPlan = {})
        } } }
        compose.awaitOrDump("explicit geometry error with actual figure", 20_000) { has("body-touch-unavailable") && has("body-silhouette") && has("body-summary") }
        assertNull(region.value)
        compose.onNodeWithTag("body-touch-retry").performScrollTo().performClick()
        compose.awaitOrDump("retried geometry ready", 20_000) { calls.get() == 2 && has("body-details") && !has("body-touch-preparing") && !has("body-touch-unavailable") }
        tapRightArm()
        compose.awaitOrDump("actual touch after retry", 20_000) { region.value == "region:upper_arm" }
        assertEquals(2, calls.get())
    }
}
