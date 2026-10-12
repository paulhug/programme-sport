@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.programmesport.*
import com.programmesport.adaptive.*
import com.programmesport.experience.training.*
import java.io.File
import javax.imageio.ImageIO

/**
 * Captures d'une séance enchaînée (D1) sur un plan de DÉMONSTRATION : aperçu (partition par phases, transitions
 * fondée et inconnue), puis séance vivante au changement de phase. `RENDER_MAIN=demo2027.ChainedRenderKt`.
 */
private object ChainedOwner : LifecycleOwner {
    override val lifecycle = object : androidx.lifecycle.BenchForegroundLifecycle() {
        override fun addObserver(observer: LifecycleObserver) {}
        override fun removeObserver(observer: LifecycleObserver) {}
    }
}

private fun chainedEx(id: String, fr: String, type: String = "strength") = Exercise(id, fr, fr, emptyList(), type, emptySet(), emptyMap(), emptyMap(),
    emptySet(), Technique("", "Démonstration.", "", "", "", "", ""))

private val chainedExercises = listOf(chainedEx("run", "Course", "run"), chainedEx("wall_ball", "Lancers de wall ball"),
    chainedEx("burpee", "Burpees"), chainedEx("breathing", "Respiration calme", "recovery")).associateBy { it.id }

private fun runStep(id: String, block: Block = Block.MAIN, seconds: Int = 300) =
    Step(id, "run", block, 1, seconds = seconds, rest = 0, paceLow = 330, paceHigh = 345, instruction = "Courir à l'allure prévue.", purpose = "Démonstration")

private val chainedPlan = Plan("demo-hyrox", "Course et stations", "hyrox", listOf(
    runStep("hw", Block.WARMUP, 300).copy(paceLow = 390, paceHigh = 410),
    runStep("h1"),
    Step("h2", "wall_ball", Block.MAIN, 2, 15, rest = 60, instruction = "Squat complet, lancer à la cible.", purpose = "Démonstration"),
    runStep("h3"),
    Step("h4", "burpee", Block.MAIN, 2, 10, rest = 60, instruction = "Poitrine au sol, saut bras tendus.", purpose = "Démonstration"),
    Step("hc", "breathing", Block.COOLDOWN, 1, seconds = 120, rest = 0, instruction = "Respirer calmement.", purpose = "Démonstration"),
))

private val demoChain = ChainedPlan(listOf(
    ChainedPhase("p1", 1, "run", "Course 1", listOf("h1"), "5:30 à 5:45 /km"),
    ChainedPhase("p2", 2, "hyrox", "Station · Wall ball", listOf("h2")),
    ChainedPhase("p3", 3, "run", "Course 2", listOf("h3"), "5:30 à 5:45 /km"),
    ChainedPhase("p4", 4, "hyrox", "Station · Burpees", listOf("h4")),
), listOf(ChainedTransition("p1", "p2", 30, "objectif explicite")))

fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    var live by mutableStateOf(false)
    var session by mutableStateOf(SessionReducer.start("demo-chained", chainedPlan, 1_791_540_000_000L))
    var n = 0
    fun send(c: TrainingCommand) {
        val a = when (c) {
            is TrainingCommand.Act -> Action("a${++n}", session.id, c.kind, 1_791_540_000_000L + n * 60_000L, 10_000L + n * 60_000L, "1", target = c.target)
            is TrainingCommand.Validate -> Action("a${++n}", session.id, ActionKind.VALIDATE, 1_791_540_000_000L + n * 60_000L, 10_000L + n * 60_000L, "1", c.result)
            else -> return
        }
        session = SessionReducer.apply(session, a)
    }
    runSkikoComposeUiTest(DeskWindow.size(932f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun frames(k: Int = 3) = repeat(k) { mainClock.advanceTimeByFrame() }
        fun shot(name: String) {
            frames(40)
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png"))
            println("capture $name")
        }
        fun click(tag: String) { onNodeWithTag(tag).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick); frames(20) }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context(), androidx.lifecycle.compose.LocalLifecycleOwner provides ChainedOwner) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface {
                        if (!live) TrainingPreview2027(PlanPreviews.of(chainedPlan, chainedExercises), false, null, {}, {}, {}, chain = demoChain)
                        else TrainingLive2027(LiveSessions.scene(LiveInputs(session, chainedExercises, ProbeClock(1_791_540_000_000L + n * 60_000L, 10_000L + n * 60_000L, "1"))),
                            TimerReader { null }, false, ::send, {}, newId = { "set-${session.actual.size + 1}" }, chain = demoChain)
                    }
                }
            }
        }
        frames(10); shot("c01-preview")
        click("training-preview-score-phase-p3"); shot("c02-preview-phase")
        onNodeWithTag("training-preview-phase-p2").performScrollTo(); frames(10); shot("c03-preview-phases")
        live = true; frames(10)
        click("training-validate"); click("training-ready"); shot("c04-live-run")
        click("training-validate"); shot("c05-live-transition")
        click("training-ready"); click("training-validate"); click("training-ready"); click("training-validate"); shot("c06-live-unknown-transition")
        // La séance vivante a une horloge d'affichage sans fin : on revient à l'aperçu pour que le banc se termine.
        live = false; frames(10)
    }
}
