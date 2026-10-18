package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.GeoPoint
import com.programmesport.OutdoorLocationFix
import com.programmesport.RunMode
import com.programmesport.RunningRoute
import com.programmesport.nav.CourseCues
import com.programmesport.outing.OutdoorKind
import com.programmesport.outing.Roadbook
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Écran de guidage : chaque bouton appelle le vrai [OutdoorGuidanceRuntime] ; aucun état fabriqué par l'écran. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorGuidancePanelTest {
    @get:Rule val compose = createComposeRule()
    private val dir = File(Files.createTempDirectory("guidance-ui").toFile(), "guidance")
    private var time = Instant.ofEpochMilli(1_800_000_000_000L)
    private val corner = GeoPoint(45.0054, 6.0)
    private val end = GeoPoint(45.0054, 6.00762)
    private val route = RunningRoute("synthetic-l", "Parcours synthétique en L", GeoPoint(45.0, 6.0),
        OutdoorGuidanceChainTest.densify(listOf(GeoPoint(45.0, 6.0), corner, end)), 1200.0, null, null, mode = RunMode.EASY, computedAt = 1)
    private val track = OutdoorGuidanceChainTest.densify(listOf(GeoPoint(45.0, 6.0), corner, end), 6.0)
    private val spoken = ArrayList<CourseCues.Cue>()
    private val g = OutdoorGuidanceRuntime(dir, { time }, { LocalDate.of(2027, 6, 21) }).also {
        it.output = object : GuidanceOutput {
            override fun speak(cue: CourseCues.Cue) { spoken += cue }
            override fun haptic(pattern: CourseCues.Haptic) {}
            override fun silence() {}
        }
    }
    private val here = mutableStateOf<OutdoorLocationFix?>(null)
    private fun walk(from: Int, to: Int) = track.subList(from, to).forEach { p ->
        time = time.plusSeconds(5); g.onFix(p.lat, p.lon, time.toEpochMilli(), 6.0)
        here.value = OutdoorLocationFix(p, 6.0, time.toEpochMilli() * 1_000_000L)
    }

    @Test fun everyActionDrivesTheRealGuidanceRuntime() {
        compose.setContent { MaterialTheme { Column(Modifier.verticalScroll(rememberScrollState())) { OutdoorGuidancePanel(g, route, OutdoorKind.WALK, here.value) } } }
        compose.onNodeWithTag("roadbook-add-pause").assertDoesNotExist()
        compose.onNodeWithTag("guidance-start").performClick()
        compose.waitForIdle()
        assertTrue("le bouton ouvre le moteur", g.state.value.active)
        compose.onNodeWithTag("guidance-next").assertTextContains("En attente", substring = true)

        walk(0, 60); compose.waitForIdle()
        compose.onNodeWithTag("guidance-next").assertTextContains(" dans ", substring = true)
        compose.onNodeWithTag("guidance-progress").assertExists()
        compose.onNodeWithTag("guidance-eta").assertExists()
        compose.onNodeWithTag("guidance-cue").assertExists()
        assertTrue(spoken.isNotEmpty())
        compose.onNodeWithTag("roadbook-point-${Roadbook.TRACE_FINISH}", useUnmergedTree = true).assertExists()

        // Étape déclarée à la position courante : elle entre dans le roadbook réel puis en sort.
        compose.onNodeWithTag("roadbook-add-pause").performScrollTo().performClick(); compose.waitForIdle()
        val pause = requireNotNull(g.roadbook).points.single { it.role == Roadbook.Role.PAUSE }
        compose.onNodeWithTag("roadbook-point-${pause.id}", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("roadbook-remove-${pause.id}").performScrollTo().performClick(); compose.waitForIdle()
        assertTrue(requireNotNull(g.roadbook).points.none { it.id == pause.id })
        compose.onNodeWithTag("roadbook-point-${pause.id}", useUnmergedTree = true).assertDoesNotExist()

        // Effacer le roadbook (confirmation) : seules les étapes déclarées partent, le guidage continue.
        compose.onNodeWithTag("roadbook-add-supply").performScrollTo().performClick(); compose.waitForIdle()
        assertEquals(1, g.roadbook!!.points.size)
        compose.onNodeWithTag("roadbook-forget").performScrollTo().performClick()
        compose.onNodeWithTag("roadbook-forget-confirm").performClick(); compose.waitForIdle()
        assertTrue(g.roadbook!!.points.isEmpty()); assertTrue(g.state.value.active)

        // Couper les annonces : le guidage visuel continue, plus rien n'est dit.
        compose.onNodeWithTag("guidance-mute").performScrollTo().performClick(); compose.waitForIdle()
        assertFalse(g.state.value.announcing)
        val said = spoken.size
        walk(60, 130); compose.waitForIdle()
        assertEquals(said, spoken.size)
        compose.onNodeWithTag("guidance-next").assertExists()
        compose.onNodeWithTag("guidance-mute").assertDoesNotExist()

        // Arrêt : instantané de reprise effacé, retour au bouton de lancement.
        assertTrue(File(dir, "resume.json").isFile)
        compose.onNodeWithTag("guidance-stop").performScrollTo().performClick(); compose.waitForIdle()
        assertFalse(g.state.value.active)
        assertFalse(File(dir, "resume.json").exists())
        compose.onNodeWithTag("guidance-start").assertExists()
    }
}
