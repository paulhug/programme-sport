package com.programmesport.adaptive

import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.training.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Wave2AccessibilityTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val exercises = pack.exercises.associateBy { it.id }
    private fun session(timed: Boolean): Session {
        val step = pack.templates.flatMap { it.steps }.first { it.block != Block.WARMUP && if (timed) it.seconds != null else it.reps != null }
        return SessionReducer.start("SYNTHETIC-accessibility", Plan("SYNTHETIC-plan", "Séance synthétique", "strength", listOf(step)), 1000,
            BenchmarkClock(1000, 1000, "boot"))
    }
    @Test fun largeTextControlsAndRailHaveNamedActionsAndRealTouchTargetsInBothThemes() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        var dark by mutableStateOf(false); val s = session(false)
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography) {
                    Surface(Modifier.fillMaxSize()) { TrainingLive2027(LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(1000, 1000, "boot"))),
                        TimerReader { null }, false, {}, {}, elapsedFr = "Durée mesurée", now = { 1000 }) }
                }
            }
        }
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark = theme }
            for (tag in listOf("training-reps-minus", "training-reps-plus")) {
                compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().assertHasClickAction()
                val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
                val bounds = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot()
                assertTrue(bounds.bottom - bounds.top >= 48.dp)
                assertTrue(bounds.right - bounds.left >= 48.dp)
                assertTrue(node.config[SemanticsProperties.ContentDescription].isNotEmpty())
            }
            assertEquals(listOf("Diminuer", "Augmenter"), compose.onNodeWithTag("training-reps").fetchSemanticsNode()
                .config[SemanticsActions.CustomActions].map { it.label })
            compose.onNodeWithTag("training-rail-${s.current}").assertHasClickAction()
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            val file = File("build/screenshots/wave2-training-200-${if(theme) "dark" else "light"}.png")
            file.parentFile.mkdirs(); file.outputStream().use { image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    @Test fun anUnknownTimerNeverFallsBackToItsTargetAndBackgroundExpiryHasNoSignal() {
        val initial = session(true)
        val timer = Timer(1000, 1000, "boot", 20)
        var s by mutableStateOf(initial.copy(workTimer = timer))
        var remaining by mutableStateOf<Long?>(null)
        var tick by mutableLongStateOf(1000)
        val owner = object : LifecycleOwner { val registry = LifecycleRegistry.createUnsafe(this); override val lifecycle = registry }
        owner.registry.currentState = Lifecycle.State.RESUMED
        val feedback = mutableListOf<HapticFeedbackType>()
        compose.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner,
            LocalHapticFeedback provides object : HapticFeedback { override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { feedback += hapticFeedbackType } }) {
            MaterialTheme { TrainingLive2027(LiveSessions.scene(LiveInputs(s, exercises, ProbeClock(tick, tick, "boot"))),
                TimerReader { remaining }, false, {}, {}, now = { tick }) }
        } }
        // Libellé actuel (SessionTimerPresentation.work) : « Temps restant inconnu : l'origine du minuteur n'est plus disponible… ».
        compose.onNodeWithText("Temps restant inconnu", substring = true).assertExists()
        compose.runOnIdle { remaining = 20_000; tick += 1 }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED; remaining = 0; tick += 30_000 }
        compose.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        compose.onNodeWithText("Temps prévu écoulé", substring = true).assertExists()
        assertTrue(feedback.isEmpty())
        assertTrue(s.actual.isEmpty())
    }
}
