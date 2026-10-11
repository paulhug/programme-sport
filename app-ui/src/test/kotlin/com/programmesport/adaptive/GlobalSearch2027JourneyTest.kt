package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import com.programmesport.experience.search.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Recherche globale 2027 (recette Galaxy 0.46 : « traction » ne trouvait aucun exercice) sur le
 * **catalogue réel** et trois objets personnels de DÉMONSTRATION. Prouve : les vrais contenus sont
 * retrouvés et ouverts ; « Mes données » retire les objets personnels ; une définition s'ouvre sur
 * place ; un groupe tronqué se déplie ; une absence est dite.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlobalSearch2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val pack: Pack by lazy {
        val text = GlobalSearch2027JourneyTest::class.java.getResourceAsStream("/base-fr.json")?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: java.io.File("content/src/main/resources/base-fr.json").readText()
        Codec.json.decodeFromString(Pack.serializer(), text)
    }
    private val personal = listOf(
        SearchItem(SearchKind.GOAL, "g1", "Faire 10 tractions strictes", "Objectif · actif", at = 3),
        SearchItem(SearchKind.ROUTE, "r1", "Boucle des étangs", "8,4 km"),
    )

    private fun show(opened: MutableList<SearchHit>) {
        val items = pack.exercises.map { SearchItem(SearchKind.EXERCISE, it.id, it.fr, it.en, aliases = listOf(it.en) + it.aliases) } +
            pack.equipment.map { SearchItem(SearchKind.EQUIPMENT, it.id, it.name, "Matériel du catalogue") } +
            pack.glossary.map { SearchItem(SearchKind.DEFINITION, it.id, it.term, it.definition, aliases = it.aliases, body = listOf(it.definition)) } + personal
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                var query by remember { mutableStateOf("") }
                var mine by remember { mutableStateOf(true) }
                var expanded by remember { mutableStateOf(setOf<SearchKind>()) }
                val scene = GlobalSearch.scene(query, items, SearchScope(personal = mine), expanded = expanded)
                GlobalSearch2027(query, { query = it; expanded = emptySet() }, scene, mine, { mine = it }, { expanded = expanded + it },
                    open = { opened += it }, dismiss = {})
            }
        }
    }

    private fun type(text: String) = compose.onNodeWithText("Que cherchez-vous ?").performTextReplacement(text)

    @Test fun tractionFindsAndOpensTheRealExercise() {
        val opened = mutableListOf<SearchHit>()
        show(opened)
        compose.onNodeWithText("développé couché").assertExists() // suggestions quand rien n'est tapé
        type("traction")
        compose.onNodeWithTag("global-search-group-exercise").assertExists()
        compose.onNodeWithTag("global-search-group-equipment").assertExists()
        compose.onNodeWithTag("global-search-group-goal").assertExists()
        compose.onNodeWithTag("global-search-summary").assertTextContains("résultats", substring = true)
        compose.onNodeWithTag("global-search-hit-exercise-pullup").performScrollTo().performClick()
        assertEquals(listOf("pullup"), opened.map { it.item.id })
        // Un groupe tronqué se déplie, sans perdre ce qui était déjà montré.
        compose.onNodeWithTag("global-search-more-exercise").performScrollTo().performClick()
        compose.onNodeWithTag("global-search-hit-exercise-chinup").performScrollTo().assertExists()
        compose.onNodeWithTag("global-search-more-exercise").assertDoesNotExist()
    }

    @Test fun personalDataLeavesWithItsChipAndDefinitionsOpenInPlace() {
        val opened = mutableListOf<SearchHit>()
        show(opened)
        type("étangs")
        compose.onNodeWithTag("global-search-hit-route-r1").assertExists()
        compose.onNodeWithTag("global-search-personal").performClick()
        compose.onNodeWithTag("global-search-hit-route-r1").assertDoesNotExist()
        compose.onNodeWithTag("global-search-summary").assertTextEquals("Aucun résultat pour « étangs »")
        compose.onNodeWithTag("global-search-scope").assertTextContains("ne sont pas parcourus", substring = true)
        type("supination")
        val term = pack.glossary.first { it.term == "Supination" }
        compose.onNodeWithTag("global-search-hit-definition-${term.id}").performScrollTo().performClick()
        assertTrue("Une définition ne navigue pas", opened.isEmpty())
        type("développé coucher")
        compose.onNodeWithTag("global-search-did-you-mean").assertTextContains("Développé couché à la barre", substring = true)
    }
}
