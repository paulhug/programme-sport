@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.programmesport.adaptive.*
import com.programmesport.healtharchive.HealthDataStore
import java.io.File
import javax.imageio.ImageIO

private object DemoOwner : LifecycleOwner {
    override val lifecycle = object : Lifecycle() {
        override fun addObserver(observer: LifecycleObserver) {}
        override fun removeObserver(observer: LifecycleObserver) {}
    }
}

fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val records = DemoArchive.build()
    println("Archive SYNTHÉTIQUE : ${records.size} enregistrements")
    val data = HealthDataStore(records)
    val steps = args.drop(2).ifEmpty { listOf("all") }
    runSkikoComposeUiTest(DeskWindow.canvas(3000f), DeskWindow.density) {
        mainClock.autoAdvance = false
        // Horloge pilotée à la main : la minuterie d'une minute de l'écran ne doit pas faire défiler des milliers d'images.
        fun frames(n: Int = 3) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun until(timeout: Long = 60_000, condition: () -> Boolean) {
            val end = System.currentTimeMillis() + timeout
            while (true) { frames(1); if (condition()) break; check(System.currentTimeMillis() < end) { "délai dépassé" }; Thread.sleep(15) }
            frames(40)
        }
        fun shot(name: String) {
            frames(40)
            ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png"))
            println("capture $name")
        }
        fun settle(tag: String? = null) = until { (tag == null || onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()) && onAllNodesWithTag("health-loading").fetchSemanticsNodes().isEmpty() }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context(), androidx.lifecycle.compose.LocalLifecycleOwner provides DemoOwner) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface { Health2027({}, {}, { _, _ -> }, data, clock = { DemoArchive.now }) }
                }
            }
        }
        settle("health-home-headline"); shot("01-home")
        onNodeWithTag("health-family-SLEEP").also { it.performScrollTo(); frames(4) }.performClick(); settle("health-family-title")
        // Choix d'une nuit par l'action d'accessibilité : sous l'horloge manuelle de ce banc, le toucher injecté atteint la liste des
        // nuits ; le parcours (horloge automatique) vérifie, lui, qu'un toucher sur le graphe choisit la nuit sans rien ouvrir.
        repeat(3) {
            val action = onNodeWithTag("health-sleep-trend").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.CustomActions].first { it.label == "Nuit précédente" }
            runOnIdle { action.action() }; frames(4)
        }
        frames(10); shot("02-sleep")
        onAllNodesWithTag("health-night-row")[0].also { it.performScrollTo(); frames(4) }.performClick(); settle("health-night-title"); shot("03-night")
        onNodeWithTag("health-back").performClick(); settle("health-family-title")
        onNodeWithTag("health-back").performClick(); settle("health-home-headline")
        onNodeWithTag("health-family-CARDIO").also { it.performScrollTo(); frames(4) }.performClick(); settle("health-family-title"); shot("04-cardio")
        onNodeWithTag("health-family-chart-resting_heart_rate").also { it.performScrollTo(); frames(4) }.performTouchInput { click(center) }; settle("health-metric-title"); shot("05-metric-resting")
        onNodeWithTag("health-period-YEAR").also { it.performScrollTo(); frames(4) }.performClick(); settle("health-metric-chart"); shot("06-metric-year")
        onNodeWithTag("health-back").performClick(); settle("health-family-title")
        onNodeWithTag("health-back").performClick(); settle("health-home-headline")
        onNodeWithTag("health-home-fine-heart").also { it.performScrollTo(); frames(4) }.performClick(); settle("health-metric-chart")
        onNodeWithTag("health-metric-chart").also { it.performScrollTo(); frames(4) }.performTouchInput { click(percentOffset(.31f, .5f)) }; frames(10); shot("07-heart-day")
        onNodeWithTag("health-zoom-60").also { it.performScrollTo(); frames(4) }.performClick(); settle("health-metric-chart"); shot("08-heart-zoom")
        onNodeWithTag("health-back").performClick(); settle("health-home-headline")
        onNodeWithTag("health-family-ACTIVITY").also { it.performScrollTo(); frames(4) }.performClick(); settle("health-family-title"); shot("09-activity")
        onNodeWithTag("health-back").performClick(); settle("health-home-headline")
        onNodeWithTag("health-global-search").performTextInput("course")
        mainClock.advanceTimeBy(500); until { onAllNodesWithTag("health-search-episode").fetchSemanticsNodes().isNotEmpty() }; shot("10-search")
        onAllNodesWithTag("health-search-episode")[0].performClick(); settle("health-session-title"); shot("11-session")
        // La minuterie d'une minute de l'écran garderait la scène de test vivante : fin explicite du banc.
        kotlin.system.exitProcess(0)
    }
}
