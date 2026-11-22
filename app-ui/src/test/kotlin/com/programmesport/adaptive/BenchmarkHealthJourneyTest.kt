package com.programmesport.adaptive

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BenchmarkHealthJourneyTest {
    @get:Rule val compose=createComposeRule()
    @Ignore("D-51 bis, V2")
    @Test fun lateMeasuresRequireAnExplicitUseAndNeverReplaceManualOrCorrectedInput() {
        val start=1_800_000_000_000L
        val protocol=ContentPack.load().tests.single {it.id=="cooper_720"}
        val course=BenchmarkCourse("track",true,true,360,420)
        val run=BenchmarkRun("hc-journey",protocol,BenchmarkConditions("Piste",warmupDose=1,course=course),
            start-960_000,RunningBenchmark.warmup(course),"reference",stage=BenchmarkStage.REVIEW,
            warmupClock=BenchmarkClock(start-960_000,1,"boot"),effortClock=BenchmarkClock(start,960_001,"boot"),
            elapsedMs=720_000,effortEndClock=BenchmarkClock(start+720_000,1_680_001,"boot"))
        val activeRun=mutableStateOf(run)
        val reading=mutableStateOf<BenchmarkHealthReading?>(null)
        var saved:Double?=null
        var revalidated=0
        var pendingConfirmation:(()->Unit)?=null
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) {
            BenchmarkScoreForm(activeRun.value,false,health=reading.value,validateHealth={_,save-> revalidated++;pendingConfirmation=save}) {
                value,_,_,_,_,_,_,_,_->saved=value
            }
        } } }
        // A pending/failed lookup never disables manual input.
        val distance="Distance réellement parcourue · mètres"
        compose.onNodeWithText(distance).performScrollTo().performTextReplacement("2401")
        val proposal=BenchmarkHealthProposal(run.id,"com.synthetic.samsung","session",listOf("distance"),
            BenchmarkHealthWindow(Instant.ofEpochMilli(start),Instant.ofEpochMilli(start+720_000)),2500.0)
        compose.runOnIdle {reading.value=BenchmarkHealthReading(BenchmarkHealthState.PROPOSED,"À confirmer",proposal)}
        compose.onNodeWithText(distance).performScrollTo().assertTextContains("2401")
        compose.onNodeWithText("Utiliser ces mesures").performScrollTo().assertIsNotEnabled()
        compose.runOnIdle {reading.value=BenchmarkHealthReading(BenchmarkHealthState.ACCESS_REQUIRED,"Lecture refusée")}
        compose.onNodeWithText(distance).performScrollTo().assertTextContains("2401")
        assertNull(saved);assertEquals(0,revalidated)
        // Refusing a late proposal preserves the manually entered measurement.
        compose.runOnIdle {reading.value=BenchmarkHealthReading(BenchmarkHealthState.PROPOSED,"À confirmer",proposal)}
        compose.onNodeWithText("Refuser la proposition").performScrollTo().performClick()
        compose.onNodeWithText(distance).performScrollTo().assertTextContains("2401")
        assertNull(saved)
        // A distinct pristine attempt accepts measures only through P4. Confirmation may suspend.
        compose.runOnIdle {
            activeRun.value=run.copy(id="hc-pristine")
            reading.value=BenchmarkHealthReading(BenchmarkHealthState.PROPOSED,"À confirmer",proposal.copy(runId="hc-pristine"))
        }
        compose.onNodeWithText("Utiliser ces mesures").performScrollTo().performClick()
        compose.onNodeWithText(distance).performScrollTo().assertTextContains("2500")
        assertNull(saved)
        compose.onNodeWithText("Confirmer le résultat").performScrollTo().performClick()
        compose.runOnIdle {assertNotNull(pendingConfirmation);assertEquals(1,revalidated)}
        // A refusal while permission/source revalidation is suspended invalidates its captured save.
        compose.onNodeWithText("Refuser la proposition").performScrollTo().performClick()
        compose.runOnIdle {pendingConfirmation!!.invoke()}
        assertNull(saved)
        compose.runOnIdle {
            activeRun.value=run.copy(id="hc-confirmed")
            reading.value=BenchmarkHealthReading(BenchmarkHealthState.PROPOSED,"À confirmer",proposal.copy(runId="hc-confirmed",distanceM=2640.123456))
        }
        compose.onNodeWithText("Utiliser ces mesures").performScrollTo().performClick()
        compose.onNodeWithText(distance).performScrollTo().assertTextContains("2640,123456")
        compose.onNodeWithText("Confirmer le résultat").performScrollTo().performClick()
        compose.runOnIdle {pendingConfirmation!!.invoke()}
        assertEquals(2640.123456,saved!!,0.0)
    }
}
