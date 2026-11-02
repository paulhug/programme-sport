package com.programmesport.adaptive

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.chemin.c5.D35CanonicalDeclarations
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionDeclarations2027Test {
    @get:Rule val compose = createComposeRule()

    @Test fun declarationTypesAndSchoolFieldsRemainReadableAtTwoHundredPercentWithoutDefaults() {
        var dark by mutableStateOf(false)
        var prepared: Triple<String, String, Map<String, String>>? = null
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                    Column(Modifier.size(360.dp, 720.dp).verticalScroll(rememberScrollState())) {
                        AmbitionDeclarations2027(emptyList(), false, null, null, true,
                            { label, scope, fields, sourceId -> assertNull(sourceId); prepared = Triple(label, scope, fields) },
                            {}, {}, {}, {})
                    }
                }
            }
        }
        compose.onNodeWithTag("ambition-declarations-toggle").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-new").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-label").performScrollTo().performTextReplacement("SYNTHETIC · mon enchaînement")
        compose.onNodeWithTag("ambition-declaration-kind-personal_multisport_brick").assertIsNotSelected()
        assertNull(prepared)
        compose.onNodeWithTag("ambition-declaration-kind-personal_multisport_brick").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-sequence-bike→run").assertIsNotSelected()
        compose.onNodeWithTag("ambition-declaration-sequence-run→bike").assertIsNotSelected()
        compose.onNodeWithTag("ambition-declaration-sequence-bike→run").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-declaration-prepare").performScrollTo().performClick()
        assertEquals(D35CanonicalDeclarations.BRICK, prepared!!.second)
        assertEquals(mapOf("sequence" to "bike→run"), prepared!!.third)
        compose.onNodeWithTag("ambition-declaration-kind-autonomous_supervised_pool").performScrollTo().performClick()
        compose.onAllNodesWithText("Oui").assertCountEquals(2)
        compose.onAllNodesWithText("Oui").onFirst().assertIsNotSelected()
        for (theme in listOf(false, true)) {
            compose.runOnIdle { dark = theme }
            for (label in listOf("Enchaînement personnel HYROX", "Enchaînement multisport personnel", "Pratique en piscine surveillée")) {
                val node = compose.onNodeWithText(label).performScrollTo().fetchSemanticsNode()
                val layouts = mutableListOf<TextLayoutResult>()
                node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
                assertFalse("360 dp / 200 %, dark=$theme: $label", layouts.any { it.hasVisualOverflow })
            }
            compose.onNodeWithText("Longueur du bassin en mètres").performScrollTo().assertExists()
        }
    }
}
