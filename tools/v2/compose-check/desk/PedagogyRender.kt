@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.adaptive.*
import com.programmesport.experience.pedagogy.SessionGuides
import com.programmesport.experience.training.PlanPreviews
import java.io.File
import javax.imageio.ImageIO

/**
 * Famille 12 sur le catalogue réel : une fiche ouverte depuis une séance (dose, ce que l'exercice demande, étape,
 * lexique ouvert sur place) et l'explication d'une séance type. Banc de bureau, pas un téléphone.
 */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val pack = Codec.json.decodeFromString(Pack.serializer(), File("content/src/main/resources/base-fr.json").readText())
    val ex = pack.exercises.associateBy { it.id }
    val step = Step("s", "bench", Block.MAIN, 4, 5, null, null, Load(LoadKind.BAR_TOTAL, 57.5), 180, "3 / 1 / 1", 2, false, null, null, "Consigne.", "But.")
    val plan = pack.templates.first { it.id == "push" }
    val guide = SessionGuides.of(plan, ex, pack.qualities.associate { it.id to it.name }, pack.glossary)
    var page by mutableStateOf("sheet")
    runSkikoComposeUiTest(DeskWindow.canvas(5200f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun frames(n: Int = 30) = repeat(n) { mainClock.advanceTimeByFrame() }
        fun shot(name: String) {
            frames()
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png"))
            println("capture $name")
        }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface {
                        if (page == "sheet") Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                            ExercisePedagogy2027(ex.getValue("bench"), pack, hasFullGuide = false, step = step)
                        } else TrainingPreview2027(PlanPreviews.of(plan, ex), busy = false, error = null, onStart = {}, onDismiss = {}, openExercise = {}, guide = guide)
                    }
                }
            }
        }
        shot("p01-sheet")
        onAllNodes(SemanticsMatcher("mot du lexique") { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith("glossary-term-") == true })[0]
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        shot("p02-sheet-term")
        page = "preview"; frames()
        onNodeWithTag("training-preview-understand").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        shot("p03-session-guide")
    }
}
