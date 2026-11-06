package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Ignore
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The real score form and production Page; synthetic HC facts, no provider/client/permission. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp-night",fontScale=2f,application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BenchmarkHealthAccessibilityJourneyTest {
    @get:Rule val compose=createComposeRule()

    private fun readable(text:String) {
        val node=compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        val layouts=mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) {it(layouts)}
        assertTrue("actual text layout must be available",layouts.isNotEmpty())
        assertTrue("the complete message must wrap without clipping",layouts.none {it.hasVisualOverflow})
    }

    private fun action(text:String)=compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        .assertHasClickAction().assert(SemanticsMatcher.expectValue(SemanticsProperties.Role,Role.Button))
        .assertHeightIsAtLeast(48.dp)

    @Ignore("D-51 bis, V2")
    @Test fun ambiguousCoursesLeaveManualResultReachableAndPreservedAtLargeDark360() {
        val start=1_800_000_000_000L
        val protocol=ContentPack.load().tests.single {it.id=="cooper_720"}
        val course=BenchmarkCourse("track",true,true,360,420)
        val run=BenchmarkRun("d51-large-dark",protocol,BenchmarkConditions("Piste",warmupDose=1,course=course),
            start-960_000,RunningBenchmark.warmup(course),"reference",stage=BenchmarkStage.REVIEW,
            warmupClock=BenchmarkClock(start-960_000,1,"boot"),effortClock=BenchmarkClock(start,960_001,"boot"),
            elapsedMs=720_000,effortEndClock=BenchmarkClock(start+720_000,1_680_001,"boot"))
        val from=Instant.ofEpochMilli(start);val until=from.plusSeconds(720)
        val ambiguous=BenchmarkHealthMeasures.assess(run,listOf(
            BenchmarkHealthSession("SYNTHETIC-A","synthetic.source",from,until,true),
            BenchmarkHealthSession("SYNTHETIC-B","synthetic.source",from,until,true)),emptyList())
        assertNull(ambiguous.proposal)
        assertEquals("Plusieurs courses correspondent à ce moment. Saisis ton résultat, ou garde une seule course pour cette période.",ambiguous.message)
        val reading=mutableStateOf(ambiguous)
        var observedFontScale=0f
        var saves=0;var refreshes=0;var healthConfirmations=0;var permissionRequests=0
        var savedValue:Double?=null;var savedSeconds:Double?=null;var savedHeartRate:Int?=null;var savedRespected=false
        compose.setContent {
            val density=LocalDensity.current
            SideEffect {observedFontScale=density.fontScale}
            MaterialTheme(colorScheme=sportColors(true),typography=SportTypography,shapes=SportShapes) {
                Surface {
                    Box(Modifier.fillMaxSize().testTag("d51-benchmark-viewport")) {
                        Page(run.protocol.name,"Test en cours · chaque étape confirmée est sauvegardée") {
                            BenchmarkScoreForm(run,false,health=reading.value,
                                refreshHealth={refreshes++;reading.value=BenchmarkHealthReading(BenchmarkHealthState.WAITING,BenchmarkHealthMeasures.WAITING)},
                                requestHealth={permissionRequests++},validateHealth={_,_->healthConfirmations++}) {
                                value,seconds,_,_,respected,_,_,_,heartRate ->
                                saves++;savedValue=value;savedSeconds=seconds;savedHeartRate=heartRate;savedRespected=respected
                            }
                        }
                    }
                }
            }
        }
        compose.onNodeWithTag("d51-benchmark-viewport").assertWidthIsEqualTo(360.dp)
        compose.runOnIdle {assertEquals(2f,observedFontScale,0f)}
        readable(ambiguous.message)
        compose.onNodeWithText("Utiliser ces mesures").assertDoesNotExist()
        val distance="Distance réellement parcourue · mètres"
        compose.onNodeWithText(distance).performScrollTo().performTextReplacement("2401")
        action("Vérifier les mesures reçues").performClick()
        readable(BenchmarkHealthMeasures.WAITING)
        compose.runOnIdle {reading.value=ambiguous}
        readable(ambiguous.message)
        compose.onNodeWithText(distance).performScrollTo().assertTextContains("2401")
        compose.onNodeWithText("Durée du protocole réalisée · secondes").performScrollTo().performTextReplacement("720")
        compose.onNodeWithTag("benchmark-respected").performScrollTo().performClick()
        compose.runOnIdle {assertEquals(0,saves);assertEquals(1,refreshes)}
        action("Confirmer le résultat").performClick()
        compose.runOnIdle {
            assertEquals(1,saves);assertEquals(2401.0,savedValue!!,0.0);assertEquals(720.0,savedSeconds!!,0.0)
            assertTrue(savedRespected);assertNull(savedHeartRate)
            assertEquals(0,healthConfirmations);assertEquals(0,permissionRequests)
        }
    }
}
