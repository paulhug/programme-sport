package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.ContentPack
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The actual admitted registry, SketchCard, Canvas and asynchronous native drawing at360dp/200%. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h720dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class D35B6ComposeReceptionTest {
    @get:Rule val compose=createComposeRule()

    @Test fun fourAdmittedExercisesRenderAllPhasesWithTruthfulViewsInBothThemesAtLargeText() {
        val pack=ContentPack.load()
        val ids=listOf("hamstring_stretch","adductor_straddle_stretch","couch_stretch","downhill_walk")
        var selected by mutableStateOf(ids.first())
        var dark by mutableStateOf(false)
        compose.setContent {
            val density=LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density,2f)) {
                MaterialTheme(colorScheme=sportColors(dark),typography=SportTypography,shapes=SportShapes) {
                    key(selected,dark) {
                        val e=pack.exercises.single { it.id==selected }
                        Column(Modifier.size(360.dp,720.dp).verticalScroll(rememberScrollState())) {
                            SketchCard(null,e.id,e.fr,exerciseType=e.type)
                        }
                    }
                }
            }
        }
        for (theme in listOf(false,true)) for(id in ids) {
            compose.runOnIdle { selected=id; dark=theme }
            compose.waitForIdle()
            assertEquals(id,IllustrationKind.AUTHORED,ExerciseIllustration2027.kind(id))
            val name=pack.exercises.single { it.id==id }.fr
            val selector=hasContentDescription(name,substring=true)
            compose.waitUntil(20_000) { compose.onAllNodes(selector).fetchSemanticsNodes().isNotEmpty() }
            val view=when(id) {
                "adductor_straddle_stretch" -> "Vue de trois quarts depuis le haut"
                "hamstring_stretch" -> "Vue de trois quarts"
                else -> "Vue de profil"
            }
            val label=compose.onNodeWithText(view).performScrollTo().assertIsDisplayed()
            val layouts=mutableListOf<TextLayoutResult>()
            label.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            assertTrue(layouts.isNotEmpty())
            assertTrue("$id view label at 200%: "+layouts.joinToString { "size=${it.size}, width=${it.didOverflowWidth}, height=${it.didOverflowHeight}, lines=${it.lineCount}" },layouts.none { it.hasVisualOverflow })
            for(phase in 0..3) {
                compose.onNodeWithTag("sketch-phase-$phase").performScrollTo().assertIsDisplayed()
                    .assertHeightIsAtLeast(48.dp).performClick()
                compose.waitForIdle()
                compose.onNodeWithTag("sketch-caption").assertTextContains("${phase+1}/4",substring=true)
                val drawing=compose.onNodeWithTag("exercise-sketch").performScrollTo().assertIsDisplayed()
                compose.waitUntil(20_000) { compose.onAllNodes(selector).fetchSemanticsNodes().isNotEmpty() }
                compose.onAllNodes(hasContentDescription("pas validée par un professionnel",substring=true)).assertCountEquals(1)
                System.getProperty("b6.captures")?.let { directory ->
                    val out=File(directory).apply { mkdirs() }
                    val image=drawing.captureToImage().asAndroidBitmap()
                    FileOutputStream(File(out,"$id-${if(theme)"dark" else "light"}-$phase.png")).use {
                        assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))
                    }
                }
            }
        }
    }
}
