package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.programmesport.Observation
import com.programmesport.Origin
import com.programmesport.Source
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Corriger et supprimer une mesure à l'unité.
 *
 * Identifié au cycle 0.35, resté ouvert jusqu'à la 0.39 : les mesures étaient créables, et ni
 * modifiables ni supprimables autrement qu'en effaçant toute leur catégorie. Une valeur saisie
 * de travers n'avait donc que deux issues — la laisser fausser toutes les tendances, ou perdre
 * l'historique entier de cette mesure.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class MeasureLifecycleJourneyTest {
    @get:Rule val compose = createComposeRule()

    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()

    private val imported = Observation(
        "m1", "weight", 84.0, "kg", now - 86400000L, "UTC",
        Source(Origin.IMPORTED, "Samsung Health", at = now - 86400000L),
    )

    private fun openRawList(
        onEdit: (Observation) -> Unit = {},
        onDelete: (Observation) -> Unit = {},
    ) {
        compose.setContent {
            MaterialTheme {
                // Le panneau vit dans une `Page`, qui défile. Sans conteneur défilant ici,
                // `performScrollTo` échoue sur « Semantic Node has no parent layout with a
                // Scroll SemanticsAction » — les quatre parcours de cette liste sont tombés
                // là-dessus au run 140, et l'erreur ne parlait pas du panneau mais du test.
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ObservationProgressPanel(listOf(imported), onEdit, onDelete, now, "UTC")
                }
            }
        }
        compose.onNodeWithText("Consulter les valeurs brutes (1)").performScrollTo().performClick()
        compose.awaitOrDump("la liste des valeurs brutes ouverte") {
            compose.onAllNodesWithText("84,0 kg").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun `a measure opens its actions instead of being read-only`() {
        openRawList()
        compose.onNodeWithTag("measure-m1").performScrollTo().performClick()
        compose.awaitOrDump("la feuille d'actions de la mesure") {
            compose.onAllNodesWithText("Corriger").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText("Supprimer").onLast().assertIsDisplayed()
    }

    @Test fun `a measure offers no pause and no archive, because it is a dated fact`() {
        // Proposer ce qui n'a pas de sens est aussi trompeur que cacher ce qui en a.
        openRawList()
        compose.onNodeWithTag("measure-m1").performScrollTo().performClick()
        compose.awaitOrDump("la feuille ouverte") {
            compose.onAllNodesWithText("Corriger").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(compose.onAllNodesWithText("Mettre en pause").fetchSemanticsNodes().isEmpty())
        assertTrue(compose.onAllNodesWithText("Archiver").fetchSemanticsNodes().isEmpty())
    }

    @Test fun `deleting asks first, and says what disappears`() {
        var deleted: Observation? = null
        openRawList(onDelete = { deleted = it })
        compose.onNodeWithTag("measure-m1").performScrollTo().performClick()
        compose.awaitOrDump("la feuille ouverte") {
            compose.onAllNodesWithTag("measure-action-delete").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("measure-action-delete").performClick()
        compose.awaitOrDump("la confirmation affichée") {
            compose.onAllNodesWithText("Supprimer cette mesure ?").fetchSemanticsNodes().isNotEmpty()
        }
        assertNull("rien n'est supprimé avant la confirmation", deleted)
        // La phrase doit dire ce qui disparaît, pas seulement demander « êtes-vous sûr ».
        assertTrue(
            compose.onAllNodesWithText("tendances", substring = true).fetchSemanticsNodes().isNotEmpty()
        )
        compose.onNodeWithText("Supprimer définitivement").performClick()
        compose.awaitOrDump("la suppression demandée") { deleted != null }
        assertEquals("m1", deleted?.id)
    }

    @Test fun `editing opens the form on the measure that was chosen`() {
        var edited: Observation? = null
        openRawList(onEdit = { edited = it })
        compose.onNodeWithTag("measure-m1").performScrollTo().performClick()
        compose.awaitOrDump("la feuille ouverte") {
            compose.onAllNodesWithTag("measure-action-edit").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("measure-action-edit").performClick()
        compose.awaitOrDump("la correction demandée") { edited != null }
        assertEquals("m1", edited?.id)
    }

    // ----------------------------------------------------------------------------------------
    // Le formulaire de correction
    // ----------------------------------------------------------------------------------------

    @Test fun `correcting keeps the identifier, so it is a revision and not a duplicate`() {
        var saved: Observation? = null
        compose.setContent { MaterialTheme { ObservationForm(imported, emptyList(), {}, { saved = it }) } }
        compose.onNodeWithText("Valeur en kg").performScrollTo().performTextReplacement("83,2")
        compose.onNodeWithText("Enregistrer la mesure").performScrollTo().performClick()
        compose.awaitOrDump("la mesure corrigée") { saved != null }
        assertEquals("m1", saved?.id)
        assertEquals(83.2, saved?.value ?: 0.0, 0.001)
    }

    @Test fun `changing only context preserves the exact measured value and instant`() {
        val exact = imported.copy(value = 84.12345, at = imported.at + 56_789L)
        var saved: Observation? = null
        compose.setContent { MaterialTheme { ObservationForm(exact, emptyList(), {}, { saved = it }) } }
        compose.onNodeWithText("Appareil ou contexte · facultatif")
            .performScrollTo().performTextReplacement("Balance corrigée")
        compose.onNodeWithText("Enregistrer la mesure").performScrollTo().performClick()
        compose.awaitOrDump("le contexte corrigé sans altérer la mesure") { saved != null }
        assertEquals(exact.id, saved?.id)
        assertEquals(exact.value, saved!!.value, 0.0)
        assertEquals(exact.at, saved!!.at)
        assertEquals(exact.unit, saved!!.unit)
        assertEquals("Balance corrigée", saved!!.context)
    }

    @Test fun `a corrected imported measure stops claiming it was imported`() {
        // Une mesure corrigée à la main n'est plus la lecture de l'appareil. Le dire autrement
        // ferait passer une saisie pour une mesure, ce que la règle de provenance interdit.
        var saved: Observation? = null
        compose.setContent { MaterialTheme { ObservationForm(imported, emptyList(), {}, { saved = it }) } }
        compose.onNodeWithText("Valeur en kg").performScrollTo().performTextReplacement("83,2")
        compose.onNodeWithText("Enregistrer la mesure").performScrollTo().performClick()
        compose.awaitOrDump("la mesure corrigée") { saved != null }
        assertEquals(Origin.MANUAL, saved?.source?.origin)
        assertTrue(saved?.source?.name.orEmpty().contains("corrigée"))
    }

    @Test fun `the form says what it is about to change`() {
        compose.setContent { MaterialTheme { ObservationForm(imported, emptyList(), {}, {}) } }
        compose.onNodeWithText("Corriger la mesure").performScrollTo().assertIsDisplayed()
        assertNotNull(
            compose.onAllNodesWithText("Samsung Health", substring = true).fetchSemanticsNodes()
                .firstOrNull()
        )
    }

    @Test fun `a new measure is still a new measure`() {
        var saved: Observation? = null
        compose.setContent { MaterialTheme { ObservationForm(null, emptyList(), {}, { saved = it }) } }
        compose.onNodeWithText("Ajouter une mesure").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Valeur en kg").performScrollTo().performTextInput("79")
        compose.onNodeWithText("Enregistrer la mesure").performScrollTo().performClick()
        compose.awaitOrDump("la mesure enregistrée") { saved != null }
        assertTrue(saved?.id.orEmpty().isNotBlank())
        assertEquals("saisie manuelle", saved?.source?.name)
    }
}
