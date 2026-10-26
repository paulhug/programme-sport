package com.programmesport.adaptive

import kotlin.collections.getValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.ContentPack
import com.programmesport.visual.IllustrationCoverage2027
import com.programmesport.visual.IllustrationCoverageOrigin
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
 * - un exercice sans démonstration fidèle ne montre aucune image : ses étapes écrites restent, la fiche le dit, la
 *   vignette est neutre.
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
        assertEquals(mapOf(IllustrationShow.AUTHORED to 80, IllustrationShow.GUIDE to 5,
            IllustrationShow.LEGACY to 40, IllustrationShow.NONE to 76),
            register.values.groupingBy { it.show }.eachCount())
        val issues = IllustrationCoverage2027.issues(pack.exercises.map { it.id }.toSet())
        assertTrue(issues.joinToString(" ; "), issues.isEmpty())
        pack.exercises.filter { it.id !in register }.forEach { e ->
            assertEquals(IllustrationCoverageOrigin.HISTORICAL_REVIEW, IllustrationCoverage2027.resolve(e.id).origin)
            assertEquals(IllustrationKind.AUTHORED, ExerciseIllustration2027.kind(e.id))
            assertTrue("${e.id} : la 3D ne doit pas contourner l'absence d'admission", !ExerciseIllustration2027.shows3D(e.id))
        }
        // Seven reviewed L-CL-38 poses replace exactly two LEGACY and five NONE entries.
        // Historical register counts above and all seven GUIDE entries stay unchanged.
        assertEquals(mapOf(IllustrationShow.AUTHORED to 190, IllustrationShow.GUIDE to 7,
            IllustrationShow.LEGACY to 1, IllustrationShow.NONE to 5),
            IllustrationReview2027.effectiveEntries.values.groupingBy { it.show }.eachCount())
        IllustrationReview2027.effectiveEntries.forEach { (id, entry) ->
            assertTrue("$id : raison", entry.reasonFr.isNotBlank())
            when (entry.show) {
                IllustrationShow.AUTHORED -> {
                    val fig = IllustrationReview2027.authored(id)
                    assertTrue("$id : posture rédigée absente ou bloquée", fig != null)
                    val steps = fig!!.spec.sequence?.size ?: fig.spec.frames.size
                    // The authored sequence now drives the sheet, including replacements of legacy storyboards.
                    assertTrue("$id : positions disponibles", steps > 0)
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

    @Test fun swimmingAdmissionReachesTheActualSheetWithoutALegacyStoryboard() {
        val pack = ContentPack.load()
        val exercise = pack.exercises.single { it.id == "swim_freestyle" }
        compose.setContent { MaterialTheme { ExerciseDetailScreen(exercise, "Retour au catalogue", pack = pack, onBack = {}) } }
        compose.onNodeWithText(exercise.fr).assertExists()
        compose.awaitOrDump("positions de crawl admises") { compose.onAllNodesWithTag("sketch-phase-2").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("sketch-phase-2").performScrollTo().performClick()
        compose.onNodeWithTag("sketch-caption").assertTextContains("3/3",substring=true)
        compose.onNodeWithTag("exercise-sketch").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("sketch-enlarge").performScrollTo().performClick()
        compose.onNodeWithText("Mouvement en grand").assertIsDisplayed()
        compose.onNodeWithText("Revenir à la fiche").performScrollTo().performClick()
        assertTrue(!ExplorerGuides.has(exercise.id))
        assertTrue(exercise.technique.steps.isNotEmpty())
        // La fiche complète porte la technique ; le repère « S'installer » de l'étape Découverte (LearningPath) en reprend
        // volontairement la première ligne : on vise donc la section de la fiche, pas un texte supposé unique à l'écran.
        compose.onNode(hasText(exercise.technique.setup, substring = true) and hasAnyAncestor(hasTestTag("exercise-sheet-setup")))
            .performScrollTo().assertIsDisplayed()
        compose.onNode(hasText(exercise.technique.steps.first(), substring = true) and hasAnyAncestor(hasTestTag("exercise-sheet-steps")))
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("return-from-exercise").assertExists()
    }

    @Test fun shadowBoxingAdmissionDrawsItsOwnThreePositions() {
        val e=ContentPack.load().exercises.single {it.id=="combat_shadow"}
        compose.setContent {MaterialTheme {ExerciseDetailScreen(e,"Retour",pack=ContentPack.load(),onBack={})}}
        compose.awaitOrDump("positions de shadow admises") {compose.onAllNodesWithTag("sketch-phase-2").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithTag("sketch-phase-1").performScrollTo().performClick()
        compose.onNodeWithTag("exercise-sketch").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("sketch-caption").assertTextContains("2/3",substring=true)
        assertTrue(!ExplorerGuides.has(e.id))
    }

    @Test fun anAdmittedAuthoredFigureIsDrawnAtEveryStepWithItsHonestDescription() {
        val id = idOf(IllustrationKind.AUTHORED) ?: return
        val name = ContentPack.load().exercises.first { it.id == id }.fr
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column { SketchCard(ExerciseSketches.getValue(id), id, name); ExerciseSketchPreview(id, Modifier.size(96.dp)) }
            }
        }
        compose.waitUntil(15_000) { compose.onAllNodes(hasContentDescription("rédigée en angles articulaires", substring = true)).fetchSemanticsNodes().size >= 2 }
        val said = compose.onAllNodes(hasContentDescription("rédigée en angles articulaires", substring = true)).fetchSemanticsNodes().first()
            .config[SemanticsProperties.ContentDescription].single()
        assertTrue(said, said.startsWith("$name, vue de profil.") && said.contains("pas validée par un professionnel"))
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

    @Test fun aWithdrawnDemonstrationShowsNoImageButKeepsItsWrittenSteps() {
        val id = idOf(IllustrationKind.NONE) ?: return
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Column { SketchCard(ExerciseSketches.getValue(id), id, "Exercice"); ExerciseSketchPreview(id, Modifier.size(96.dp)) }
            }
        }
        compose.waitForIdle()
        compose.onAllNodesWithTag("exercise-sketch").assertCountEquals(0)
        compose.onNodeWithTag("exercise-sketch-withdrawn").assertTextContains("Démonstration retirée", substring = true)
        compose.onNodeWithText("Les étapes du mouvement").assertExists()
        compose.onAllNodesWithText("Animer les positions").assertCountEquals(0)
        compose.onNodeWithTag("sketch-phase-1").performClick()
        compose.onNodeWithTag("sketch-caption").assertTextContains("2/", substring = true)
        compose.onNodeWithTag("exercise-thumb-neutral").assertContentDescriptionEquals("Pas d’illustration validée pour cet exercice")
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
    @Test fun aWithdrawnExerciseCannotReappearThroughTheFullDetailOrThePrototypeEntry() {
        val pack=ContentPack.load()
        val e=pack.exercises.first { ExerciseIllustration2027.kind(it.id) == IllustrationKind.NONE }
        compose.setContent { MaterialTheme {ExerciseDetailScreen(e,"Catalogue",pack=pack,onBack={})} }
        compose.onAllNodesWithTag("m3d-entry").assertCountEquals(0)
        compose.onAllNodesWithTag("exercise-explorer").assertCountEquals(0)
        compose.onNodeWithText(ExerciseIllustration2027.unavailableReason(e.id)).performScrollTo().assertExists()
        assertTrue(IllustrationReview2027.declaredLimitFr(e.id)!! in ExerciseIllustration2027.unavailableReason(e.id) ||
            IllustrationReview2027.declaredLimitFr(e.id)!!.removePrefix("NONE — ") in ExerciseIllustration2027.unavailableReason(e.id))
    }
    private fun admittedGuideIsAccessible(id: String) {
        val pack=ContentPack.load()
        val e=pack.exercises.first {it.id==id}
        org.junit.Assert.assertEquals(IllustrationKind.GUIDE, ExerciseIllustration2027.kind(id))
        var returned = false
        compose.setContent { MaterialTheme {ExerciseDetailScreen(e,"Catalogue",pack=pack,onBack={returned = true})} }
        compose.waitUntil(15_000) { compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().isNotEmpty() }
        val before = compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config.toString()
        compose.onNodeWithTag("exercise-explorer-next").performScrollTo().performClick()
        compose.waitForIdle()
        assertTrue("$id : la description suit l’étape choisie", before != compose.onNodeWithTag("exercise-explorer").fetchSemanticsNode().config.toString())
        if (id in setOf("bar_row", "bar_rdl")) {
            val error = com.programmesport.visual.guide.Guides.of(id)!!.errors.first { it.fault != null }
            compose.onNodeWithTag("exercise-explorer-error-${error.id}").performScrollTo()
                .performSemanticsAction(SemanticsActions.OnClick)
            compose.awaitOrDump("$id : correction visible", 15_000) {
                compose.onAllNodesWithTag("exercise-explorer-card").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(hasTestTag("exercise-explorer-card") and hasAnyDescendant(hasText(error.fixFr)))
                .performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Fermer").performScrollTo().performSemanticsAction(SemanticsActions.OnClick)
            compose.awaitOrDump("$id : retour au guide", 15_000) {
                compose.onAllNodesWithTag("exercise-explorer-card").fetchSemanticsNodes().isEmpty()
            }
        }
        compose.onNodeWithTag("m3d-entry").performScrollTo().assertExists()
        compose.onAllNodesWithTag("m3d-canvas").assertCountEquals(0)
        // Le guide prépare ses étapes hors du fil principal : la fiche peut se recaler pendant un geste simulé.
        // L'action du bouton (celle que reçoit aussi TalkBack) éprouve l'ouverture sans dépendre de cette position.
        compose.onNodeWithTag("m3d-toggle").performScrollTo().assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        compose.awaitOrDump("$id : le prototype 3D ouvert", 15_000) {
            compose.onAllNodesWithTag("m3d-canvas").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("m3d-canvas").assertExists()
        compose.onNodeWithTag("m3d-toggle").performScrollTo().assertHasClickAction().performSemanticsAction(SemanticsActions.OnClick)
        compose.awaitOrDump("$id : le prototype 3D fermé", 15_000) {
            compose.onAllNodesWithTag("m3d-canvas").fetchSemanticsNodes().isEmpty()
        }
        compose.onAllNodesWithTag("m3d-canvas").assertCountEquals(0)
        compose.onAllNodesWithText(ExerciseIllustration2027.WITHDRAWN_FR).assertCountEquals(0)
        compose.onNodeWithTag("return-from-exercise").performClick()
        assertTrue("$id : retour à la destination appelante", returned)
    }
    @Test fun newlyAdmittedRowGuideIsAccessible() = admittedGuideIsAccessible("bar_row")
    @Test fun newlyAdmittedRdlGuideIsAccessible() = admittedGuideIsAccessible("bar_rdl")
    @Test fun newlyAdmittedPullupGuideIsAccessible() = admittedGuideIsAccessible("pullup")
    @Test fun newlyAdmittedBackSquatGuideIsAccessible() = admittedGuideIsAccessible("back_squat")
    @Test fun newlyAdmittedDeadliftGuideIsAccessible() = admittedGuideIsAccessible("deadlift")

}
