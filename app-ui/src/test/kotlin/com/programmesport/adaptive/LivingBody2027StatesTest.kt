package com.programmesport.adaptive

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * L2 — le Corps vivant sait dire qu'il ne sait pas.
 *
 * Avant, un échec de lecture et un chargement se confondaient : la figure restait un anneau qui
 * tourne, sans fin, et rien ne distinguait « je cherche encore » de « je n'y arriverai pas ».
 * L'absence de données, elle, était déjà un état lisible (le corps au repos).
 *
 * Ces états sont prouvés ici sans dépendre d'un atlas cassé : la lecture est injectée.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp")
class LivingBody2027StatesTest {

    @get:Rule val compose = createComposeRule()

    private val now = 1_800_000_000_000L

    private fun texts(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes()

    @Test
    fun `the reader runs outside the Android main thread`() {
        val onMain = java.util.concurrent.atomic.AtomicReference<Boolean?>(null)
        compose.setContent {
            LivingBody2027(emptyList(), now, motion = false) { _, _ ->
                onMain.set(android.os.Looper.myLooper() == android.os.Looper.getMainLooper())
                BodyReading.Failed("Synthetic thread witness")
            }
        }
        compose.waitUntil(10_000) { onMain.get() != null }
        org.junit.Assert.assertFalse("Body parsing and figure compilation must stay off main", onMain.get()!!)
    }

    @Test
    fun `a failed reading is said and no muscle is invented`() {
        compose.setContent {
            LivingBody2027(emptyList(), now, motion = false) { _, _ ->
                BodyReading.Failed("Lecture du corps impossible. Tes données sont conservées ; reviens dans cette vue pour réessayer.")
            }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("living-body-error", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("living-body-error", useUnmergedTree = true).assertTextContains("Lecture du corps impossible", substring = true)
        // Aucune sollicitation n'est montrée : un échec n'est pas un corps vide, c'est un échec.
        assertTrue("aucun muscle ne doit être inventé", texts("séries enregistrées").isEmpty() && texts("muscle sollicité").isEmpty())
        assertTrue("le corps au repos ne doit pas non plus mentir", texts("Corps au repos").isEmpty())
    }

    @Test
    fun `a reading in progress is not an error`() {
        compose.setContent {
            LivingBody2027(emptyList(), now, motion = false) { _, _ ->
                kotlinx.coroutines.awaitCancellation()
            }
        }
        compose.waitForIdle()
        assertTrue("la lecture en cours ne doit pas être affichée comme un échec", texts("Lecture du corps impossible").isEmpty())
        compose.onNodeWithTag("living-body", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `data without a figure keeps the data and says the figure is missing`() {
        val load = BodyLoad2027.of(emptyList(), TodayAnatomy.shared.catalog, now)
        compose.setContent {
            LivingBody2027(emptyList(), now, motion = false) { _, _ -> BodyReading.Read(load, null) }
        }
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("living-body-no-figure", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("living-body-no-figure", useUnmergedTree = true).assertTextContains("Figure indisponible", substring = true)
        // Les données du journal restent affichées : elles sont vraies même sans figure.
        compose.onNodeWithTag("living-body", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `an empty journal rests and says so`() {
        compose.setContent { LivingBody2027(emptyList(), now, motion = false) }
        compose.waitUntil(10_000) { texts("Corps au repos").isNotEmpty() }
        assertTrue("le corps au repos doit être dit", texts("Corps au repos").isNotEmpty())
        assertEquals(0, texts("séries enregistrées").size)
    }
}
