package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExerciseSearchRecipeTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    @Test fun typoSearchFindsTheActualBenchExerciseAndOpensItsGuide() {
        compose.openProductDestination("exercises")
        val search = compose.onNodeWithText("Rechercher en français ou en anglais")
        search.performScrollTo().performTextInput("développé coucher")
        compose.onNodeWithTag("exercise-catalogue-bench").performScrollTo().assertExists().performClick()
        compose.awaitOrDump("Bench guide", 20000) { compose.onAllNodesWithTag("exercise-explorer").fetchSemanticsNodes().isNotEmpty() }
    }
}
