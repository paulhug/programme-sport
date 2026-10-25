package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.visual.ExerciseMotions
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual Android thumbnail pipeline; synthetic interaction, no Galaxy readability claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GuideThumbnailAndroidTest {
    @get:Rule val compose=createComposeRule()
    @Test fun recycledExerciseAndThemeNeverRetainTheOtherGuidesIdentity() {
        lateinit var select:(String)->Unit;lateinit var theme:(Boolean)->Unit
        compose.setContent {
            var id by remember {mutableStateOf("pushup")};var dark by remember {mutableStateOf(false)}
            select={id=it};theme={dark=it}
            MaterialTheme(colorScheme=sportColors(dark)) {
                GuideThumbnail2027(id,Modifier.size(120.dp).testTag("thumbnail")) {Text("Fallback $id",Modifier.testTag("thumbnail-fallback"))}
            }
        }
        fun ready(id:String) {
            val label=ExerciseMotions.of(id)!!.nameFr
            compose.waitUntil(10_000) {compose.onAllNodesWithContentDescription(label,substring=true).fetchSemanticsNodes().isNotEmpty()}
            compose.onNodeWithTag("thumbnail").captureToImage()
        }
        ready("pushup")
        compose.runOnIdle {select("pullup")};ready("pullup")
        compose.onAllNodesWithContentDescription(ExerciseMotions.of("pushup")!!.nameFr,substring=true).assertCountEquals(0)
        compose.runOnIdle {theme(true)};ready("pullup")
        assertNotNull(GuideThumbnailCache.peek("pullup",true))
        for (id in listOf("bar_row", "bar_rdl")) {
            for (dark in listOf(false, true)) {
                compose.runOnIdle {select(id);theme(dark)};ready(id)
                assertNotNull(GuideThumbnailCache.peek(id,dark))
            }
        }
        compose.runOnIdle {select("SYNTHETIC-unsupported")}
        compose.waitUntil(10_000) {compose.onAllNodesWithTag("thumbnail-fallback").fetchSemanticsNodes().isNotEmpty()}
        compose.onAllNodesWithContentDescription(ExerciseMotions.of("pullup")!!.nameFr,substring=true).assertCountEquals(0)
        compose.onNodeWithTag("thumbnail-fallback").assertTextEquals("Fallback SYNTHETIC-unsupported")
    }
}
