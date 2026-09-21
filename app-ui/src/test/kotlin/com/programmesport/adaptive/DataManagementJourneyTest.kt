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
 * Retour de recette 0.37, point 6, seconde moitié : « effacer les données de test /
 * réinitialiser les données locales sans devoir désinstaller l'application », déclaré bloquant.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class DataManagementJourneyTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        runBlocking { vm.repo.reset() }
        compose.awaitOrDump("le journal local rechargé après réinitialisation") { vm.state.value.loaded }
        compose.awaitOrDump("la barre de navigation dessinée") {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty()
        }
        return vm
    }

    private fun openDataManagement() {
        compose.onNodeWithTag("nav-more").performClick()
        compose.awaitOrDump("la feuille « Plus » ouverte") {
            compose.onAllNodesWithTag("more-Paramètres").fetchSemanticsNodes().isNotEmpty()
        }
        // `performScrollTo` avant de cliquer : la feuille « Plus » compte dix destinations et
        // defile ; « Parametres » n'est pas forcement a l'ecran. Le noeud existe dans l'arbre
        // semantique sans etre affiche, donc l'attente au-dessus passe et c'est le clic qui
        // echoue. Les autres parcours de cette feuille defilent tous (voir NavigationRoutesTest).
        compose.onNodeWithTag("more-Paramètres").performScrollTo().performClick()
        // Le marqueur est le sous-titre, pas le titre : « Paramètres » est aussi le libellé de
        // l'entrée cliquée juste avant, donc attendre ce mot laisserait passer une feuille qui
        // ne s'est pas fermée.
        compose.awaitOrDump("l'écran Paramètres ouvert") {
            compose.onAllNodesWithText("Apparence, Assistant, intégrations", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Ouvrir la gestion des données").performScrollTo().performClick()
        compose.awaitOrDump("l'écran Gestion des données ouvert") {
            compose.onAllNodesWithText("Effacer par catégorie").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun `data management is two taps from Plus and names every category`() {
        ready()
        openDataManagement()
        DataInventory.categories.forEach {
            compose.onNodeWithText(it.title).performScrollTo().assertExists()
        }
        compose.onNodeWithText("Réinitialiser toutes les données locales").performScrollTo().assertExists()
    }

    @Test fun `the screen counts what is actually stored`() {
        val vm = ready()
        val goal = Goal("g1", "Tractions", null, "custom_progress", null, "", 1.0, null,
            GoalStatus.ACTIVE, 1L, 1L)
        runBlocking { vm.repo.put("goal", goal.id, Codec.json.encodeToString(Goal.serializer(), goal)) }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.goals.isNotEmpty()
        }
        openDataManagement()
        // « Effacer : Objectifs et programmes » n'apparaît que si la catégorie n'est pas vide :
        // proposer d'effacer ce qui n'existe pas était une des raisons pour lesquelles l'écran
        // précédent n'apprenait rien à personne.
        compose.onNodeWithText("Effacer : Objectifs et programmes").performScrollTo().assertExists()
    }

    @Test fun `an empty category offers nothing to erase`() {
        // Les conversations sont le seul choix sûr ici : rien dans ce parcours n'en crée, là
        // où matériel et repères peuvent exister au premier lancement. Proposer d'effacer ce
        // qui n'existe pas était une des raisons pour lesquelles l'écran précédent
        // n'apprenait rien à personne.
        ready()
        openDataManagement()
        compose.onNodeWithText("Effacer : Conversations de l'Assistant").assertDoesNotExist()
    }

    /**
     * La barrière est l'authentification système, pas la boîte de dialogue. Ce test vérifie
     * qu'une confirmation visuelle seule n'écrit rien : dans l'environnement de test aucun
     * verrouillage système n'est configuré, donc [ProtectedActionAuthentication] refuse, et
     * les données doivent rester en place.
     */
    @Test fun `confirming alone does not erase without the system authentication`() {
        val vm = ready()
        val goal = Goal("g1", "Tractions", null, "custom_progress", null, "", 1.0, null,
            GoalStatus.ACTIVE, 1L, 1L)
        runBlocking { vm.repo.put("goal", goal.id, Codec.json.encodeToString(Goal.serializer(), goal)) }
        compose.waitUntil(15000) {
            compose.onAllNodes(isRoot()).fetchSemanticsNodes(); vm.state.value.goals.isNotEmpty()
        }
        openDataManagement()
        compose.onNodeWithText("Effacer : Objectifs et programmes").performScrollTo().performClick()
        compose.waitUntil(15000) {
            compose.onAllNodesWithText("Effacer 1 entrée(s)").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Effacer 1 entrée(s)").performClick()
        compose.waitForIdle()
        assertEquals("l'objectif reste tant que l'authentification système n'a pas eu lieu",
            1, vm.state.value.goals.size)
    }
}
