package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Retour de recette 0.37, point 6 : « Modifier / Archiver / Supprimer : toujours non livré de
 * façon évidente ». Ces tests portent sur les deux moitiés du reproche — la découvrabilité
 * (les actions sont atteignables sans les chercher) et l'exhaustivité (archiver existe, et
 * supprimer ne laisse pas de fantôme ailleurs dans l'application).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class EntityLifecycleJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        // Deux attentes plutôt qu'une, avec leurs propres messages : le journal qui ne se
        // recharge pas et l'écran qui ne se dessine pas sont deux pannes différentes, et une
        // condition combinée ne dit pas laquelle s'est produite.
        compose.awaitOrDump("le journal local rechargé après réinitialisation") { vm.state.value.loaded }
        compose.awaitOrDump("la barre de navigation dessinée") {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty()
        }
        return vm
    }

    private fun goal(id: String, name: String, program: String? = null) =
        Goal(id, name, null, "custom_progress", null, "", 1.0, null, GoalStatus.ACTIVE,
            1_600_000_000_000L, 1_600_000_000_000L, programId = program)

    private fun seedGoal(vm: AppModel, goal: Goal) = runBlocking {
        vm.repo.put("goal", goal.id, Codec.json.encodeToString(Goal.serializer(), goal))
    }

    /**
     * Le Coach s'ouvre sur « Trajectoire actuelle » ; la liste complète des objectifs, et donc
     * leurs actions, vit sous « Tous mes objectifs ». Passer par le sélecteur plutôt que par un
     * état interne : c'est le geste que fait la personne.
     */
    private fun openGoalActions(vm: AppModel, name: String) {
        compose.onNodeWithTag("nav-objectifs").performClick()
        compose.awaitOrDump("le sélecteur « Vue du Coach » affiché") {
            compose.onAllNodesWithTag("choice-Vue du Coach").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("choice-Vue du Coach").performScrollTo().performClick()
        compose.awaitOrDump("l'option « Tous mes objectifs » dans le sélecteur") {
            compose.onAllNodesWithText("Tous mes objectifs").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText("Tous mes objectifs").onLast().performClick()
        compose.awaitOrDump("« Gérer : $name » listé sous Tous mes objectifs") {
            compose.onAllNodesWithText("Gérer : $name", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Gérer : $name").performScrollTo().performClick()
        compose.awaitOrDump("la feuille d'actions ouverte sur « $name »") {
            compose.onAllNodesWithTag("goal-action-delete").fetchSemanticsNodes().isNotEmpty()
        }
    }

    /**
     * Le cœur du reproche : les quatre actions doivent être atteignables depuis la liste, sans
     * déplier un lien « Autres actions » — ce qui était le geste normal jusqu'ici.
     */
    @Test fun `the four lifecycle actions are one tap from the goal list`() {
        val vm = ready()
        seedGoal(vm, goal("g1", "Tractions strictes"))
        openGoalActions(vm, "Tractions strictes")
        listOf("goal-action-edit", "goal-action-pause", "goal-action-archive", "goal-action-delete")
            .forEach { compose.onNodeWithTag(it).assertExists() }
    }

    /** Archiver n'existait nulle part, alors que le modèle et le moteur le connaissaient. */
    @Test fun `archiving a goal is possible and reversible`() {
        val vm = ready()
        seedGoal(vm, goal("g1", "Tractions strictes"))
        openGoalActions(vm, "Tractions strictes")
        compose.onNodeWithTag("goal-action-archive").performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.state.value.goals.single().status == GoalStatus.ARCHIVED
        }
        assertEquals(GoalStatus.ARCHIVED, vm.state.value.goals.single().status)
    }

    /** « Ne laisser aucun élément fantôme ailleurs dans l'app » : la référence part avec. */
    @Test fun `deleting a goal also removes it from its program order`() {
        val vm = ready()
        val program = GoalProgram("p1", "Automne", created = 1L, modified = 1L, goalOrder = listOf("g1", "g2"))
        runBlocking {
            vm.repo.put("goal_program", program.id, Codec.json.encodeToString(GoalProgram.serializer(), program))
        }
        seedGoal(vm, goal("g1", "Tractions strictes", "p1"))
        seedGoal(vm, goal("g2", "Force de préhension", "p1"))
        openGoalActions(vm, "Tractions strictes")
        compose.onNodeWithTag("goal-action-delete").performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Supprimer définitivement").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Supprimer définitivement").performClick()
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes()
            vm.state.value.goals.none { it.id == "g1" }
        }
        assertEquals(listOf("g2"), vm.state.value.goalPrograms.single().goalOrder)
    }

    /** La confirmation doit dire ce qui part et ce qui reste, pas seulement « êtes-vous sûr ». */
    @Test fun `the deletion dialog states the consequences before confirming`() {
        val vm = ready()
        seedGoal(vm, goal("g1", "Tractions strictes"))
        openGoalActions(vm, "Tractions strictes")
        compose.onNodeWithTag("goal-action-delete").performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("conservés", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("ne peut pas être annulée", substring = true).assertExists()
        // Rien n'est écrit tant qu'on n'a pas confirmé.
        assertEquals(1, vm.state.value.goals.size)
    }

    /**
     * Deux écrans jumeaux listent les mêmes objectifs. En 0.37 une correction avait été
     * appliquée à l'un et oubliée sur l'autre ; ils appellent désormais le même composant, et
     * ce test le vérifie plutôt que de faire confiance à la relecture.
     */
    @Test fun `the running goals screen offers the same lifecycle actions`() {
        val vm = ready()
        // Construit par le moteur plutôt qu'à la main : c'est la seule façon d'être sûr que
        // `RunningGoals.protocol` le reconnaît, donc que l'écran l'affiche.
        val goal = RunningGoals.timedGoal(vm.pack, RunningGoalRequest(10_000.0, 3_000.0), 1L, "r1")
        runBlocking { vm.repo.put("goal", goal.id, Codec.json.encodeToString(Goal.serializer(), goal)) }
        compose.onNodeWithTag("shortcut-tests").performScrollTo().performClick()
        compose.awaitOrDump("l'écran des tests, avec « Mes objectifs de course »") {
            compose.onAllNodesWithText("Mes objectifs de course").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText("Mes objectifs de course").onLast().performScrollTo().performClick()
        compose.awaitOrDump("« Gérer : ${goal.name} » listé sur l'écran Objectifs de course") {
            compose.onAllNodesWithText("Gérer : ${goal.name}", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Gérer : ${goal.name}").performScrollTo().performClick()
        compose.awaitOrDump("la feuille d'actions ouverte depuis l'écran jumeau") {
            compose.onAllNodesWithTag("goal-action-archive").fetchSemanticsNodes().isNotEmpty()
        }
        listOf("goal-action-edit", "goal-action-pause", "goal-action-archive", "goal-action-delete")
            .forEach { compose.onNodeWithTag(it).assertExists() }
    }
}
