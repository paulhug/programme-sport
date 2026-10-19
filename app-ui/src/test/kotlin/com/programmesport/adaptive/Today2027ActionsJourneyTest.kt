package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.today.Trajectory
import com.programmesport.experience.today.PlannedSession
import com.programmesport.experience.training.TrainingHome
import com.programmesport.experience.training.TrainingHomeInputs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.ZoneId

/**
 * Actions du jour (CV-SEANCE-9, CV-SEANCE-10, relais CW-TODAY-003) sur le vrai écran Aujourd'hui (vrai `AppModel`,
 * journal en mémoire, vrai calcul de la trajectoire) et sur l'accueil Entraînement :
 * - un nom par action : « Changer ma séance » / « Choisir une séance » ouvre la séance à la demande de l'hôte,
 *   « Réglages d'aujourd'hui » ouvre la feuille de l'appui long (titrée ainsi, sans phrase de renvoi), « Noter une
 *   activité déjà faite » ouvre le formulaire d'activité, « Me reposer aujourd'hui » / « Revoir les propositions » ;
 * - pendant une séance ouverte, « Reprendre la séance » seule : ni « Changer ma séance », ni réglages, ni test guidé ;
 * - cibles de 48 dp, TalkBack (libellés d'action, aucun appui long mort), aucun texte coupé à 360 dp × 200 %.
 *
 * Données SYNTHÉTIQUES (journal vide, séance de démonstration). Robolectric, pas un téléphone ni un Galaxy.
 * Captures de revue : `CAPTURES_DIR=/chemin` (sinon aucune écriture).
 */
abstract class Today2027ActionsJourney(private val width: Int, private val scale: Float) {
    @get:Rule val compose = createComposeRule()

    private val captures: String? = System.getenv("CAPTURES_DIR")
    private val suffix get() = "$width-${(scale * 100).toInt()}"

