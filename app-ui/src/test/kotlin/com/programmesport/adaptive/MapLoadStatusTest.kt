package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
class MapLoadStatusTest {
    @get:Rule val compose=createComposeRule()
    @Test fun serverLimitIsExplainedAndRetryStartsANewAttemptWithoutGrantingConsent() {
        MapLoadCenter.resetForTest()
        MapLoadCenter.noteRequest();MapLoadCenter.noteStatus(429)
        compose.setContent {
            val state by MapLoadCenter.state.collectAsState()
            MaterialTheme {MapLoadStatus(true,true,false,state) {MapLoadCenter.retry()}}
        }
        compose.onNodeWithText("Le serveur limite les demandes. Réessaie dans un instant.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("map-retry").performClick()
        compose.onNodeWithText("Chargement des détails de la carte…").performScrollTo().assertIsDisplayed()
        assertEquals(1,MapLoadCenter.retries.value)
        assertEquals(0,MapLoadCenter.state.value.refused)
    }
    @Test fun disabledBackgroundDoesNotClaimThePhoneIsOfflineOrOfferANetworkRetry() {
        compose.setContent {MaterialTheme {MapLoadStatus(false,false,false,MapLoadSnapshot()) {error("No network action")}}}
        compose.onNodeWithText("Fond de carte désactivé").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithTag("map-retry").assertCountEquals(0)
        compose.onNodeWithText("Hors ligne").assertDoesNotExist()
    }
    @Test fun onlyUnavailableNetworkReportsOffline() {
        compose.setContent {MaterialTheme {MapLoadStatus(true,false,false,MapLoadSnapshot(),networkAvailable=false) {error("No network action")}}}
        compose.onNodeWithText("Hors ligne").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("map-retry").assertDoesNotExist()
    }
}
