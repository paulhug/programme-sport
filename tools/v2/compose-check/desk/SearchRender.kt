@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
package demo2027

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import com.programmesport.*
import com.programmesport.adaptive.*
import com.programmesport.experience.search.*
import java.io.File
import javax.imageio.ImageIO

/** Captures de la recherche globale sur le catalogue réel et deux objets personnels de DÉMONSTRATION. */
fun main(args: Array<String>) {
    val out = File(args[0]).apply { mkdirs() }
    val dark = args.getOrNull(1) == "dark"
    val pack = Codec.json.decodeFromString(Pack.serializer(), File("content/src/main/resources/base-fr.json").readText())
    val items = pack.exercises.map { e -> SearchItem(SearchKind.EXERCISE, e.id, e.fr, listOf("Force", e.en).joinToString(" · "), aliases = listOf(e.en) + e.aliases) } +
        pack.equipment.map { SearchItem(SearchKind.EQUIPMENT, it.id, it.name, "Matériel du catalogue") } +
        pack.templates.map { SearchItem(SearchKind.TEMPLATE, it.id, it.name, "Séance type · ${it.steps.size} étapes") } +
        pack.glossary.map { SearchItem(SearchKind.DEFINITION, it.id, it.term, it.definition, aliases = it.aliases, body = listOf(it.definition)) } +
        listOf(SearchItem(SearchKind.GOAL, "g1", "Faire 10 tractions strictes", "Objectif · actif", at = 3),
            SearchItem(SearchKind.ROUTE, "r1", "Boucle des étangs", "8,4 km · D+ 120 m"))
    var query by mutableStateOf("")
    runSkikoComposeUiTest(DeskWindow.size(932f), DeskWindow.density) {
        mainClock.autoAdvance = false
        fun shot(name: String) {
            repeat(30) { mainClock.advanceTimeByFrame() }
            ImageIO.write(onAllNodes(isRoot()).onLast().captureToImage().toAwtImage(), "png", File(out, "${if (dark) "dark-" else ""}$name.png"))
            println("capture $name")
        }
        setContent {
            CompositionLocalProvider(LocalContext provides android.content.Context()) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Surface {
                        val scene = GlobalSearch.scene(query, items)
                        GlobalSearch2027(query, { query = it }, scene, true, {}, {}, {}, {})
                    }
                }
            }
        }
        shot("s01-empty")
        query = "traction"; shot("s02-traction")
        query = "développé coucher"; shot("s03-typo")
    }
}
