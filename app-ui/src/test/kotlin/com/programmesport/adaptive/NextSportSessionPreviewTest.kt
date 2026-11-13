package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.training.NextSportSessionBinding
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Actual engine proposals are passed intact; the panel never turns preview into a journal command. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[34],qualifiers="fr-rFR-w360dp-h800dp",application=TestSportApplication::class)
class NextSportSessionPreviewTest {
    @get:Rule val compose=createComposeRule()
    private val pack=ContentPack.load()
    private val now=1_800_000_000_000L
    private val input=Input(emptyList(),emptyList(),emptyList(),emptyList(),Settings())
    private fun scene()=NextSportSessionBinding.of(pack,input,now,null,45,zone=ZoneId.of("UTC"))
    private fun click(tag:String) {compose.onNodeWithTag(tag).performScrollTo().performClick()}

    @Test fun changingDurationKeepsTheExactPlanAndTypedBudgetTogether() {
        val scene=scene();val opened=AtomicReference<Plan?>();val requested=java.util.concurrent.atomic.AtomicInteger()
        val before=input.copy()
        compose.setContent {MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                NextSportSession2027(scene,onPreview={plan, minutes -> opened.set(plan);requested.set(minutes)})
            }
        }}
        for(minutes in listOf(30,60,45)) {
            click("next-sport-session-choice-$minutes")
            click("next-sport-session-preview")
            val expected=scene.variants.single {it.minutes==minutes}.proposal!!.plan!!
            assertSame(expected,opened.get());assertEquals(minutes,requested.get())
            assertEquals(PlanDurationPresentation.minutes(expected),scene.variants.single {it.minutes==minutes}.estimatedMinutes)
        }
        assertEquals(before,input)
    }
    @Test fun aBusyOrNewlyRefusedProposalCannotBeOpened() {
        val scene=mutableStateOf(scene());val busy=mutableStateOf(true);val opened=AtomicReference<Plan?>()
        compose.setContent {MaterialTheme {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                NextSportSession2027(scene.value,onPreview={plan, _ -> opened.set(plan)},busy=busy.value)
            }
        }}
        compose.onNodeWithTag("next-sport-session-preview").performScrollTo().assertIsNotEnabled()
        assertNull(opened.get())
        compose.runOnIdle {
            scene.value=NextSportSessionBinding.of(pack,input.copy(declined=true),now,null,45,zone=ZoneId.of("UTC"))
            busy.value=false
        }
        compose.awaitOrDump("proposition refusée après le repos choisi") {
            compose.onAllNodesWithTag("next-sport-session-refused").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("next-sport-session-preview").assertDoesNotExist()
        assertEquals(LiveRegionMode.Polite,compose.onNodeWithTag("next-sport-session-refused")
            .fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        assertNull(opened.get())
    }
}
