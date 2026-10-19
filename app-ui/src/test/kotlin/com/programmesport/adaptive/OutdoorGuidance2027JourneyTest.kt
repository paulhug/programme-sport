package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.experience.outdoor.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Guidage Outdoor actif (décisions §B), sur la sortie de DÉMONSTRATION du prototype (aucune position réelle) :
 * chaque état du tableau B.2 avec ses mots, la phrase G53 telle quelle, aucune flèche sur une position imprécise, le
 * hors-tracé en teinte de prudence, la voix coupée d'un toucher, pause et reprise, la feuille « Annonces », l'arrêt
 * confirmé seulement si l'enregistrement tourne. Captures PNG dans `ui.captures.dir` (propriété système) ou par défaut.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OutdoorGuidance2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val intents = mutableListOf<GuidanceIntent2027>()
    private val dir = File(System.getProperty("ui.captures.dir")
        ?: "/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/ui-captures/outdoor-guidance-2027")

    private fun show(startAt: Int = 0, recording: Boolean = true, fontScale: Float = 1f) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                OutdoorGuidancePrototype2027(recording = recording, startAt = startAt, onIntent = { intents += it })
            }
        }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
    private fun line() = text("guidance-line")
    private fun next() { compose.onNodeWithTag("guidance-demo-next").performScrollTo().performClick(); compose.waitForIdle() }
    private fun absent(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).assertCountEquals(0)
    private fun progress() = compose.onNodeWithTag("guidance-progress").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

    @Test fun theDemoOutingWalksThroughEveryStateWithTheDecidedWords() {
        show()
        compose.onNodeWithTag("guidance-prototype-notice").assertExists()
        compose.onNodeWithTag("guidance-map-placeholder").assertExists()
        compose.onNodeWithText("Carte").assertExists()
        assertEquals("Rejoignez le tracé pour lancer le guidage.", line())
        assertEquals(0f, progress(), 0f)
        assertEquals("Arrivée non estimée : position sur le tracé inconnue", text("guidance-arrival"))
        compose.onNodeWithTag("guidance-announcements").assertExists()
        absent("guidance-pause")

        next(); assertEquals("Guidage lancé. Suivez l'itinéraire.", line())
        assertEquals("Arrivée non estimée : aucune allure mesurée encore", text("guidance-arrival"))
        next(); assertEquals("Suivez le tracé.", line())
        compose.onNodeWithTag("guidance-pictogram").assertContentDescriptionEquals("Tout droit")
        absent("guidance-distance")

        // Sur le tracé : la phrase G53 telle quelle, la flèche, la distance, puis ce qui suit à moins de 300 m.
        next(); assertEquals("Dans 120 mètres, tournez à gauche.", line())
        compose.onNodeWithTag("guidance-pictogram").assertContentDescriptionEquals("À gauche")
        assertEquals("120 m", text("guidance-distance"))
        assertEquals("Ensuite : étape Fontaine", text("guidance-second"))
        assertEquals("Reste 4,6 km", text("guidance-remaining"))
        assertEquals("≈ 40 min d'après votre allure", text("guidance-arrival"))
        assertEquals(1830 / 6400f, progress(), 1e-4f)
        compose.onNodeWithTag("guidance-pause").assertTextContains("Pause")
        absent("guidance-announcements")
        capture("01-sur-le-trace-manoeuvre")

        // Position imprécise : ni flèche ni distance.
        next(); assertEquals("Position imprécise : la manœuvre sera annoncée quand elle sera fiable.", line())
        absent("guidance-pictogram"); absent("guidance-glyph"); absent("guidance-distance"); absent("guidance-second")
        capture("02-position-imprecise")

        next(); assertEquals("Tournez à gauche maintenant.", line())
        compose.onNodeWithTag("guidance-pictogram").assertContentDescriptionEquals("À gauche")
        next(); assertEquals("Prochaine étape, Fontaine, à 140 mètres.", line())
        compose.onNodeWithTag("guidance-pictogram").assertContentDescriptionEquals("Étape")
        next(); assertEquals("Étape Fontaine.", line())

        // Hors tracé : la teinte de prudence, l'écart, la direction à vol d'oiseau, le retour au départ ; aucune flèche.
        next(); assertEquals("Vous vous éloignez du parcours · à 90 m du tracé", line())
        assertEquals("Tracé : au nord-est, à vol d'oiseau", text("guidance-second"))
        assertEquals("Revenir au départ : 2,1 km par le tracé", text("guidance-return"))
        absent("guidance-pictogram")
        compose.onNodeWithTag("guidance-glyph").assertExists()
        assertEquals(LiveRegionMode.Assertive, compose.onNodeWithTag("guidance-line").fetchSemanticsNode().config[SemanticsProperties.LiveRegion])
        val tone = sportColors(false).tertiaryContainer
        val px = compose.onNodeWithTag("guidance-top").captureToImage().toPixelMap().let { it[4, it.height - 4] }
        assertTrue("teinte de prudence, pas d'erreur : $px",
            kotlin.math.abs(px.red - tone.red) < .03f && kotlin.math.abs(px.green - tone.green) < .03f && kotlin.math.abs(px.blue - tone.blue) < .03f)
        capture("03-hors-trace")

        next(); assertEquals("Vous avez retrouvé votre itinéraire.", line())
        absent("guidance-return")
        next(); assertEquals("Suivez le tracé.", line())
        next(); assertEquals("Signal GPS perdu · dernière position il y a 1 min", line())
        compose.onNodeWithTag("guidance-progress").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Progression figée"))

        next(); assertEquals("Guidage en pause", line())
        compose.onNodeWithTag("guidance-resume").assertTextContains("Reprendre").assertHeightIsAtLeast(64.dp)
        compose.onNodeWithTag("guidance-announcements").assertExists()
        capture("04-pause")

        next(); assertEquals("Guidage repris.", line())
        next(); assertEquals("Dans 120 mètres, tournez à droite.", line())
        compose.onNodeWithTag("guidance-pictogram").assertContentDescriptionEquals("À droite")
        next(); assertEquals("Arrivée dans 120 mètres.", line())
        compose.onNodeWithTag("guidance-pictogram").assertContentDescriptionEquals("Arrivée")
        next(); assertEquals("Vous êtes arrivé.", line())
        assertEquals("Parcours terminé", text("guidance-remaining"))
        assertEquals(1f, progress(), 0f)
        absent("guidance-arrival"); absent("guidance-pause"); absent("guidance-stop")
        compose.onNodeWithTag("guidance-demo-next").assertIsNotEnabled()
        capture("05-arrivee")
    }

    @Test fun theVoiceIsCutAndRestoredInOneTouch() {
        show(startAt = 3)
        val voice = compose.onNodeWithTag("guidance-voice")
        voice.assertHeightIsAtLeast(48.dp).assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Active"))
        voice.performClick()
        voice.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Coupée"))
        assertEquals(listOf<GuidanceIntent2027>(GuidanceIntent2027.ToggleVoice), intents)
        assertEquals("la phrase reste à l'écran", "Dans 120 mètres, tournez à gauche.", line())
        voice.performClick()
        voice.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Active"))
    }

    @Test fun pauseShowsABigResumeAndResumeBringsBackTheManeuver() {
        show(startAt = 3)
        compose.onNodeWithTag("guidance-pause").performClick()
        assertEquals("Guidage en pause", line())
        compose.onNodeWithTag("guidance-pause").assertTextContains("Reprendre")
        compose.onNodeWithTag("guidance-progress").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Progression figée"))
        compose.onNodeWithTag("guidance-announcements").assertExists()
        compose.onNodeWithTag("guidance-resume").assertHeightIsAtLeast(64.dp).performClick()
        assertEquals("Dans 120 mètres, tournez à gauche.", line())
        compose.onNodeWithTag("guidance-pause").assertTextContains("Pause")
        absent("guidance-resume")
        assertEquals(listOf(GuidanceIntent2027.Pause, GuidanceIntent2027.Resume), intents)
    }

    @Test fun theAnnouncementsSheetOpensBeforeTheStartWithTheDecidedDefaults() {
        show()
        compose.onNodeWithTag("guidance-announcements").performClick()
        compose.onNodeWithTag("guidance-sheet").assertExists()
        compose.onNode(hasText("Annonces") and hasAnyAncestor(hasTestTag("guidance-sheet")), useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("announce-voice").assertIsOn()
        compose.onNodeWithTag("announce-vibration").assertIsOn()
        compose.onNodeWithTag("announce-off_route_sound").assertIsOff()
        compose.onNodeWithTag("announce-turns").assertIsOn()
        compose.onNodeWithTag("announce-waypoints").assertIsOn()
        capture("06-feuille-annonces")
        compose.onNodeWithTag("announce-waypoints").performClick().assertIsOff()
        assertEquals(listOf<GuidanceIntent2027>(GuidanceIntent2027.SetPreferences(AnnouncementPrefs2027(waypoints = false))), intents)
        compose.onNodeWithTag("guidance-sheet-close").performClick()
        absent("guidance-sheet")
        // Sur le tracé, hors pause, la feuille ne s'offre pas ; la voix reste au bandeau.
        repeat(3) { next() }
        absent("guidance-announcements")
        compose.onNodeWithTag("guidance-voice").assertExists()
    }

    @Test fun stoppingWhileRecordingAsksFirstAndTheOutingCommandStaysDistinct() {
        show(startAt = 3, recording = true)
        compose.onNodeWithTag("guidance-stop").performClick()
        compose.onNodeWithTag("guidance-stop-question").assertTextEquals("Le guidage s'arrête, l'enregistrement continue.")
        compose.onNodeWithTag("guidance-stop-cancel").performClick()
        absent("guidance-stop-question")
        assertTrue(intents.isEmpty())
        compose.onNodeWithTag("guidance-stop").performClick()
        compose.onNodeWithTag("guidance-stop-confirm").performClick()
        assertEquals(listOf<GuidanceIntent2027>(GuidanceIntent2027.StopGuidance), intents)
        assertEquals("Guidage arrêté.", line())
        absent("guidance-bottom"); absent("guidance-stop"); absent("guidance-pause")
        compose.onNodeWithTag("guidance-finish-outing").assertTextEquals("Terminer la sortie")
    }

    @Test fun withoutRecordingTheGuidanceStopsAtOnce() {
        show(startAt = 3, recording = false)
        compose.onNodeWithTag("guidance-stop").performClick()
        absent("guidance-stop-question")
        assertEquals(listOf<GuidanceIntent2027>(GuidanceIntent2027.StopGuidance), intents)
        assertEquals("Guidage arrêté.", line())
    }

    /** Banc étroit (360 dp) et police à 200 % : la phrase tient sans être coupée, la voix reste atteignable. */
    @Config(qualifiers = "fr-rFR-w360dp-h780dp")
    @Test fun largeTextOnANarrowScreenKeepsThePhraseAndTheVoiceButton() {
        show(startAt = 3, fontScale = 2f)
        assertEquals("Dans 120 mètres, tournez à gauche.", line())
        capture("07-360dp-200pc-manoeuvre")
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        listOf("guidance-line", "guidance-voice", "guidance-pictogram", "guidance-remaining").forEach { tag ->
            val b = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue("$tag dans l'écran : $b / $root", b.left >= 0f && b.right <= root.right + .5f && b.width > 0f)
        }
        compose.onNodeWithTag("guidance-voice").assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        repeat(5) { next() }
        assertEquals("Vous vous éloignez du parcours · à 90 m du tracé", line())
        capture("08-360dp-200pc-hors-trace")
    }

    @Test fun withoutAVoiceTheToggleIsDisabledAndTheBandSaysWhy() {
        val c = CueInput2027("k", CueKind2027.APPROACH, CuePriority2027.NORMAL, "Dans 120 mètres, tournez à gauche.", 120, 600.0, ManeuverKind2027.LEFT,
            setOf(CueChannel2027.VISUAL, CueChannel2027.SPEECH), null)
        val input = GuidanceInput2027(1_000L, 6_400.0, GuidanceState2027.ON_ROUTE, 480.0, 5_920.0, 4.0, ManeuverInput2027(600.0, ManeuverKind2027.LEFT), 120.0,
            null, EtaInput2027(2_280, EtaSource2027.MEASURED), null, cue = c)
        val scene = GuidanceSession2027().withVoice(VoiceAvailability2027.UNAVAILABLE).feed(input).scene(1_000L, recording = true)!!
        compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { GuidanceTopBand2027(scene, { intents += it }) } }
        compose.onNodeWithTag("guidance-voice").assertIsNotEnabled()
        compose.onNodeWithTag("guidance-voice-note").assertTextEquals(OutdoorGuidanceSession.VOICE_UNAVAILABLE_FR)
        compose.onNodeWithTag("guidance-line").assertTextEquals("Dans 120 mètres, tournez à gauche.")
    }

    @Test fun stagesShowAnHourOnlyWhenJustifiedAndForgettingAsksFirst() {
        val zone = java.time.ZoneId.of("Europe/Paris")
        val t = java.time.Instant.parse("2026-10-18T07:00:00Z").toEpochMilli()
        val input = StagesInput2027(listOf(
            StagePointInput2027("start", StageRole2027.START, "Départ", true, 0.0, t),
            StagePointInput2027("p1", StageRole2027.PAUSE, "Pause", true, 4_200.0, t + 3_900_000, declared = true, pauseSeconds = 600),
            StagePointInput2027("end", StageRole2027.FINISH, "Arrivée", true, 9_000.0, t + 9_000_000),
        ), listOf(
            StageLegInput2027("start", "p1", 4_200.0, FigureKind2027.JUSTIFIED_ESTIMATE, 3_900.0),
            StageLegInput2027("p1", "end", 4_800.0, FigureKind2027.UNCERTAIN, 4_500.0, FigureCause2027.CLIMB_NOT_COUNTED),
        ), zone)
        val stageIntents = mutableListOf<StagesIntent2027>()
        compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
            androidx.compose.foundation.layout.Column {
                OutdoorStages2027(OutdoorStages.scene(input), { stageIntents += it })
                OutdoorStageActions2027(OutdoorStages.pausedActions(positionKnown = false), { stageIntents += it })
            }
        } }
        compose.onNodeWithText("Étapes et pauses").assertExists()
        compose.onNodeWithTag("stage-time-p1").assertTextEquals("à 4,2 km · ≈ 10:05")
        compose.onNodeWithTag("stage-time-end").assertTextEquals("à 9 km · heure non estimée")
        compose.onAllNodesWithText("oadbook", substring = true).assertCountEquals(0)
        compose.onNodeWithTag("stage-remove-p1").performClick()
        assertEquals(StagesIntent2027.Remove("p1"), stageIntents.last())
        compose.onNodeWithTag("stages-forget").performClick()
        compose.onNodeWithText(OutdoorStages.forgetConfirm().bodyFr).assertExists()
        assertFalse("rien n'est effacé avant la confirmation", StagesIntent2027.Forget in stageIntents)
        compose.onNodeWithTag("stages-forget-confirm").performClick()
        assertEquals(StagesIntent2027.Forget, stageIntents.last())
        compose.onNodeWithTag("stage-action-AddPauseHere").assertIsNotEnabled()
        compose.onNodeWithTag("stage-actions-why").assertTextEquals(OutdoorStages.NO_POSITION_FR)
    }
}
