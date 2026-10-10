package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeatureFinderRecipeTest {
    @get:Rule val compose=createComposeRule()
    @Test fun multiWordAndTypoQueriesOpenActualDestinationsAndKeepCategoryFilter() {
        var destination:String?=null
        compose.setContent {MaterialTheme {FeatureFinder({}, {destination=it})}}
        val field=compose.onNodeWithText("Que cherchez-vous ?")
        field.performTextInput("carte relief")
        compose.onNodeWithTag("feature-routes").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("routes",destination)
        field.performTextReplacement("exercisses")
        compose.onNodeWithTag("feature-exercises").assertExists()
        compose.onNodeWithText("Santé et corps").performScrollTo().performClick()
        compose.onNodeWithTag("feature-exercises").assertDoesNotExist()
        compose.onNodeWithText("Réinitialiser la recherche").performScrollTo().performClick()
        field.performTextInput("exercisses")
        compose.onNodeWithTag("feature-exercises").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("exercises",destination)
    }
}
