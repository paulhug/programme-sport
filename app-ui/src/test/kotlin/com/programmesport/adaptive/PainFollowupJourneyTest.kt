package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34, 35, 36],
    qualifiers = "fr-rFR-w411dp-h891dp",
    application = TestSportApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PainFollowupJourneyTest {
    @get:Rule val compose = createComposeRule()

    private fun click(text: String) =
        compose.onNode(hasText(text) and hasClickAction()).performScrollTo().performClick()

    private fun field(label: String, value: String) =
        compose.onNodeWithText(label).performScrollTo().performTextReplacement(value)

    private fun choose(label: String, value: String) {
        compose.onNodeWithTag("choice-$label").performScrollTo().performClick()
        compose
            .onNode(hasText(value) and hasClickAction() and !hasSetTextAction())
            .performScrollTo()
            .performClick()
    }

    private fun capture(name: String) {
        val file = File("build/screenshots/$name-api${android.os.Build.VERSION.SDK_INT}.png")
        file.parentFile!!.mkdirs()
        val bitmap = compose.runOnIdle {
            val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                view.draw(android.graphics.Canvas(it))
            }
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun frontAndBackKeepTheUsersLeftSideAndDraftAcrossRecreation() {
        var saved: Pain? = null
        val restoration = StateRestorationTester(compose)
        restoration.setContent { MaterialTheme { PainForm(null, {}, { saved = it }) } }
        field("Intensité de 0 à 10", "3")
        field("Contexte d’apparition", "Après un mouvement")
        click("Enregistrer")
        assertNull(saved) // no implicit left-knee diagnosis from defaults
        compose.onNodeWithTag("body-view-front").performScrollTo()
        val leftFront = compose.onNodeWithTag("body-front-epaule-gauche")
        val rightFront = compose.onNodeWithTag("body-front-epaule-droit")
        assertTrue(
            leftFront.fetchSemanticsNode().boundsInRoot.center.x >
                rightFront.fetchSemanticsNode().boundsInRoot.center.x
        )
        leftFront.performScrollTo().performClick()
        compose.onNodeWithTag("body-selection").assertTextEquals("Sélection : Épaule · Gauche")
        compose.onNodeWithTag("body-view-front").performScrollTo()
        capture("47-douleur-avant")
        compose.onNodeWithTag("body-view-back").performScrollTo().performClick()
        val leftBack = compose.onNodeWithTag("body-back-epaule-gauche")
        val rightBack = compose.onNodeWithTag("body-back-epaule-droit")
        assertTrue(
            leftBack.fetchSemanticsNode().boundsInRoot.center.x <
                rightBack.fetchSemanticsNode().boundsInRoot.center.x
        )
        leftBack.performScrollTo().performClick()
        click("Précisions et suivi facultatifs")
        choose("Sensation perçue", "Je ne sais pas")
        field("Mouvement déclencheur · facultatif", "Lever le bras")
        field("Date de réévaluation · facultatif", "2026-09-20 15:00")
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithTag("body-view-back").assertIsSelected()
        compose
            .onNodeWithText("Mouvement déclencheur · facultatif")
            .assertTextContains("Lever le bras")
        compose.onNodeWithTag("body-view-back").performScrollTo()
        capture("48-douleur-arriere")
        click("Enregistrer")
        assertEquals("gauche", saved!!.side)
        assertEquals("back", saved!!.bodyView)
        assertEquals("unknown", saved!!.perceivedKind)
        assertEquals(parseDate("2026-09-20 15:00"), saved!!.reviewAt)
    }

    @Test
    fun editingUsingTheListPreservesLegacyExpiryAndHiddenFollowupFields() {
        val old =
            Pain(
                "legacy",
                "other",
                "bilateral",
                2,
                parseDate("2026-09-14 10:00"),
                "Au repos",
                setOf("no_heavy"),
                until = parseDate("2026-09-25 12:00"),
                medicalAdvice = "Avis consigné",
                trigger = "Mouvement décrit",
                reviewAt = parseDate("2026-09-21 10:00"),
            )
        var saved: Pain? = null
        compose.setContent { MaterialTheme { PainForm(old, {}, { saved = it }) } }
        choose("Zone", "Dos")
        choose("Côté", "Central")
        field("Intensité de 0 à 10", "4")
        click("Précisions et suivi facultatifs") // collapse must not erase optional values
        click("Enregistrer")
        assertEquals(old.copy(zone = "dos", side = "central", intensity = 4), saved)
    }
}
