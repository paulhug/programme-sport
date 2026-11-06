package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.ContentPack
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseEnglishNameTextTest {
    @get:Rule val compose = createComposeRule()

    @Test fun englishSubtitleAppearsOnlyForAnEnglishSearchAndDisappearsOnOrdinaryOpening() {
        val pack = ContentPack.load()
        val exercise = pack.exercises.single { it.id == "walk" }
        var query by mutableStateOf<String?>(null)
        compose.setContent { MaterialTheme {
            val searched = query
            if (searched == null) ExerciseDetailScreen(exercise, "Retour", pack = pack, onBack = {})
            else ExerciseDetailScreen(exercise, "Retour", pack = pack,
                showEnglishName = exerciseEnglishNameFromSearch(exercise, searched), onBack = {})
        } }
        compose.onAllNodesWithText(exercise.fr).onFirst().assertIsDisplayed()
        compose.onAllNodesWithTag("exercise-english-name").assertCountEquals(0)
        compose.onAllNodesWithText(exercise.en).assertCountEquals(0)

        compose.runOnIdle { query = "marche" }
        compose.onAllNodesWithTag("exercise-english-name").assertCountEquals(0)
        compose.onAllNodesWithText(exercise.en).assertCountEquals(0)

        compose.runOnIdle { query = "EaSy WaLk" }
        compose.onNodeWithTag("exercise-english-name").assertTextEquals(exercise.en).assertIsDisplayed()

        compose.runOnIdle { query = null }
        compose.onAllNodesWithTag("exercise-english-name").assertCountEquals(0)
        compose.onAllNodesWithText(exercise.en).assertCountEquals(0)
    }
}
