package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class CalculatedPlanningActionsTest {
    @get:Rule val compose=createComposeRule()
    @Test fun calculatedProposalsOfferRecalculationNotDeletion() {
        var requests=0
        compose.setContent {MaterialTheme {CalculatedPlanningActions(false) {requests++}}}
        compose.onNodeWithText("Elles restent distinctes des séances prévues que tu as confirmées.",substring=true).assertExists()
        compose.onNodeWithTag("planning-recalculate").performClick()
        assertEquals(1,requests)
        compose.onNodeWithText("Ton journal de séances est conservé",substring=true).assertExists()
    }
    @Test fun anOngoingWritePreventsRecalculation() {
        compose.setContent {MaterialTheme {CalculatedPlanningActions(true) {error("must not run")}}}
        compose.onNodeWithTag("planning-recalculate").assertIsNotEnabled()
    }
}
