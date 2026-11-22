package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MapOfflineDownloadNoticeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun anUndownloadedOfflineZoneIsNamedWithoutDeclaringUnknownAmbientPixelsAbsent() {
        var covered by mutableStateOf(false)
        var unavailable by mutableStateOf(false)
        var network by mutableStateOf(false)
        var online by mutableStateOf(true)
        var enableCalls = 0
        var downloadCalls = 0
        compose.setContent { MaterialTheme {
            MapBackgroundNotice(online, covered, network, { enableCalls++ }, { downloadCalls++ },
                fundUnavailable = unavailable)
        } }
        // False is deliberately not proof of a painted map: the ambient cache can be unknown or visible.
        compose.onNodeWithTag("map-background-not-downloaded").assertTextEquals("Zone non téléchargée").assertIsDisplayed()
        compose.onNodeWithText("Sans réseau").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pas de réseau : fond de carte indisponible ici").assertDoesNotExist()
        compose.onNodeWithText("Carte hors ligne").assertDoesNotExist()
        compose.runOnIdle { unavailable = true }
        compose.onNodeWithTag("map-background-not-downloaded").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Pas de réseau : fond de carte indisponible ici").performScrollTo().assertIsDisplayed()
        compose.runOnIdle { covered = true }
        compose.onNodeWithText("Carte hors ligne").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("map-background-not-downloaded").assertDoesNotExist()
        compose.onNodeWithText("Pas de réseau : fond de carte indisponible ici").assertDoesNotExist()
        compose.runOnIdle { covered = false; online = false; unavailable = false }
        compose.onNodeWithTag("map-background-not-downloaded").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("map-background-enable").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("map-background-download").assertIsNotEnabled()
        assertEquals(0, enableCalls)
        assertEquals(0, downloadCalls)
        compose.runOnIdle { network = true }
        compose.onNodeWithTag("map-background-download").performClick()
        assertEquals(1, downloadCalls)
        assertEquals(0, enableCalls)
    }
}
