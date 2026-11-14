package com.programmesport.adaptive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.visual.rig3d.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MovementPreparationPlatformTest {
    @get:Rule val compose=androidx.compose.ui.test.junit4.v2.createComposeRule()
    private fun scene(id:String,theme:AnatomyTheme=AnatomyTheme.LIGHT,view:NamedView=NamedView.THREE_QUARTER)=
        Figure3D(theme).render(Motions3D.ALL.single {it.exerciseId==id},.5f,view.view)

    @Test fun inFlightPreparationMakesProgressAndRetiredExerciseOrThemeCannotBePainted() {
        val first=scene("back_squat")
        val last=scene("back_squat",view=NamedView.FRONT)
        val pending=CountDownLatch(1);val release=CountDownLatch(1)
        val drawn=java.util.concurrent.CopyOnWriteArrayList<Scene3D>()
        var requested by mutableStateOf(first)
        var shown by mutableStateOf(true)
        compose.setContent { if(shown) {
            val ready=rememberPreparedScene(requested) { s ->
                if(s===last) { pending.countDown();check(release.await(10,TimeUnit.SECONDS)) }
                NativeDrawOps.compile(listOf(s.ops),listOf(0f to 0f),s.viewBox)
            }
            Canvas(Modifier.size(160.dp).testTag("prepared-frame")) {
                ready?.let { r ->drawn+=r.scene;drawIntoCanvas {r.value.draw(it.nativeCanvas,size.width,size.height)} }
            }
        } }
        fun captureUntil(predicate:()->Boolean)=compose.waitUntil(5_000) {
            compose.onNodeWithTag("prepared-frame").captureToImage();predicate()
        }
        fun pixels():IntArray {
            val image=compose.onNodeWithTag("prepared-frame").captureToImage()
            return IntArray(image.width*image.height).also {image.readPixels(it)}
        }
        try {
            captureUntil {drawn.any {it===first}}
            val firstPixels=pixels()
            assertTrue(firstPixels.distinct().size>1)
            compose.runOnIdle { requested=last }
            captureUntil {pending.count==0L}
            // A newer frame is compiling, but the last ready frame remains drawable.
            // A retained RenderNode need not call the painter again. Verify its actual pixels.
            assertArrayEquals("last prepared frame must remain visible",firstPixels,pixels())
            compose.runOnIdle { requested=scene("pushup",AnatomyTheme.DARK) }
            val blank=pixels()
            assertEquals("old exercise/theme must be erased while replacement waits",1,blank.distinct().size)
            compose.runOnIdle {shown=false}
            release.countDown()
            compose.waitForIdle()
            compose.runOnIdle {requested=scene("bench",AnatomyTheme.DARK);shown=true}
            captureUntil {drawn.any {it.exerciseId=="bench"}}
            assertEquals("bench",drawn.last().exerciseId)
            assertEquals(requested.background,drawn.last().background)
        } finally {release.countDown()}
    }

    @Test fun readingCourseAtTwoHundredPercentHasAnAccessibleDescriptionAndSelectablePhase() {
        val motion=Motions3D.ALL.single {it.exerciseId=="bench"}
        val course=Readings3D.course(motion,"flare",Fault3.ELBOWS_FLARED)!!
        var phase by mutableStateOf(course.start)
        compose.setContent {
            val base=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density,2f)) {
                MaterialTheme(colorScheme=sportColors(false),typography=SportTypography) {
                    Column(Modifier.width(360.dp)) {ReadingCourse2027(course,phase,true) {phase=it}}
                }
            }
        }
        compose.onNodeWithTag("m3d-course-canvas").assertContentDescriptionContains("Écartement des coudes",substring=true)
        compose.onNodeWithTag("m3d-course-range").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("m3d-course").captureToImage()
        compose.onNodeWithTag("m3d-course-canvas").performTouchInput {click(percentOffset(.9f,.5f))}
        compose.runOnIdle {assertTrue(phase>course.start && phase<=course.end)}
        // This checks Android semantics/layout, not physical TalkBack speech or Galaxy typography.
    }
}
