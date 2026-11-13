package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.*
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.experience.actions.*
import com.programmesport.experience.ambition.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** SYNTHETIC journal, real C2/C3/C4 and canonical adoption projection; no session is persisted. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h720dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AmbitionDetail2027JourneyTest {
    @get:Rule val compose = createComposeRule()
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val revision = "synthetic-detail-r1"
    private val spec = AmbitionUnderstanding.understand("SYNTHÉTIQUE · Je veux tenir un dead hang de 60 secondes en pronation.")
    private val project = project()
    private val goal = AmbitionAdoption.goal(project, 0, now - 1)
    private val projection = AmbitionPageProjection(goal, project)
    private var scene by mutableStateOf(AmbitionPageScenes.read(goal, revision, now, projection))
    private var dark by mutableStateOf(false)
    private var action by mutableStateOf<ActionView?>(null)
    private var previewed: PathSessionCandidate? = null
    private var placementRequested: PathSessionCandidate? = null
    private var refreshing by mutableStateOf(false)
    private var refreshed = 0
    private var openedThread = 0
    private var pausePrepared = 0
    private var abandonPrepared = 0
    private var confirms = 0

    private fun project(): PathProject {
        val p = pack.tests.single { it.id == "hang_max" }
        val test = TestResult("synthetic-detail-hang", p.id, 40.0, now - 86_400_000L, true, true,
            context = "standardized", version = p.version, attempt = "synthetic-detail-hang",
            conditions = BenchmarkConditions("pronation", warmupDose = 1), seconds = 40.0)
        val input = Input(emptyList(), emptyList(), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
            Settings(timeZoneId = "UTC", weeklyMinutes = (1..7).associateWith { 180 }))
        return CheminProjector.project(listOf(spec), PathFacts(pack, SelfJournal(input, tests = listOf(test)), now, revision, true),
            mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance", scopeId = PathMethods.HANG_SCOPE,
                metric = p.metric, conditions = mapOf("protocol" to p.id, "protocol_version" to p.version,
                    "load" to "bodyweight", "grip" to "pronation"))))
    }

    private fun prepared(verb: String, after: String) = ActionView(ActionPhase.PREPARED, verb, goal.name,
        listOf(ActionChange("État", "Active", after)), "Les faits du journal sont conservés.", "Aperçu synthétique ; rien n'est écrit.")

    private fun show(withAbandon: Boolean = true, expandDetails: Boolean = true) {
        compose.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
            MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                Box(Modifier.size(360.dp, 720.dp)) {
                    AmbitionDetail2027(scene, {}, { refreshed++ }, { previewed = it },
                        onPreparePause = { pausePrepared++; action = prepared("Mettre en pause", "En pause") },
                        onPrepareAbandon = if (withAbandon) ({ abandonPrepared++; action = prepared("Abandonner cette ambition", "Abandonnée") }) else null,
                        action = action, onConfirmAction = { confirms++ }, onDismissAction = { action = null }, onUndoAction = {},
                        onOpenThread = { openedThread++ }, refreshing = refreshing,
                        onPlaceSession = { placementRequested = it })
                }
            }
        }
        }
        if (expandDetails) compose.onNodeWithTag("ambition-detail-toggle-details").performScrollTo().performClick()
    }

    @Test fun defaultReadingLeadsToTheNextSessionAndKeepsDetailsAvailableWithoutWriting() {
        show(expandDetails = false)
        compose.onNodeWithTag("space-tabs").assertDoesNotExist()
        compose.onNodeWithTag("ambition-detail-primary-session").performScrollTo().performClick()
        assertSame(scene.cap.nextSession!!.candidate, previewed)
        assertEquals(0, confirms)
        assertNull(placementRequested)
        compose.onNodeWithTag("ambition-detail-toggle-details").performScrollTo().performClick()
        compose.onNodeWithTag("space-tabs").performScrollTo().assertExists()
        compose.onNodeWithTag("ambition-detail-refresh").performScrollTo().assertExists()
    }

    private fun selectTab(key: String) {
        // SpaceTabs scrolls horizontally at 200%; bring its row into the vertical viewport first.
        compose.onNodeWithTag("space-tabs").performScrollTo()
        compose.onNodeWithTag("space-tab-$key").performScrollTo().performClick()
    }

    @Test fun realCurrentPathOpensTheExactPlanAndProofKeepsItsMeasuredNature() {
        assertTrue("Backend fixture: ${project.reasonsFr}", scene.isCurrent && scene.path.sessions.isNotEmpty())
        val first = scene.cap.nextSession!!.candidate
        val traceGuarantee = "Aucune activité existante n'est ajoutée, remplacée ou supprimée par cette révision."
        scene = scene.copy(limitsFr = scene.limitsFr + traceGuarantee)
        show()
        compose.onNodeWithText(traceGuarantee).assertDoesNotExist()
        assertTrue(scene.limitsFr.contains(traceGuarantee))
        compose.onNodeWithTag("ambition-detail-next-session").performScrollTo().performClick()
        assertSame(first, previewed)
        compose.onNodeWithTag("ambition-detail-guarantee").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ambition-detail-open-thread").performScrollTo().performClick()
        assertEquals(1, openedThread)
        selectTab("preuves")
        val proof = scene.proofs.single { it.valueFr != null }
        val said = compose.onNodeWithTag("ambition-detail-proof-${proof.id}").performScrollTo().fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription].joinToString()
        assertTrue(said, said.contains("Mesuré") && said.contains("40 secondes") && said.contains("Test enregistré"))
        assertEquals(GoalStatus.ACTIVE, goal.status)
        assertEquals(0, confirms)
    }

    @Test fun changingTheFactsRemovesOldCandidatesAndKeepsNotesExplicitlyHistorical() {
        val first = scene.cap.nextSession!!.candidate
        show()
        compose.onNodeWithTag("ambition-detail-next-session").performScrollTo().assertExists()
        scene = AmbitionPageScenes.read(goal, "synthetic-detail-r2", now, projection)
        compose.onAllNodesWithTag("ambition-detail-next-session").assertCountEquals(0)
        compose.onAllNodesWithTag("ambition-detail-next-place").assertCountEquals(0)
        compose.onAllNodesWithTag("ambition-detail-session-${first.id}").assertCountEquals(0)
        compose.onAllNodesWithTag("ambition-detail-place-${first.id}").assertCountEquals(0)
        compose.onNodeWithTag("ambition-detail-stale").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("ambition-detail-refresh").performScrollTo().performClick()
        assertEquals(1, refreshed)
        compose.onNodeWithTag("ambition-detail-toggle-notes").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-detail-saved-notes").assertTextEquals(scene.savedNotesFr!!)
            .assertTextContains("Lecture de référence conservée dans le journal.", substring = true)
        compose.onNodeWithText("Reçu de l'adoption").assertExists()
        assertEquals(goal.notes, scene.goal.notes)
        assertFalse(scene.savedNotesFr!!.contains("OUT_OF_SCOPE"))
        assertFalse(scene.savedNotesFr!!.contains("synthetic-detail-r1"))
        compose.onNodeWithTag("ambition-detail-receipt-source").assertDoesNotExist()
        compose.onNodeWithTag("ambition-detail-toggle-receipt-source").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-detail-receipt-source").assertTextEquals(goal.notes!!)
        compose.onNodeWithTag("ambition-detail-toggle-receipt-source").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-detail-receipt-source").assertDoesNotExist()
        selectTab("preuves")
        compose.onNodeWithTag("ambition-detail-proofs-unavailable").performScrollTo().assertIsDisplayed()
        selectTab("revisions")
        compose.onNodeWithTag("ambition-detail-revision-notice").performScrollTo().assertTextEquals(scene.revisionsNoticeFr)
        compose.onAllNodesWithTag("ambition-detail-revision-${goal.modified}").assertCountEquals(0)
    }

    @Test fun previewAndPlacementAreDistinctGesturesForTheExactCurrentCandidate() {
        val first = requireNotNull(scene.cap.nextSession).candidate
        show()
        compose.onNodeWithTag("ambition-detail-next-session").performScrollTo().assertIsDisplayed().performClick()
        assertSame(first, previewed)
        assertNull(placementRequested)
        assertEquals(0, confirms)
        compose.onNodeWithTag("ambition-detail-next-place").performScrollTo().assertHeightIsAtLeast(48.dp)
            .assertIsDisplayed().performClick()
        assertSame(first, placementRequested)
        assertEquals(0, confirms)

        previewed = null
        placementRequested = null
        selectTab("chemin")
        compose.onNodeWithTag("ambition-detail-session-${first.id}").performScrollTo().assertIsDisplayed().performClick()
        assertSame(first, previewed)
        assertNull(placementRequested)
        compose.onNodeWithTag("ambition-detail-place-${first.id}").performScrollTo().assertHeightIsAtLeast(48.dp)
            .assertIsDisplayed().performClick()
        assertSame(first, placementRequested)
        assertEquals(0, confirms)
        assertEquals(GoalStatus.ACTIVE, scene.goal.status)
        assertEquals(project.sessions.first { it.id == first.id }.plan, requireNotNull(placementRequested).plan)
    }

    @Test fun pauseAndAbandonOnlyPrepareTheExistingP4CardUntilTheHostCommits() {
        show()
        compose.onNodeWithTag("ambition-detail-pause").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, pausePrepared)
        assertEquals(0, confirms)
        compose.onNodeWithTag("action-card-prepared").assertExists()
        compose.onNodeWithTag("action-dismiss").performScrollTo().performClick()
        compose.onNodeWithTag("ambition-detail-abandon").performScrollTo().performClick()
        assertEquals(1, abandonPrepared)
        compose.onNodeWithTag("action-confirm").performScrollTo().performClick()
        assertEquals(1, confirms)
        assertEquals(GoalStatus.ACTIVE, goal.status)
        compose.onAllNodesWithTag("action-card-done").assertCountEquals(0)
        compose.onAllNodes(isDialog()).assertCountEquals(0)
    }

    @Test fun largeTextInBothThemesDoesNotClipTheCanonicalTitleOrInventProgress() {
        show(withAbandon = false)
        compose.onAllNodesWithTag("ambition-detail-abandon").assertCountEquals(0)
        listOf(false, true).forEach { theme ->
            dark = theme
            compose.onNodeWithTag("ambition-detail-title").performScrollTo().assertTextEquals(goal.name)
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithTag("ambition-detail-title").fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layouts)
            assertFalse("360 dp, 200 %, dark=$theme", layouts.first().hasVisualOverflow)
            compose.onNodeWithTag("ambition-detail-trajectory").performScrollTo().assertTextEquals(scene.cap.trajectoryFr)
            assertTrue(scene.cap.trajectoryFr.contains("Données insuffisantes"))
        }
        scene = AmbitionPageScenes.read(goal.copy(status = GoalStatus.PAUSED), revision, now,
            AmbitionPageProjection(goal.copy(status = GoalStatus.PAUSED), project))
        compose.onAllNodesWithTag("ambition-detail-next-session").assertCountEquals(0)
        compose.onNodeWithTag("ambition-detail-pause").performScrollTo().assertIsNotEnabled()
    }

    @Test fun revisionKeepsOneGuaranteeBelowTheDecisionAndDoesNotConfirmOnOpening() {
        var prepared = 0
        var committed = 0
        val revisionScene = AmbitionRevisionScene("SYNTHETIC-goal", "Revoir ton chemin", AmbitionRevisionStage.PROPOSAL,
            "De nouveaux faits justifient de comparer le chemin adopté à une proposition actuelle.",
            null, null, emptyList(), emptyList(), emptyList(), true, false, null,
            listOf("Aucune activité existante n'est ajoutée, remplacée ou supprimée par cette révision.",
                "Candidat sans écriture ni adoption. Aucune réussite future n'alimente le journal."))
        compose.setContent { MaterialTheme {
            AmbitionRevision2027(revisionScene, {}, { prepared++ }, {}, {}, onConfirmAction = { committed++ })
        } }
        compose.onNodeWithTag("ambition-revision-status").assertTextEquals("Ton chemin pourrait changer : compare-le à la proposition. Rien ne bouge sans ta validation.")
        compose.onAllNodesWithTag("ambition-revision-guarantee").assertCountEquals(1)
        compose.onNodeWithTag("ambition-revision-guarantee").performScrollTo()
            .assertTextEquals("Ton ambition, sa cible et son échéance ne changent pas.")
        compose.onNodeWithText("Aucune activité existante n'est ajoutée, remplacée ou supprimée par cette révision.").assertDoesNotExist()
        compose.onNodeWithText("Candidat sans écriture ni adoption. Aucune réussite future n'alimente le journal.").assertDoesNotExist()
        assertTrue(revisionScene.limitsFr.any { it.startsWith("Candidat sans") })
        mapOf(
            "L'ambition est enregistrée ; aucun document de chemin n'a encore été adopté." to "Tu n'as pas encore adopté de chemin pour cette ambition.",
            "Le contenu du chemin reste inchangé ; une reconfirmation volontaire avec les faits relus est possible." to "Ton chemin n'a pas besoin de changer. Tu peux le relire et le confirmer.",
            "Le chemin adopté est conservé ; aucune nouvelle décision n'est proposée depuis les faits relus." to "Ton chemin n'a pas besoin de changer : rien de nouveau ne le justifie.",
            "De nouveaux faits justifient de comparer le chemin adopté à une proposition actuelle." to "Ton chemin pourrait changer : compare-le à la proposition. Rien ne bouge sans ta validation.",
            "Une douleur ou restriction active suspend immédiatement les candidates incompatibles." to "Par sécurité, les séances concernées sont suspendues tant que la douleur est là.",
            "Le moteur ne fournit pas de révision admissible depuis les références actuelles." to "Je ne peux pas réviser ce chemin pour l'instant.",
            "Chemin adopté · document conservé" to "Ton chemin adopté",
            "Même contenu · contexte actuel à confirmer" to "Même chemin, à confirmer",
            "Proposition calculée avec les faits actuels" to "Proposition d'après ton journal actuel",
        ).forEach { (trace, readable) -> assertEquals(readable, revisionPresentationText(trace)) }
        assertEquals("De nouveaux faits justifient de comparer le chemin adopté à une proposition actuelle.", revisionScene.statusFr)
        assertEquals(0, prepared)
        assertEquals(0, committed)
        compose.onNodeWithTag("ambition-revision-prepare-adopt").performScrollTo().performClick()
        assertEquals(1, prepared)
        assertEquals(0, committed)
    }

    @Test fun loadingShowsOneJournalMessageWithoutStackingStaleCoverageOrProofStates() {
        scene = AmbitionPageScenes.read(goal, "SYNTHETIC-new-revision", now, null)
        refreshing = true
        show(withAbandon = false)
        compose.onAllNodesWithText("Lecture de ton journal…").assertCountEquals(1)
        compose.onNodeWithTag("ambition-detail-stale").assertDoesNotExist()
        compose.onNodeWithTag("ambition-coverage-seal").assertDoesNotExist()
        compose.onAllNodesWithTag("ambition-detail-guarantee").assertCountEquals(1)
        assertEquals(0, confirms)
    }
}
