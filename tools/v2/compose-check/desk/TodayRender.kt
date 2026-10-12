@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.adaptive.*
import com.programmesport.experience.today.*
import com.programmesport.visual.guide.ExerciseGuide2027
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.imageio.ImageIO

/** Bas d'Aujourd'hui 2027 sur des données de DÉMONSTRATION (activités, objectifs synthétiques ; repères du vrai guide du développé couché). */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val now = ZonedDateTime.of(2026, 10, 10, 18, 0, 0, 0, ZoneId.of("Europe/Paris"))
    val today = now.toLocalDate()
    val bench = ExerciseGuide2027.parse(File("exercise-visual-2027/src/main/resources/guides/bench.json").readText())
    val facts = mapOf("bench" to GestureFacts(bench.cues.map { it.detailFr }, bench.errors.map { it.titleFr to it.fixFr }, "Guide complet"))
    fun st(id: String, ex: String, b: Block, sets: Int, reps: Int) = Step(id, ex, b, sets, reps, rest = 90, instruction = "", purpose = "")
    val plan = Plan("p", "Haut du corps", "strength", listOf(st("w", "arm_circle", Block.WARMUP, 1, 10), st("m1", "bench", Block.MAIN, 4, 6), st("m2", "pullup", Block.MAIN, 3, 5)))
    val acts = listOf(
        DayActivity("a1", today, "Musculation", 2700, sportKey = "strength"), DayActivity("a2", today.minusDays(1), "Course", 2520, sportKey = "run"),
        DayActivity("a3", today.minusDays(2), "Marche", null, sportKey = "walk"), DayActivity("a4", today.minusDays(3), "Vélo", 4200, sportKey = "bike"),
        DayActivity("a5", today.minusDays(3), "Musculation", 1800, sportKey = "strength"), DayActivity("a6", today.minusDays(5), "Natation", 2400, needsReview = true, sportKey = "swim"),
        DayActivity("a7", today.minusDays(9), "Course", 3000, sportKey = "run"), DayActivity("a8", today.minusDays(11), "Musculation", 3300, sportKey = "strength"),
    )
    val inputs = TodayInputs(now, Trajectory.Ready(listOf(PlannedSession(plan, 45, "modérée", "haute", listOf("Force")))), activities = acts,
        exerciseNames = mapOf("bench" to "Développé couché à la barre", "pullup" to "Tractions pronation"),
        goals = listOf(TodayGoal("g1", "10 km en moins d'une heure", today.plusDays(9)), TodayGoal("g2", "Traction stricte × 8"), TodayGoal("g3", "Gainage 2 min", today.plusDays(45))))
    val scene = TodayComposer(null, GestureSource { facts[it] }).compose(inputs)
    runSkikoComposeUiTest(DeskWindow.canvas(1500f), DeskWindow.density) {
        mainClock.autoAdvance = false
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            WeekModule(scene.rhythm!!, 13, false) {}
                            GestureCard(scene.gesture!!, { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("croquis") } }) {}
                            CapModule(scene.cap!!) {}
                        }
                    }
                }
            }
        }
        repeat(40) { mainClock.advanceTimeByFrame() }
        ImageIO.write(onRoot().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}today-lower.png"))
        println("capture today-lower")
    }
}