    private fun shot(node: SemanticsNodeInteraction, name: String) {
        val dir = captures ?: return
        repeat(20) { compose.mainClock.advanceTimeByFrame() }
        compose.waitForIdle()
        val bitmap = node.captureToImage().asAndroidBitmap()
        java.io.File(dir).mkdirs()
        java.io.File(dir, "$name-$suffix.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun frame(content: @androidx.compose.runtime.Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface { Box(Modifier.width(width.dp).testTag("capture")) { content() } }
            }
        }
    }

    private fun vm(): AppModel = AppModel(ApplicationProvider.getApplicationContext())

    /** Rien n'est coupé sous [tag] : à 200 %, un libellé passe à la ligne plutôt que de finir par « … ». */
    private fun nothingCutUnder(tag: String) {
        compose.onAllNodes(hasText("", substring = true) and hasAnyAncestor(hasTestTag(tag)), useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layout = mutableListOf<TextLayoutResult>()
            n.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(layout)
            val l = layout.first()
            // Coupé = des lignes au-delà du maximum, ou une ligne plus large que le texte dessiné. (`didOverflowWidth`
            // compare à la largeur du paragraphe, qui vaut la contrainte maximale d'un texte posé à sa largeur : faux positif.)
            val widest = (0 until l.lineCount).maxOf { l.getLineRight(it) }
            assertFalse("coupé : ${n.config[SemanticsProperties.Text].joinToString()} (${l.size}, ligne la plus large $widest)",
                l.multiParagraph.didExceedMaxLines || widest > l.size.width + 1f)
        }
    }

    private fun count(text: String, substring: Boolean = false) = compose.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().size

    @Test fun aPlannedSessionHasOneNamePerAction() {
        val vm = vm()
        val snapshot = runBlocking { vm.repo.reset(); Snapshot(vm.repo.current(), true) }
        var changes = 0
        var notes = 0
        frame { Today2027(vm, snapshot, false, {}, { notes++ }, {}, {}, {}, {}, changeSession = { changes++ }) }
        compose.awaitOrDump("séance proposée", 30_000) { compose.onAllNodesWithTag("today-open-session").fetchSemanticsNodes().isNotEmpty() }

        // « Changer ma séance » ouvre la séance à la demande de l'hôte, et seulement elle.
        compose.onNodeWithTag("today-change-session").performScrollTo().assertTextEquals("Changer ma séance")
            .assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, changes)
        compose.onAllNodesWithTag("today-day-settings-sheet").assertCountEquals(0)
        compose.onNodeWithTag("today-open-session").assertTextEquals("Voir la séance complète")
        // L'appui long a un nom pour TalkBack : celui de la feuille qu'il ouvre.
        assertEquals("Réglages d'aujourd'hui", compose.onNodeWithTag("today-hero").fetchSemanticsNode().config[SemanticsActions.OnLongClick].label)
        nothingCutUnder("today-day-actions")
        shot(compose.onNodeWithTag("capture"), "a3-today-planned")

        // « Réglages d'aujourd'hui » : un bouton visible, une feuille du même nom, sans phrase de renvoi.
        compose.onNodeWithTag("today-day-settings").performScrollTo().assertTextContains("Réglages d'aujourd'hui")
            .assertHeightIsAtLeast(48.dp).performClick()
        compose.onNodeWithTag("today-day-settings-title").assertTextEquals("Réglages d'aujourd'hui")
        assertEquals(0, count("Une autre séance se demande", substring = true))
        assertEquals(0, count("Faire un autre sport"))
        compose.onNodeWithTag("today-quick-other_sport").assertTextContains("Noter une activité déjà faite")
        compose.onNodeWithTag("today-quick-rest").assertTextContains("Me reposer aujourd'hui")
        nothingCutUnder("today-day-settings-sheet")
        shot(compose.onNodeWithTag("today-day-settings-sheet"), "a3-today-settings")
        compose.onNodeWithTag("today-quick-other_sport").performClick()
        assertEquals("le formulaire d'activité existant, rien d'autre", 1, notes)
        compose.waitUntil(10_000) { compose.onAllNodesWithTag("today-day-settings-sheet").fetchSemanticsNodes().isEmpty() }
        assertEquals(1, changes)

        // Repos : rien n'est plus prévu, le bouton devient « Choisir une séance » ; la puce dit comment revenir.
        compose.onNodeWithTag("today-day-settings").performScrollTo().performClick()
        compose.onNodeWithTag("today-quick-rest").performClick()
        compose.awaitOrDump("repos choisi", 20_000) { compose.onAllNodesWithText("Repos choisi").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("today-change-session").performScrollTo().assertTextEquals("Choisir une séance")
        compose.onNodeWithTag("today-chip-rest").assertTextContains("Revoir les propositions").assertHeightIsAtLeast(48.dp)
        assertEquals(0, count("Une activité libre peut toujours être enregistrée.", substring = true))
        shot(compose.onNodeWithTag("capture"), "a3-today-rest")
        compose.onNodeWithTag("today-chip-rest").performClick()
        compose.awaitOrDump("retour de la proposition", 30_000) { compose.onAllNodesWithTag("today-open-session").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("today-change-session").performScrollTo().assertTextEquals("Changer ma séance")
    }

    /** Sans capacité de séance à la demande chez l'hôte, pas de bouton mort ; les réglages restent visibles. */
    @Test fun withoutTheOnDemandCapabilityThereIsNoDeadButton() {
        val vm = vm()
        val snapshot = runBlocking { vm.repo.reset(); Snapshot(vm.repo.current(), true) }
        frame { Today2027(vm, snapshot, false, {}, {}, {}, {}, {}, {}) }
        compose.awaitOrDump("séance proposée", 30_000) { compose.onAllNodesWithTag("today-open-session").fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithTag("today-change-session").assertCountEquals(0)
        compose.onNodeWithTag("today-day-settings").performScrollTo().assertIsDisplayed()
    }

    @Test fun anOpenSessionLeavesResumeAlone() {
        val vm = vm()
        val plan = vm.pack.templates.first()
        val first = plan.steps.first { it.block == Block.MAIN }
        // Commencée il y a 100 minutes : elle n'a pas repris l'écran d'elle-même, Aujourd'hui reste affiché.
        val session = SessionReducer.start("a3-live", plan, System.currentTimeMillis() - 100 * 60_000L).copy(
            current = first.id, stage = Stage.WORK, done = plan.steps.filter { it.block == Block.WARMUP }.map { it.id }.toSet())
        val snapshot = runBlocking {
            vm.repo.reset()
            vm.repo.start(session, Decision("d-a3", session.started, plan.id, emptyList()))
            Snapshot(vm.repo.current(), true)
        }
        assertTrue(snapshot.live != null)
        var resumed = 0
        var changes = 0
        frame { Today2027(vm, snapshot, false, {}, {}, {}, {}, {}, {}, resumeLive = { resumed++ }, changeSession = { changes++ }) }
        compose.awaitOrDump("séance ouverte", 30_000) { compose.onAllNodesWithTag("today-resume-session").fetchSemanticsNodes().isNotEmpty() }

        compose.onNodeWithTag("today-resume-session").performScrollTo().assertTextEquals("Reprendre la séance")
            .assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, resumed)
        // Plus aucun bouton qui propose d'en commencer une autre, ni test guidé, ni réglages du jour.
        listOf("today-change-session", "today-day-settings", "today-open-session", "today-day-actions").forEach {
            compose.onAllNodesWithTag(it).assertCountEquals(0)
        }
        listOf("Changer ma séance", "Choisir une séance", "Faire un test guidé", "Votre historique est vide", "Voir la séance complète").forEach {
            assertEquals(it, 0, count(it))
        }
        // Le héros entier reprend la séance ; TalkBack le dit, et aucun appui long ne mène à une feuille vide.
        val hero = compose.onNodeWithTag("today-hero").fetchSemanticsNode().config
        assertEquals("Reprendre la séance", hero[SemanticsActions.OnClick].label)
        assertFalse(hero.contains(SemanticsActions.OnLongClick))
        assertTrue(hero[SemanticsProperties.ContentDescription].joinToString().let { it.startsWith("Séance en cours : ") || it.startsWith("Séance restée ouverte : ") })
        compose.onNodeWithTag("today-hero").performClick()
        assertEquals(2, resumed)
        compose.onNodeWithTag("today-hero").performTouchInput { longClick() }
        compose.waitForIdle()
        compose.onAllNodesWithTag("today-day-settings-sheet").assertCountEquals(0)
        assertEquals(0, changes)
        nothingCutUnder("today-hero-live")
        shot(compose.onNodeWithTag("capture"), "a3-today-live")
    }

    // ------------------------------------------------------------------ Entraînement

    private val exercises = listOf(
        Exercise("bench", "Développé couché", "Développé couché", emptyList(), "strength", emptySet(), emptyMap(), emptyMap(), emptySet(),
            Technique("Installation", "Exécution contrôlée de démonstration.", "", "", "", "", "")),
    ).associateBy { it.id }
    private val demo = Plan("demo-a3", "Haut du corps (démonstration)", "strength", listOf(
        Step("b", "bench", Block.MAIN, 3, reps = 8, rest = 120, instruction = "Consigne de démonstration.", purpose = "Démonstration")))
    private val zone = ZoneId.of("Europe/Paris")

    private fun training(trajectory: Trajectory, open: Boolean, choose: (() -> Unit)?, resume: () -> Unit = {}) {
        val now = Instant.now()
        val live = if (open) SessionReducer.start("a3-training", demo, now.toEpochMilli() - 600_000).copy(current = "b", stage = Stage.WORK) else null
        val scene = TrainingHome.scene(TrainingHomeInputs(trajectory, live, listOfNotNull(live), exercises, now, zone))
        frame { TrainingHome2027(scene, resume, {}, {}, {}, {}, {}, {}, {}, chooseSession = choose) }
    }

    @Test fun trainingNamesTheSameActionsTheSameWay() {
        var opened = 0
        training(Trajectory.Ready(listOf(PlannedSession(demo, 30, "Modérée", "principale", emptyList()))), false, { opened++ })
        compose.onNodeWithTag("training-home-choose-session").performScrollTo().assertTextEquals("Changer ma séance")
            .assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, opened)
        // La phrase qui décrivait la feuille (Work) n'existe pas ; « Voir et commencer » prend le nom d'Aujourd'hui.
        assertEquals(0, count("Fermer cette feuille ne crée aucune séance", substring = true))
        assertEquals(0, count("Choisir une autre séance"))
        assertEquals(1, count("Voir la séance complète"))
        compose.onNodeWithTag("training-home-note-activity").performScrollTo().assertTextContains("Noter une activité déjà faite", substring = true)
        nothingCutUnder("training-next-session")
        shot(compose.onNodeWithTag("capture"), "a3-training-planned")
    }

    @Test fun trainingWithNothingPlannedOffersToChoose() {
        var opened = 0
        training(Trajectory.Ready(emptyList()), false, { opened++ })
        compose.onNodeWithTag("training-home-choose-session").performScrollTo().assertTextEquals("Choisir une séance").performClick()
        assertEquals(1, opened)
    }

    @Test fun trainingDuringAnOpenSessionLeavesResumeAlone() {
        var resumed = 0
        training(Trajectory.Ready(emptyList(), "La séance en cours est conservée."), true, {}, { resumed++ })
        compose.onNodeWithTag("training-home-resume").performScrollTo().assertTextEquals("Reprendre la séance")
            .assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(1, resumed)
        compose.onAllNodesWithTag("training-home-choose-session").assertCountEquals(0)
        compose.onNode(hasText("La prochaine séance sera proposée quand la séance en cours sera terminée.") and hasAnyAncestor(hasTestTag("training-home-held")))
            .assertExists()
        listOf("Choisir mes objectifs", "Pas encore de séance proposée", "Changer ma séance", "Choisir une séance").forEach { assertEquals(it, 0, count(it)) }
        nothingCutUnder("training-home-live")
        shot(compose.onNodeWithTag("capture"), "a3-training-live")
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h2000dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Today2027ActionsJourneyTest : Today2027ActionsJourney(411, 1f)

@RunWith(RobolectricTestRunner::class)
// Une fenêtre haute : à 200 %, `performScrollTo` sous le HorizontalPager ne défile pas verticalement (note de Work).
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h4200dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Today2027ActionsLargeTextJourneyTest : Today2027ActionsJourney(360, 2f)
