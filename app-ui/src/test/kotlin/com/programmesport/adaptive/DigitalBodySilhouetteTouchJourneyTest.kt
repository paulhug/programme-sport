package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.ContentPack
import com.programmesport.anatomy.*
import com.programmesport.experience.body.DigitalBody
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class DigitalBodySilhouetteTouchJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun touchingTheFrontRightArmSelectsAndLightsThatSideWithoutWaitingForTheHistory() =
        touch(BodyView.ANTERIOR, BodySide.RIGHT, "biceps_brachii", "region:upper_arm")

    @Test fun touchingTheBackLeftCalfUsesTheSecondFigureAndDoesNotSelectTheEmptyGutter() =
        touch(BodyView.POSTERIOR, BodySide.LEFT, "gastrocnemius_lateral", "region:lower_leg")

    private fun touch(view: BodyView, side: BodySide, muscle: String, expected: String) {
        val anatomy = AnatomyV2.default
        val atlas = TodayAnatomy.shared.renderer.atlas
        val geometry = atlas.hitGeometry(AnatomyLayerMode.MUSCLES)
        val shape = atlas[view].shapes.first { it.site.structure == StructureId.muscle(muscle) && it.site.side == side }
        val point = shape.hit.centroid
        val hit = requireNotNull(AnatomyHitTester(anatomy.taxonomy, geometry[view])
            .hit(point.x, point.y, Granularity.REGION_BROAD))
        assertEquals("The fixture touches the requested anatomical side", side, hit.site.side)
        assertEquals(expected, hit.site.structure.value)
        val opposite = atlas[view].shapes.first { it.site.structure == shape.site.structure && it.site.side != side }
        val sample = SelfWorld(pack = ContentPack.load(), anatomy = anatomy.exercises,
            now = 1_800_000_000_000L, zone = ZoneId.of("UTC"))
        val selection = mutableStateOf<String?>(null)
        val opened = mutableListOf<String?>()
        val selectedRender = AtomicBoolean()
        val releaseRender = CountDownLatch(1)
        val releaseHistory = CountDownLatch(1)
        val oldAuto = compose.mainClock.autoAdvance
        try {
            compose.setContent { MaterialTheme { Box(Modifier.size(360.dp, 760.dp)) {
                DigitalBody2027(sample, selection.value, { opened += it; selection.value = it }, {},
                    prepareFigure = { highlights ->
                        if (highlights.any { it.role == HighlightRole.SELECTED }) {
                            selectedRender.set(true)
                            check(releaseRender.await(30, TimeUnit.SECONDS))
                        }
                        compileHolo(highlights)
                    }, readRegion = { world, region ->
                        check(releaseHistory.await(30, TimeUnit.SECONDS))
                        DigitalBody.story(world, region)
                    }, openPlan = {})
            } } }
            compose.awaitOrDump("the actual atlas silhouette is visible before a physical tap") {
                compose.onAllNodesWithTag("body-silhouette").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithTag("body-details").fetchSemanticsNodes().isNotEmpty()
            }
            val figure = compose.onNodeWithTag("body-silhouette").performScrollTo().assertIsDisplayed()
            val size = figure.fetchSemanticsNode().size
            val box = compileHolo(emptyList()).viewBox
            val viewport = requireNotNull(AndroidSceneViewport.create(box.left, box.top, box.right, box.bottom,
                size.width.toFloat(), size.height.toFloat()))
            val offset = if (view == BodyView.ANTERIOR) 0f else 420f
            fun screen(x: Float, y: Float): Offset = requireNotNull(viewport.screen(x, y)).let { Offset(it.first, it.second) }
            // Both points are visible but outside any real anatomical shape: no default region.
            figure.performTouchInput { click(Offset(1f, 1f)) }
            figure.performTouchInput { click(screen((atlas[BodyView.ANTERIOR].viewBox.right + 420f) / 2f, 300f)) }
            compose.runOnIdle { assertTrue("Empty space must not select a region", opened.isEmpty()) }
            val before = figure.captureToImage().toPixelMap()
            compose.mainClock.autoAdvance = false
            figure.performTouchInput { click(screen(point.x + offset, point.y)) }
            // First causal oracle: actual touch dispatch, never a row click or injected host selection.
            compose.runOnIdle { assertEquals("Touching the visible silhouette must select its anatomical region", listOf(expected), opened) }
            compose.waitUntil(30_000) {
                compose.mainClock.advanceTimeByFrame(); compose.waitForIdle(); selectedRender.get()
            }
            val after = compose.onNodeWithTag("body-silhouette").performScrollTo().assertIsDisplayed().captureToImage().toPixelMap()
            fun litPixels(bounds: Bounds): Int {
                val a = screen(bounds.left + offset, bounds.top)
                val b = screen(bounds.right + offset, bounds.bottom)
                var count = 0
                for (y in a.y.toInt().coerceAtLeast(0) until b.y.toInt().coerceAtMost(after.height))
                    for (x in a.x.toInt().coerceAtLeast(0) until b.x.toInt().coerceAtMost(after.width)) {
                        val old = before[x, y]; val now = after[x, y]
                        if (now.blue > old.blue + .08f && now.blue - now.red > old.blue - old.red + .08f) count++
                    }
                return count
            }
            assertTrue("The touched side must actually light while selected rendering and history are blocked", litPixels(shape.hit.bounds) > 5)
            assertEquals("The opposite anatomical side must not light", 0, litPixels(opposite.hit.bounds))
            assertEquals(1L, releaseRender.count)
            assertEquals(1L, releaseHistory.count)
        } finally {
            releaseRender.countDown(); releaseHistory.countDown(); compose.mainClock.autoAdvance = oldAuto
        }
    }
}
