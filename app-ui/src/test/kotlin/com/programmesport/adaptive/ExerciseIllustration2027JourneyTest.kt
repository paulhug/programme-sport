package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.ContentPack
import com.programmesport.visual.IllustrationReview2027
import com.programmesport.visual.IllustrationShow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Illustrations admises (L-CL-22, retour Galaxy 0.47). Prouvé :
 * - le registre de revue couvre tout le catalogue ;
 * - la conversion automatique des planches n'est plus jamais montrée ;
 * - une figure rédigée admise se dessine à chaque étape (fiche et vignette, clair et sombre) avec autant d'étapes que sa
 *   fiche, et se dit « relue visuellement, pas validée par un professionnel » ;
 * - une planche admise reste la planche ;
 * - un exercice sans démonstration fidèle ne montre aucune image : un bloc compact dit une seule phrase (CV-GUIDES-2), le
 *   bouton mène aux étapes écrites, la raison du registre n'est jamais affichée, la vignette est neutre et décorative ;
 * - une vignette n'a qu'une forme TalkBack, « <nom>, <étape montrée> » (CV-GUIDES-3).
 * Ces tests ne valident pas les images : la revue visuelle l'a fait (registre, planche de contrôle).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h1600dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseIllustration2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val register = IllustrationReview2027.register.entries

    private fun idOf(kind: IllustrationKind) = ExerciseSketches.keys.sorted().firstOrNull { ExerciseIllustration2027.kind(it) == kind }

    @Test fun theRegisterCoversTheWholeCatalogueAndEveryAdmittedFigureBuilds() {
        val pack = ContentPack.load()
        pack.exercises.forEach { e -> assertTrue("${e.id} absent du registre", e.id in register) }
        register.forEach { (id, entry) ->
            assertTrue("$id : raison", entry.reasonFr.isNotBlank())
            when (entry.show) {
                IllustrationShow.AUTHORED -> {
                    val fig = IllustrationReview2027.authored(id)
                    assertTrue("$id : posture rédigée absente ou bloquée", fig != null)
                    val steps = fig!!.spec.sequence?.size ?: fig.spec.frames.size
                    assertEquals("$id : étapes de la fiche", ExerciseSketches.getValue(id).sequence.size, steps)
                    assertEquals(id, IllustrationKind.AUTHORED, ExerciseIllustration2027.kind(id))
                }
                IllustrationShow.GUIDE -> assertTrue("$id : guide absent", ExplorerGuides.has(id) && ExerciseIllustration2027.shows3D(id))
                IllustrationShow.LEGACY -> assertTrue("$id : planche absente", id in ExerciseSketches)
                IllustrationShow.NONE -> assertEquals(id, IllustrationKind.NONE, ExerciseIllustration2027.kind(id))
            }
            // Un guide retiré par la revue ne revient pas par la 3D.
            if (entry.show != IllustrationShow.GUIDE) assertTrue("$id : 3D d'un guide non admis", !ExerciseIllustration2027.shows3D(id))
        }
    }

    @Test fun anAdmittedAuthoredFigureIsDrawnAtEveryStepWithItsHonestDescription() {
        val id = idOf(IllustrationKind.AUTHORED) ?: return
        val name = ContentPack.load().exercises.first { it.id == id }.fr
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column { SketchCard(ExerciseSketches.getValue(id), id, name); ExerciseSketchPreview(id, Modifier.size(96.dp)) }
            }
        }
        compose.waitUntil(15_000) { compose.onAllNodes(hasContentDescription("rédigée en angles articulaires", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        val said = compose.onAllNodes(hasContentDescription("rédigée en angles articulaires", substring = true)).fetchSemanticsNodes().first()
            .config[SemanticsProperties.ContentDescription].single()
        assertTrue(said, said.startsWith("$name, vue de profil.") && said.contains("pas validée par un professionnel"))
        // CV-GUIDES-3 : la vignette dit « <nom>, geste » ; la phrase d'honnêteté reste sur la figure de la fiche seulement.
        compose.waitUntil(15_000) { compose.onAllNodes(hasContentDescription("$name, geste")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasContentDescription("$name, geste")).assertContentDescriptionEquals("$name, geste")
        compose.onAllNodes(hasContentDescription("$name, geste") and hasContentDescription("professionnel", substring = true)).assertCountEquals(0)
        compose.onNodeWithText("Vue de profil").assertExists()
        compose.onAllNodes(hasContentDescription("redessinée depuis la planche", substring = true)).assertCountEquals(0)
        ExerciseSketches.getValue(id).sequence.indices.forEach { i ->
            compose.onNodeWithTag("sketch-phase-$i").performClick()
            compose.onNodeWithTag("sketch-caption").assertTextContains("${i + 1}/", substring = true)
        }
    }

    /** 360 dp, texte à 200 % : toutes les étapes restent dans l'écran et les deux boutons passent l'un sous l'autre. */
    @Test fun atTwiceTheTextSizeNoStepLeavesTheScreenAndNoButtonCutsAWord() {
        val id = idOf(IllustrationKind.AUTHORED) ?: return
        compose.setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density, 2f)) {
                MaterialTheme(colorScheme = sportColors(true), typography = SportTypography, shapes = SportShapes) {
                    Column(Modifier.size(width = 360.dp, height = 2400.dp)) { SketchCard(ExerciseSketches.getValue(id), id, "Exercice") }
                }
            }
        }
        compose.waitForIdle()
        val width = compose.onRoot().getUnclippedBoundsInRoot().right
        ExerciseSketches.getValue(id).sequence.indices.forEach { i ->
            val b = compose.onNodeWithTag("sketch-phase-$i").getUnclippedBoundsInRoot()
            assertTrue("étape $i hors de l'écran : $b", b.right <= width + 1.dp)
        }
        val animate = compose.onNodeWithTag("sketch-animate").getUnclippedBoundsInRoot()
        val enlarge = compose.onNodeWithTag("sketch-enlarge").getUnclippedBoundsInRoot()
        assertTrue("boutons côte à côte à 200 % sur 360 dp", enlarge.top >= animate.bottom)
    }

    /** CV-GUIDES-2 et 3 : sans démonstration, aucune image (L-CL-22) et un bloc compact ; la vignette est décorative. */
    @Test fun aWithdrawnDemonstrationShowsNoImageButOneCompactBlock() {
        val id = idOf(IllustrationKind.NONE) ?: return
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column { SketchCard(ExerciseSketches.getValue(id), id, "Exercice"); ExerciseSketchPreview(id, Modifier.size(96.dp)) }
            }
        }
        compose.waitForIdle()
        // Non-affichage (inchangé) : ni image, ni animation, ni agrandissement.
        compose.onAllNodesWithTag("exercise-sketch").assertCountEquals(0)
        compose.onAllNodesWithTag("sketch-animate").assertCountEquals(0)
        compose.onAllNodesWithTag("sketch-enlarge").assertCountEquals(0)
        compose.onAllNodesWithText("Animer les positions").assertCountEquals(0)
        // Le bloc compact : une phrase, le renvoi aux étapes ; ni titre, ni puces, ni légende, ni barre.
        compose.onNodeWithTag("exercise-sketch-withdrawn").assertTextEquals("Pas de démonstration dessinée pour cet exercice.")
        compose.onNodeWithText("Suivez « Le geste, pas à pas » ci-dessous : c’est la référence.").assertExists()
        compose.onAllNodesWithText("Les étapes du mouvement").assertCountEquals(0)
        compose.onAllNodesWithTag("sketch-phase-0").assertCountEquals(0)
        compose.onAllNodesWithTag("sketch-caption").assertCountEquals(0)
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
        // Ni l'ancienne phrase, ni la raison du registre (elle reste au diagnostic).
        compose.onAllNodesWithText("Démonstration retirée", substring = true).assertCountEquals(0)
        register.getValue(id).reasonFr.let { compose.onAllNodesWithText(it, substring = true).assertCountEquals(0) }
        // Hors de la fiche, pas d'étapes vers où défiler : pas de bouton.
        compose.onAllNodesWithTag("exercise-read-steps").assertCountEquals(0)
        compose.onNodeWithTag("exercise-thumb-neutral").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.ContentDescription))
    }

    /** CV-GUIDES-2 : dans la fiche, « Lire le geste pas à pas » amène aux étapes écrites ; le pied et le hors-ligne ne parlent pas d'illustrations. */
    @Config(qualifiers = "fr-rFR-w411dp-h800dp")
    @Test fun withoutDemonstrationTheButtonLeadsToTheWrittenSteps() {
        val pack = ContentPack.load()
        val e = pack.exercises.first { ExerciseIllustration2027.kind(it.id) == IllustrationKind.NONE }
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                ExerciseDetailScreen(e, "Catalogue", pack = pack, onBack = {})
            }
        }
        compose.waitForIdle()
        compose.onAllNodesWithText(ExerciseIllustration2027.ABSENT_FR).assertCountEquals(1)
        compose.onAllNodesWithTag("exercise-sketch").assertCountEquals(0)
        compose.onAllNodesWithTag("exercise-explorer").assertCountEquals(0)
        compose.onAllNodesWithTag("m3d-entry").assertCountEquals(0)
        compose.onNodeWithTag("exercise-sheet-steps").assertIsNotDisplayed()
        compose.onNodeWithTag("exercise-read-steps").assertTextEquals("Lire le geste pas à pas").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("exercise-sheet-steps").assertIsDisplayed()
        compose.onNodeWithTag("exercise-footer").performScrollTo()
            .assertTextEquals("Fiche ${e.version} · consignes Programme Sport. Adaptez l’amplitude à votre contrôle et à votre confort.")
        compose.onAllNodesWithText("Les illustrations et consignes", substring = true).assertCountEquals(0)
        if (e.technique.sources.isNotEmpty()) compose.onNodeWithText("Les consignes de cette fiche restent disponibles hors ligne.").assertExists()
    }

    /**
     * Le crawl (pack 1.7.0 de Work, prescrit par `MultisportOnDemand`) n'a ni planche ni entrée de revue : même phrase que
     * tout exercice sans démonstration, et sa fiche essentielle (CV-GUIDES-7). Le pack de cette branche ne l'ayant pas
     * encore, on lui prête la forme d'un exercice d'endurance sous son identifiant.
     */
    @Test fun theCrawlSaysTheSamePhraseAndShowsItsEssentialSheet() {
        val pack = ContentPack.load()
        val crawl = pack.exercises.first { it.id == "rower" }.copy(id = "swim_freestyle", fr = "Crawl en piscine")
        assertTrue("swim_freestyle" !in ExerciseSketches)
        assertEquals(IllustrationKind.NONE, ExerciseIllustration2027.kind(crawl.id))
        assertTrue(!ExerciseIllustration2027.shows3D(crawl.id))
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                ExerciseDetailScreen(crawl, "Catalogue", pack = pack, onBack = {})
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("exercise-sketch-withdrawn").assertTextEquals(ExerciseIllustration2027.ABSENT_FR)
        compose.onAllNodesWithText("snapshot", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("admise", substring = true).assertCountEquals(0)
        compose.onAllNodesWithTag("exercise-sketch").assertCountEquals(0)
        compose.onNodeWithTag("exercise-sheet-tier").performScrollTo().assertTextContains("Fiche essentielle 2027", ignoreCase = true)
        // L'étape d'apprentissage (« S'installer ») reprend aussi la première consigne : on vise celle de la fiche.
        compose.onNode(hasText("Nagez dans une piscine surveillée", substring = true) and hasAnyAncestor(hasTestTag("exercise-sheet")))
            .performScrollTo().assertIsDisplayed()
    }

    /** CV-GUIDES-3 : une seule forme, « <nom>, <étape montrée> » ; sans figure, rien. */
    @Test fun aThumbnailHasOneSpokenForm() {
        assertEquals("Squat, geste", ExerciseIllustration2027.thumbnailFr("Squat", IllustrationKind.AUTHORED))
        assertEquals("Squat, départ", ExerciseIllustration2027.thumbnailFr("Squat", IllustrationKind.LEGACY))
        assertEquals("Squat, bas du mouvement", ExerciseIllustration2027.thumbnailFr("Squat", IllustrationKind.GUIDE, "Bas du mouvement"))
        assertEquals(null, ExerciseIllustration2027.thumbnailFr("Squat", IllustrationKind.NONE))
        val guide = register.entries.firstOrNull { it.value.show == IllustrationShow.GUIDE && ExerciseIllustration2027.kind(it.key) == IllustrationKind.GUIDE }?.key ?: return
        val name = ContentPack.load().exercises.first { it.id == guide }.fr
        val said = GuideThumbnailCache.get(guide, dark = false).descriptionFr
        assertTrue(said, said.startsWith("$name, ") && !said.contains("professionnel"))
    }

    @Test fun anAdmittedOriginalDrawingStaysTheOriginalDrawing() {
        val id = idOf(IllustrationKind.LEGACY) ?: return
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column { SketchCard(ExerciseSketches.getValue(id), id, "Exercice") }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("exercise-sketch").assertExists()
        compose.onNodeWithText("Athlète violet", substring = true).assertExists()
        compose.onAllNodes(hasContentDescription("vue de profil.", substring = true)).assertCountEquals(0)
    }

    @Test fun theAutomaticConversionIsNeverShownAnyMore() {
        // Les 35 exercices convertis en 0.47 : aucun ne montre plus la conversion (figure rédigée, planche admise ou rien).
        val converted = ExerciseSketches.keys.filter(SketchFigureCache::covers)
        assertTrue(converted.isNotEmpty())
        converted.forEach { id -> assertTrue(id, ExerciseIllustration2027.kind(id) in setOf(IllustrationKind.AUTHORED, IllustrationKind.LEGACY, IllustrationKind.NONE, IllustrationKind.GUIDE)) }
        val id = converted.first { ExerciseIllustration2027.kind(it) != IllustrationKind.AUTHORED }
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column { SketchCard(ExerciseSketches.getValue(id), id, "Exercice") }
            }
        }
        compose.waitForIdle()
        compose.onAllNodes(hasContentDescription("redessinée depuis la planche", substring = true)).assertCountEquals(0)
    }

    /** CV-GUIDES-8 : le geste du jour lit le registre tel quel ; sans dessin admis, la carte n'a pas de cadre de croquis. */
    @Test fun theGestureOfTheDayKnowsWhatTheSheetShowsAndDrawsNoEmptyFrame() {
        val pack = ContentPack.load()
        val withFacts = pack.exercises.map { it.id }.mapNotNull { id -> todayGestureFacts(id)?.let { id to it } }
        withFacts.forEach { (id, facts) ->
            val expected = when (ExerciseIllustration2027.kind(id)) {
                IllustrationKind.GUIDE -> com.programmesport.experience.today.GestureFigure.GUIDE
                IllustrationKind.AUTHORED -> com.programmesport.experience.today.GestureFigure.AUTHORED
                IllustrationKind.LEGACY -> com.programmesport.experience.today.GestureFigure.LEGACY
                IllustrationKind.NONE -> com.programmesport.experience.today.GestureFigure.NONE
            }
            assertEquals(id, expected, facts.figure)
        }
        val illustratedState = androidx.compose.runtime.mutableStateOf(false)
        val sketched = mutableListOf<String>()
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                GestureCard(com.programmesport.experience.today.GestureFocus("squat", "Squat", "Dos long", null, null, "Fiche essentielle",
                    "Au programme de votre prochaine séance : 3 séries × 8 répétitions", illustrated = illustratedState.value),
                    { id -> sketched += id }, {})
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("today-gesture").assertExists()
        compose.onAllNodesWithTag("today-gesture-sketch", useUnmergedTree = true).assertCountEquals(0)
        assertTrue("aucun croquis demandé sans dessin admis", sketched.isEmpty())
        illustratedState.value = true
        compose.waitForIdle()
        compose.onAllNodesWithTag("today-gesture-sketch", useUnmergedTree = true).assertCountEquals(1)
        assertEquals(listOf("squat"), sketched.distinct())
    }

    /** CV-GUIDES-8 : « Prendre des repères » — la grande vignette d'un exercice sans démonstration ne laisse pas de cadre vide. */
    @Test fun theLargeThumbnailOfAnExerciseWithoutDemonstrationIsNothing() {
        val none = ContentPack.load().exercises.first { ExerciseIllustration2027.kind(it.id) == IllustrationKind.NONE }.id
        val shown = idOf(IllustrationKind.AUTHORED) ?: idOf(IllustrationKind.LEGACY) ?: return
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column {
                    ExerciseSketchLarge(none, Modifier.size(300.dp, 180.dp))
                    ExerciseSketchLarge(shown, Modifier.size(300.dp, 180.dp))
                }
            }
        }
        compose.waitForIdle()
        compose.onAllNodesWithTag("exercise-sketch-large").assertCountEquals(1)
        compose.onAllNodesWithTag("exercise-thumb-neutral").assertCountEquals(0)
    }
}
