package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.runtime.*
import com.programmesport.AppDestinations
import com.programmesport.experience.search.*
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
    @Test fun multiWordAndTypoQueriesOpenActualDestinationsAndEmptyQueryKeepsTheBrowse() {
        var destination:String?=null
        val items=AppDestinations.all.map { SearchItem(SearchKind.FEATURE,it.id,it.title,it.description,body=listOf(it.description,it.keywords)) }
        compose.setContent {MaterialTheme {
            var query by remember { mutableStateOf("") }
            GlobalSearch2027(query,{query=it},GlobalSearch.scene(query,items),false,{}, {},
                open={destination=it.item.id},dismiss={},browse={FeatureBrowse {destination=it}})
        }}
        val field=compose.onNodeWithText("Que cherchez-vous ?")
        field.performTextInput("carte relief")
        compose.onNodeWithTag("global-search-hit-feature-routes").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("routes",destination)
        field.performTextReplacement("exercisses")
        compose.onNodeWithTag("global-search-hit-feature-exercises").performScrollTo().performClick()
        assertEquals("exercises",destination)
        field.performTextReplacement("")
        compose.onNodeWithTag("feature-health").performScrollTo().performClick()
        assertEquals("health",destination)
    }
}
