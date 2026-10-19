package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.Block
import com.programmesport.ContentPack
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Plan
import com.programmesport.Session
import com.programmesport.SetResult
import com.programmesport.Stage
import com.programmesport.Step
import com.programmesport.experience.programs.*
import com.programmesport.experience.training.DurationView
import com.programmesport.experience.training.MarkerLine
import com.programmesport.experience.training.MarkerVerdict2027
import com.programmesport.experience.training.TrainingReports
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Les batteries de tests (Sport 54, décisions ASSESSMENT-BATTERIES-EXPERIENCE-20261018) sur le banc de DÉMONSTRATION
 * ([Battery2027Demo]) : Programmes liste les batteries ; une épreuve se prépare, se note, la batterie s'interrompt (reçu,
 * « Annuler »), reprend et se termine ; une épreuve bloquée propose la prise de repères ; arrêter se confirme ; un
 * résultat supprimé et une correction se disent ; composer une batterie dit les règles avant d'écrire ; le bilan d'une
 * prise de repères dit si le test s'ouvre (CV-TESTS-3). À 360 dp × 200 %, rien n'est coupé. Les écritures sont celles du
 * prototype (en mémoire) ; l'écran le dit.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Battery2027JourneyTest {
    @get:Rule val compose = createComposeRule()

    private val dir = File(System.getProperty("captures.dir") ?: System.getenv("BATTERY_CAPTURES_DIR")
        ?: "/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/ui-captures/lot-b-batteries")
    private val writes = mutableListOf<BatteryIntent>()
    private val demo = Battery2027Demo

    private fun themed(scale: Float = 1f, content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface(Modifier.fillMaxSize()) { content() }
            }
        }
    }

    private fun host(scale: Float = 1f) = themed(scale) { Battery2027Prototype(demo.all, demo::demoResult, demo.ids(), onWrite = { writes += it }) }

    private fun capture(name: String) {
        compose.waitForIdle()
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun captureLastRoot(name: String) {
        compose.waitForIdle()
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use {
            compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)

    /** Toucher un bouton qu'un reçu peut recouvrir en bas d'écran : l'action du nœud, comme TalkBack. */
    private fun SemanticsNodeInteraction.tap() = performScrollTo().performSemanticsAction(SemanticsActions.OnClick)

    private fun assertNothingCut() {
        compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layouts = mutableListOf<TextLayoutResult>()
            n.config.getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }?.action?.invoke(layouts)
            layouts.forEach { l ->
                assertFalse("« ${l.layoutInput.text} » coupé", l.didOverflowHeight)
                (0 until l.lineCount).forEach { i -> assertFalse("« ${l.layoutInput.text} » : ellipse", l.isLineEllipsized(i)) }
            }
        }
    }

    /** Une feuille posée sur une page, dans une seule fenêtre (la vraie feuille est une fenêtre à part : la capture la refait). */
    @Composable
    private fun SheetOver(sheet: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            Page("Programmes") { BatteriesSection2027(Batteries.section(demo.all), {}, {}) }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .32f)))
            Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(max = 840.dp),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 12.dp)) {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(32.dp, 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .4f), RoundedCornerShape(2.dp)))
                    Spacer(Modifier.height(20.dp))
                    sheet()
                }
            }
        }
    }

    @Test fun aBatteryIsPreparedRecordedInterruptedResumedAndFinished() {
        host()
        compose.onNodeWithText(BATTERY_PROTOTYPE_FR).assertExists()
        compose.onNodeWithText("Batteries de tests").assertExists()
        compose.onNodeWithTag("batteries-compose").assertTextEquals("Composer une batterie").assertHeightIsAtLeast(48.dp)
        // En cours, interrompue, puis à faire : rien ne disparaît.
        text("battery-card-state-autumn").assertTextEquals("En cours · épreuve 2 sur 3")
        text("battery-card-state-summer").assertTextEquals("Interrompue · 1 épreuve sur 2 faite")
        text("battery-card-state-rentree").assertTextEquals("À faire · 3 épreuves")
        val order = compose.onAllNodes(hasTestTagStartingWith("battery-card-state-"), useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.TestTag].removePrefix("battery-card-state-") }
        assertEquals(listOf("autumn", "summer", "rentree"), order)
        capture("programmes-batteries")

        // La page : état, prochaine épreuve avec son repos réel et sa préparation, puis « Préparer l'épreuve ».
        compose.onNodeWithTag("battery-card-autumn").performClick()
        compose.waitForIdle()
        text("battery-state").assertTextEquals("En cours · épreuve 2 sur 3")
        text("battery-next-name").assertTextEquals("Tractions strictes MAX")
        text("battery-next-rest-status").assertTextEquals("Repos jusqu'à 18:35")
        compose.onNodeWithText("Au poids du corps, sans charge ajoutée.").assertExists()
        compose.onNodeWithText("Effort maximal : ne le commencez qu'après cette préparation.").assertExists()
        compose.onNodeWithTag("battery-prepare").assertTextEquals("Préparer l'épreuve").assertIsEnabled().assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("battery-back").assertTextEquals("Retour à Programmes")
        capture("batterie-en-cours")
        compose.onNodeWithTag("battery-review-a1").performScrollTo()
        text("battery-review-target-a1").assertTextContains("il manque 10 navettes", substring = true)
        text("battery-review-previous-a1").assertTextEquals("Premier résultat de ce test.")
        text("battery-review-missing-a2").assertTextEquals("Pas faite : ni échec, ni zéro.")
        text("battery-no-score").assertTextEquals("Chaque épreuve a son propre bilan : pas de note globale.")
        capture("batterie-en-cours-bilan")
        assertTrue("lire n'écrit rien", writes.isEmpty())

        // « Préparer l'épreuve » : le prototype note le résultat de démonstration à la place du test guidé, et le dit.
        compose.onNodeWithTag("battery-prepare").tap()
        compose.waitForIdle()
        assertEquals(BatteryIntent.Prepare("autumn", "a2", "pullup_max"), writes.last())
        text("battery-receipt-text").assertTextEquals("Épreuve 2 notée : 6 répétitions")
        text("battery-next-name").assertTextEquals("Planche antérieure · plafond 120 s")
        text("battery-review-target-a2").assertTextEquals("Cible : 8 répétitions · il manque 2 répétitions")
        text("battery-review-previous-a2").assertTextEquals("La fois précédente (11 septembre) : 5 répétitions · 1 répétition de plus")

        // Interrompre : réversible, reçu avec « Annuler » ; les épreuves non faites restent à faire.
        compose.onNodeWithTag("battery-interrupt").assertTextEquals("Interrompre la batterie").tap()
        compose.waitForIdle()
        assertEquals(BatteryIntent.Interrupt("autumn"), writes.last())
        text("battery-receipt-text").assertTextEquals("Batterie interrompue")
        text("battery-state").assertTextEquals("Interrompue · 2 épreuves sur 3 faites")
        text("battery-notice").assertTextEquals("Les épreuves non faites restent à faire : ni échec, ni zéro.")
        compose.onAllNodesWithTag("battery-next").assertCountEquals(0)
        compose.onNodeWithTag("battery-title").performScrollTo()
        capture("batterie-interrompue")
        compose.onNodeWithTag("battery-receipt-undo").assertTextEquals("Annuler").performClick()
        compose.waitForIdle()
        assertEquals(BatteryIntent.Undo(BatteryIntent.Interrupt("autumn")), writes.last())
        text("battery-state").assertTextEquals("En cours · épreuve 3 sur 3")
        text("battery-receipt-text").assertTextEquals("Modification annulée")

        // Interrompre encore, puis reprendre : « Reprise », ce qui est gardé est dit.
        compose.onNodeWithTag("battery-interrupt").tap()
        compose.onNodeWithTag("battery-primary").assertTextEquals("Reprendre la batterie").tap()
        compose.waitForIdle()
        assertEquals(BatteryIntent.Resume("autumn"), writes.last())
        text("battery-state").assertTextEquals("Reprise · épreuve 3 sur 3")
        text("battery-notice").assertTextEquals("Reprise le 8 octobre : les épreuves faites avant sont gardées.")
        text("battery-receipt-text").assertTextEquals("Batterie reprise")

        // La dernière épreuve : la batterie est faite ; plus d'action ; chaque épreuve a son bilan.
        compose.onNodeWithTag("battery-prepare").tap()
        compose.waitForIdle()
        text("battery-receipt-text").assertTextEquals("Batterie faite. Épreuve 3 notée : 2 min 15 s")
        text("battery-state").assertTextEquals("Faite le 8 octobre · 3 épreuves")
        compose.onAllNodesWithTag("battery-next").assertCountEquals(0)
        compose.onAllNodesWithTag("battery-stop").assertCountEquals(0)
        compose.onAllNodesWithTag("battery-interrupt").assertCountEquals(0)
        compose.onNodeWithTag("battery-title").performScrollTo()
        capture("batterie-faite")
        compose.onNodeWithTag("battery-review-a3").performScrollTo()
        text("battery-review-target-a3").assertTextEquals("Cible : 2 min · dépassée de 15 s")
        capture("batterie-faite-bilan")
        // « Voir dans Progrès » : une navigation que le prototype ne raccorde pas, et le dit.
        compose.onNodeWithTag("battery-review-progress-a1").assertTextEquals("Voir dans Progrès").tap()
        compose.waitForIdle()
        assertEquals(BatteryIntent.OpenProgress("leger_20m"), writes.last())
        text("battery-receipt-text").assertTextEquals("Non raccordé dans le prototype : Progrès, page du test.")
        // Retour à Programmes : la carte a suivi.
        compose.onNodeWithTag("battery-back").tap()
        compose.waitForIdle()
        text("battery-card-state-autumn").assertTextEquals("Faite le 8 octobre · 3 épreuves")
    }

    @Test fun aBlockedTrialOffersTheFirstMarkersAndStoppingIsConfirmedFirst() {
        host()
        compose.onNodeWithTag("battery-card-rentree").performScrollTo().performClick()
        compose.waitForIdle()
        text("battery-state").assertTextEquals("À faire · 3 épreuves")
        text("battery-blocker-text-0").assertTextEquals("Il faut d'abord un repère facile de moins de 7 jours : deux séries faciles, sans aller à l'échec.")
        compose.onNodeWithTag("battery-prepare").assertIsNotEnabled()
        text("battery-trial-state-r2").assertTextEquals("Bloquée pour l'instant")
        compose.onNodeWithTag("battery-blocker-action-0").assertTextEquals("Faire ma première prise de repères").assertHeightIsAtLeast(48.dp)
        capture("batterie-bloquee")
        compose.onNodeWithTag("battery-blocker-action-0").performClick()
        compose.waitForIdle()
        assertEquals(BatteryIntent.FirstMarkers("pullup_max"), writes.last())
        text("battery-receipt-text").assertTextEquals("Non raccordé dans le prototype : première prise de repères, dans Tests physiques.")
        // Arrêter : sans retour, confirmé avant ; rien n'est écrit tant qu'on ne confirme pas.
        compose.onNodeWithTag("battery-stop").assertTextEquals("Arrêter cette batterie").tap()
        compose.waitForIdle()
        compose.onNodeWithText("Arrêter cette batterie ?").assertExists()
        compose.onNodeWithText("Elle ne pourra pas être reprise. Les épreuves faites restent dans Progrès ; les autres ne seront pas faites, ni échec, ni zéro.").assertExists()
        assertFalse(writes.any { it is BatteryIntent.Stop })
        captureLastRoot("batterie-arreter-confirmation")
        compose.onNodeWithTag("battery-stop-keep").assertTextEquals("Garder la batterie")
        compose.onNodeWithTag("battery-stop-confirm").assertTextEquals("Arrêter la batterie").performClick()
        compose.waitForIdle()
        assertEquals(BatteryIntent.Stop("rentree"), writes.last())
        text("battery-state").assertTextEquals("Arrêtée · aucune épreuve faite")
        text("battery-receipt-text").assertTextEquals("Batterie arrêtée")
        compose.onAllNodesWithTag("battery-receipt-undo").assertCountEquals(0)
    }

    @Test fun aDeletedResultAndACorrectionAreSaidInWords() {
        host()
        compose.onNodeWithTag("battery-card-summer").performScrollTo().performClick()
        compose.waitForIdle()
        text("battery-state").assertTextEquals("Interrompue · 1 épreuve sur 2 faite")
        text("battery-notice").assertTextEquals("Un résultat a été supprimé : l'épreuve 2 est à refaire.")
        text("battery-trial-state-s2").assertTextEquals("Résultat supprimé : à refaire")
        compose.onNodeWithTag("battery-primary").assertTextEquals("Reprendre la batterie")
        capture("batterie-resultat-supprime")
        compose.onNodeWithTag("battery-review-s1").performScrollTo()
        text("battery-review-corrected-s1").assertTextEquals("Corrigé après coup : « Chronomètre lancé trop tard »")
        text("battery-review-missing-s2").assertTextEquals("Résultat supprimé : épreuve à refaire.")
        capture("batterie-resultat-supprime-bilan")
    }

    @Test fun composingABatterySaysTheRulesBeforeWritingThenCreatesIt() {
        host()
        compose.onNodeWithTag("batteries-compose").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("battery-form-submit").performScrollTo().assertTextEquals("Créer la batterie").performClick()
        text("battery-form-name-error").assertTextEquals("Donnez un nom à la batterie.")
        text("battery-form-trials-error").assertTextEquals("Choisissez au moins une épreuve.")
        compose.onNodeWithTag("battery-form-name").performScrollTo().performTextInput("Rentrée")
        compose.onNodeWithTag("battery-form-pick-leger_20m").performScrollTo().performClick()
        compose.onNodeWithTag("battery-form-pick-cooper_720").performScrollTo().performClick()
        compose.onNodeWithTag("battery-form-submit").performScrollTo().performClick()
        text("battery-form-rest-error-1").assertTextEquals("Après un effort maximal, prévoyez au moins 4 h de repos : choisissez « 4 h » ou « Le lendemain ».")
        assertFalse("rien n'est écrit avant que tout soit juste", writes.any { it is BatteryIntent.Create })
        compose.onNodeWithTag("battery-form-rest-1-1440").performScrollTo().assertTextEquals("Le lendemain").performClick()
        compose.onNodeWithTag("battery-form-submit").performScrollTo().performClick()
        compose.waitForIdle()
        val create = writes.last() as BatteryIntent.Create
        assertEquals(listOf("leger_20m", "cooper_720"), create.battery.items.map { it.protocolId })
        assertEquals(listOf(0, 1440), create.battery.items.map { it.restMinutesBefore })
        assertEquals("Rentrée", create.battery.name)
        text("battery-receipt-text").assertTextEquals("Batterie créée")
        text("battery-state").assertTextEquals("À faire · 2 épreuves")
        text("battery-next-name").assertTextEquals("Luc Léger · navettes de 20 m")
        // « Annuler » retire la batterie créée et ramène à Programmes.
        compose.onNodeWithTag("battery-receipt-undo").performClick()
        compose.waitForIdle()
        assertEquals(BatteryIntent.Undo(create), writes.last())
        compose.onAllNodes(hasTestTagStartingWith("battery-card-state-"), useUnmergedTree = true).assertCountEquals(3)
    }

    @Test fun captureTheFormEmptyWithItsErrorsThenFilled() {
        var draft by mutableStateOf(BatteryDraft())
        var checked by mutableStateOf(true)
        themed { SheetOver { BatteryForm2027(draft, { draft = it }, if (checked) BatteryForm.check(draft, demo.protocols) else null, demo.protocols, {}, {}) } }
        text("battery-form-name-error").assertTextEquals("Donnez un nom à la batterie.")
        capture("feuille-composer-erreurs")
        draft = BatteryDraft("Sélection automne", listOf(TrialDraft("leger_20m", targetText = "${demo.legerTotal + 10}"),
            TrialDraft("pullup_max", 15, "8"), TrialDraft("plank_120", 5, "120")))
        compose.waitForIdle()
        compose.onAllNodesWithTag("battery-form-name-error", useUnmergedTree = true).assertCountEquals(0)
        compose.onNodeWithTag("battery-form-rest-1-15").assertIsSelected()
        compose.onNodeWithText("navettes au total", useUnmergedTree = true).assertExists()
        listOf("battery-form-up-1", "battery-form-down-1", "battery-form-remove-1").forEach { compose.onNodeWithTag(it).assertHeightIsAtLeast(48.dp) }
        capture("feuille-composer")
        checked = false
    }

    @Test fun theFirstMarkersRecapSaysWhetherThePullupTestOpens() {
        val exercises = ContentPack.load().exercises.associateBy { it.id }
        val start = demo.at("2026-10-08T18:00")
        val main = Step("first-markers-pullup-pullup", "pullup", Block.MAIN, 2, reps = 2, rest = 120, load = Load(LoadKind.BODYWEIGHT), rir = 3,
            instruction = "Traction.", purpose = "Première prise de repères.")
        val sets = (1..2).map { SetResult("r$it", main.id, "pullup", Block.MAIN, it, start + it * 180_000L, Load(LoadKind.BODYWEIGHT), reps = 2, rir = 3, realRest = 100, techniqueOk = true) }
        val s = Session("s1", Plan("first-markers-pullup", "Tractions · première prise de repères", "strength", listOf(main)), start, null, Stage.COMPLETE,
            actual = sets, done = setOf(main.id), finished = start + 15 * 60_000L)
        var verdict by mutableStateOf(MarkerVerdict2027("pullup_max", start))
        var opened: MarkerLine? = null
        themed {
            TrainingRecap2027(TrainingReports.of(s, exercises, DurationView.Elapsed(15 * 60_000L), demo.zone, verdict, s.finished!!), {}, {},
                openMarker = { opened = it })
        }
        text("training-recap-marker-text").assertTextEquals("Repère retenu : vous pouvez préparer le test de tractions jusqu'au 15 octobre.")
        compose.onNodeWithTag("training-recap-marker-action").assertTextEquals("Préparer le test de tractions").assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("pullup_max", opened?.protocolId)
        capture("bilan-prise-de-reperes-retenu")
        verdict = MarkerVerdict2027("pullup_max", null, listOf("Repos réel supérieur au repos prescrit : conditions différentes."))
        compose.waitForIdle()
        text("training-recap-marker-text").assertTextEquals("Repère non retenu : repos plus long que prévu. Refaites la prise de repères pour préparer le test.")
        compose.onNodeWithTag("training-recap-marker-action").assertTextEquals("Refaire la prise de repères")
        capture("bilan-prise-de-reperes-non-retenu")
    }

    @Config(qualifiers = "fr-rFR-w360dp-h2000dp")
    @Test fun atLargeTextOnASmallScreenNothingIsCut() {
        var view by mutableIntStateOf(0)
        themed(2f) {
            when (view) {
                0 -> Battery2027Prototype(demo.all, demo::demoResult, demo.ids())
                1 -> Page("") { Battery2027(Batteries.scene(demo.autumnInput), {}, {}) }
                2 -> Page("") { Battery2027(Batteries.scene(demo.rentreeInput), {}, {}) }
                3 -> Page("") { Battery2027(Batteries.scene(demo.summerInput), {}, {}) }
                else -> SheetOver { BatteryForm2027(BatteryDraft("Sélection automne", listOf(TrialDraft("leger_20m"), TrialDraft("pullup_max", 15, "8"))),
                    {}, BatteryForm.check(BatteryDraft("", listOf(TrialDraft("leger_20m"), TrialDraft("cooper_720", 10))), demo.protocols), demo.protocols, {}, {}) }
            }
        }
        assertNothingCut()
        compose.onNodeWithTag("batteries-compose").assertHeightIsAtLeast(48.dp)
        capture("programmes-batteries-360dp-200")
        listOf(1 to "batterie-en-cours-360dp-200", 2 to "batterie-bloquee-360dp-200", 3 to "batterie-resultat-supprime-360dp-200",
            4 to "feuille-composer-360dp-200").forEach { (v, name) ->
            view = v
            compose.waitForIdle()
            assertNothingCut()
            capture(name)
            if (v in 1..3) {
                compose.onNodeWithTag("battery-bilan").let { if (v != 2) { it.performScrollTo(); compose.waitForIdle(); assertNothingCut(); capture("$name-bilan") } }
            }
        }
        compose.onNodeWithTag("battery-form-rest-1-10").assertHeightIsAtLeast(48.dp)
    }

    private fun hasTestTagStartingWith(prefix: String) = SemanticsMatcher("tag commençant par $prefix") {
        it.config.getOrElseNullable(SemanticsProperties.TestTag) { null }?.startsWith(prefix) == true
    }
}
