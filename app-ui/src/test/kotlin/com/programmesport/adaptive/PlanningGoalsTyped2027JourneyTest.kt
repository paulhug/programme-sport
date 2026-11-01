package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.programmesport.experience.outdoor.OutdoorRecordingPhase2027
import com.programmesport.experience.outdoor.OutingNoticeKind2027
import com.programmesport.experience.outdoor.OutingRecording
import com.programmesport.experience.outdoor.OutingRecordingInput2027
import com.programmesport.experience.planning.PlanningAgenda
import com.programmesport.experience.planning.PlanningGoals
import com.programmesport.experience.planning.PlanningRefusals
import java.io.File
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * L-CL-29 — le planning à plusieurs objectifs avec les refus typés (#127) et la barre d'une sortie qui a perdu le signal
 * (#126), sur des bancs de DÉMONSTRATION, fenêtre 360 × 640 dp et police 200 %. Captures synthétiques.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlanningGoalsTyped2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val demo = Planning2027Demo
    private val dir = File(System.getProperty("captures.dir") ?: "/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/ui-captures/planning-l-cl-29")

    private fun themed(scale: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { Surface(Modifier.fillMaxSize()) { content() } }
        }
    }
    private fun capture(name: String) {
        compose.waitForIdle(); dir.mkdirs()
        File(dir, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun assertNothingCut() {
        compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layouts = mutableListOf<TextLayoutResult>()
            n.config.getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }?.action?.invoke(layouts)
            layouts.forEach { l -> (0 until l.lineCount).forEach { i -> assertFalse("« ${l.layoutInput.text} » : ellipse", l.isLineEllipsized(i)) } }
        }
    }

    @Test fun eachGoalSaysWhatItGetsAndWhyNotAt200Percent() {
        themed(2f) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                PlanningGoals.band(demo.multiGoals)?.let { GoalsBand2027(it, {}, {}) }
                Planning2027(PlanningAgenda.scene(demo.multiGoals), {}, {}, {}, {})
            }
        }
        compose.onNodeWithTag("planning-goal-detail-demo-10k", useUnmergedTree = true).performScrollTo().assertTextEquals("1 séance pour cet objectif")
        compose.onNodeWithTag("planning-goal-detail-demo-pull", useUnmergedTree = true)
            .assertTextEquals("Pas de séance pour cet objectif · 1 séance d'un autre objectif lui sert aussi")
        compose.onNodeWithTag("planning-goal-detail-demo-endurance", useUnmergedTree = true)
            .assertTextEquals("Aucune séance à la demande ne sert cet objectif : le Coach n'en invente pas.")
        capture("01-objectifs-200")
        assertNothingCut()
        compose.onNodeWithTag("planning-unplaced-toggle").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "replié")).performClick()
        compose.onNodeWithTag("planning-unplaced-reason-0").performScrollTo().assertTextContains("Endurance générale : Aucune séance", substring = true)
        compose.onNodeWithTag("planning-unplaced-reason-1").assertTextContains("Tractions : 10 répétitions : Chaque jour libre a déjà sa séance", substring = true)
        compose.onNodeWithTag("planning-unplaced-reason-2").assertTextContains("tes 20 min déclarées ne suffisaient pas", substring = true)
        compose.onNodeWithText(PlanningRefusals.DETAIL_FR).performScrollTo().assertExists()
        compose.onNodeWithTag("planning-unplaced-detail-0").assertTextContains("Objectif Tractions", substring = true)
        capture("02-non-placees-200")
        assertNothingCut()
    }

    @Test fun theGoalSheetGivesTheTypedReasonAndTheSkippedDay() {
        val scene = PlanningAgenda.scene(demo.multiGoals)
        themed { GoalSheet2027(PlanningGoals.sheet("demo-pull", scene, demo.multiGoals)!!, {}, {}, {}, {}) }
        compose.onNodeWithTag("planning-goal-sheet-why").assertTextContains("mer. 21 oct. pour 10 km en 50 min", substring = true)
        capture("03-feuille-tractions")
    }

    @Test fun aSkippedDayIsSaidOnTheSheetOfTheGoalThatGotASession() {
        themed { GoalSheet2027(PlanningGoals.sheet("demo-10k", PlanningAgenda.scene(demo.multiGoals), demo.multiGoals)!!, {}, {}, {}, {}) }
        compose.onAllNodesWithTag("planning-goal-sheet-why").assertCountEquals(0)
        compose.onNodeWithTag("planning-goal-sheet-skipped-0").assertTextContains("Le mar. 20 oct., tes 20 min déclarées", substring = true)
    }

    @Test fun theOutingBarSaysTheLostSignalLikeTheNotification() {
        val zone = ZoneId.of("Europe/Paris"); val now = Instant.parse("2026-10-18T09:30:00Z").toEpochMilli()
        val badge = OutingRecording.badge(OutingRecordingInput2027(OutdoorRecordingPhase2027.RECORDING, 2_400.0, 18 * 60_000L, now - 90_000,
            silenceS = 90, notice = OutingNoticeKind2027.SIGNAL_LOST), now, zone)!!
        var opened = 0
        themed(2f) { LiveOutingBar(badge, { opened++ }) }
        compose.onNodeWithTag("live-outing-bar-text", useUnmergedTree = true).assertTextEquals("Sortie en cours · 2,4 km · signal GPS perdu")
        compose.onNodeWithTag("live-outing-bar").assertContentDescriptionEquals("Sortie en cours, 2,4 km, signal GPS perdu. Ouvre la page de la sortie.").performClick()
        capture("04-barre-signal-perdu-200")
        assertNothingCut()
        assert(opened == 1)
    }
}
