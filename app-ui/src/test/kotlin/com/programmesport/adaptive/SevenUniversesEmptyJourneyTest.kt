package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.lifecycle.ViewModelProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * États vides des sept univers (D-16/D-18, lot « sept univers restants ») : sur les vrais écrans,
 * journal vide, chaque univers dit son absence honnêtement, propose une action réelle et la
 * navigation suit. Outdoor est couvert par les parcours existants (« Choisis ton horizon » dans
 * OutdoorRoute2027JourneyTest et OutdoorMap2027JourneyTest) : aucun nouveau test pour lui.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class SevenUniversesEmptyJourneyTest {
    @get:Rule val compose = androidx.compose.ui.test.junit4.v2.createAndroidComposeRule<MainActivity>()

    private fun ready(): AppModel {
        val vm = ViewModelProvider(compose.activity)[AppModel::class.java]
        compose.repositoryFixture { vm.repo.reset() }
        compose.waitUntil(15_000) {
            compose.onAllNodesWithTag("nav-today").fetchSemanticsNodes().isNotEmpty() && vm.state.value.loaded
        }
        return vm
    }

    private fun awaitText(marker: String) =
        compose.awaitOrDump("« $marker » affiché", 20_000) {
            compose.onAllNodesWithText(marker, substring = true).fetchSemanticsNodes().isNotEmpty()
        }

    /** Course : aucune course enregistrée n'est pas une performance nulle ; la création est proposée. */
    @Test fun courseEmptyGoalsOfferToCreateTheFirstOne() {
        ready()
        compose.openProductDestination("tests")
        awaitText("Tes repères, dans le temps")
        compose.onNodeWithText("Mes objectifs de course").performScrollTo().performClick()
        awaitText("Aucun objectif de course enregistré")
        awaitText("Une cible ne remplace pas un résultat")
        compose.onNodeWithText("Créer mon premier objectif").performScrollTo().performClick()
        awaitText("Place dans tes programmes")
    }

    /** Tests : aucun résultat relevé n'est pas un test échoué ; la préparation est l'action réelle. */
    @Test fun testsEmptyResultsAreNotAFailureAndPreparationIsOffered() {
        ready()
        compose.openProductDestination("tests")
        awaitText("Tes repères, dans le temps")
        awaitText("Aucun résultat relevé")
        compose.onAllNodesWithText("Préparer : ", substring = true)[0].performScrollTo().performClick()
        awaitText("Retrouver le parcours")
    }

    /** Objectifs : un premier ensemble se crée sans trajectoire fictive. */
    @Test fun objectifsEmptyProgramsOfferCreation() {
        ready()
        compose.openProductDestination("settings")
        awaitText("Ton application, tes repères, tes données.")
        compose.onNodeWithText("Programmes d'objectifs", substring = true).performScrollTo().performClick()
        awaitText("Ton premier ensemble d’objectifs")
        awaitText("Les objectifs déjà enregistrés restent disponibles")
        compose.onNodeWithText("Créer un programme").performScrollTo().performClick()
        awaitText("Crée un objectif ou rattache un objectif existant")
    }

    /** Coach : sans données, il explique ce qui reste possible et propose le premier objectif. */
    @Test fun coachEmptyExplainsWhatIsPossibleAndOffersTheFirstGoal() {
        ready()
        compose.openProductDestination("coach")
        awaitText("Une trajectoire commune à tes objectifs")
        awaitText("Choisir ton cap")
        awaitText("Le Coach peut seulement proposer un entretien compatible avec les données disponibles")
        compose.onNodeWithText("Créer mon premier objectif").performScrollTo().performClick()
        awaitText("Objectif course ou distance libre")
    }

    /** Programmes : une semaine vide ne crée ni dette ni séance inventée. */
    @Test fun programmesAdaptiveBuildsFromTheFirstSessionsWithoutDebt() {
        ready()
        compose.openProductDestination("programs")
        compose.onNodeWithText("Voir les préparations et objectifs existants").performScrollTo().assertIsDisplayed().performClick()
        awaitText("Se construit dès tes premières séances ou tes premiers repères.")
    }

    /** Natation : l'apprentissage commence par une préparation réelle, jamais par un niveau décerné. */
    @Test fun natationEmptyJourneyOffersRealPreparation() {
        ready()
        compose.openProductDestination("training")
        compose.onNodeWithText("Natation").performScrollTo().performClick()
        awaitText("Tu sais te déplacer seul dans l’eau et souhaites gagner en aisance")
        // Ouverture sur la préparation : le repère est proposé, jamais décerné.
        awaitText("Ce que tu travailles")
        awaitText("Ce point n’a pas encore de validation d’enseignant rapportée")
        // Progression vide : un apprentissage déclaré n'est pas une compétence validée.
        compose.onNodeWithTag("aq-mode-PROGRESS").performClick()
        awaitText("Aucun bilan pour l'instant")
        awaitText("La carte se remplit après tes séances, avec tes propres constats")
    }
}
