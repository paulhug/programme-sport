package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NearbyVenueJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun DiscoverAndSelectAVenueWithoutTypingItsNameOrRecordingASession() {
        val vm = AppModel(ApplicationProvider.getApplicationContext())
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val calls = mutableListOf<String>()
        val controller = RouteController(scope, RouteService { url ->
            calls += url
            """{"features":[{"geometry":{"type":"Point","coordinates":[3.061,50.631]},"properties":{"name":["Stade de démonstration"],"city":["Lille"]}}]}"""
        })
        val snapshot = runBlocking {
            vm.repo.reset()
            vm.repo.put("settings", "settings", Codec.json.encodeToString(Settings(departure = GeoPoint(50.63, 3.06), departureLabel = "Centre de Lille · test")))
            Snapshot(vm.repo.current(), true)
        }
        try {
            compose.setContent {
                MaterialTheme { Surface {
                    RoutePlannerScreen(vm, snapshot, null, "Retour", {}, controller)
                } }
            }
            openOutdoorPlannerForTest(compose)
            compose.onNodeWithTag("choice-Type de parcours").performScrollTo().performClick()
            compose.onNode(hasText("Luc Léger · navettes 20 m") and hasClickAction() and !hasSetTextAction()).performScrollTo().performClick()
            compose.onNodeWithText("Trouver des terrains autour du départ").performScrollTo().assertIsEnabled().performClick()
            compose.onNodeWithText("Stade de démonstration").performScrollTo().assertIsDisplayed()
            assertEquals(2, calls.size)
            assertTrue(calls.none { it.contains("d%C3%A9monstration") })
            val file = File("build/screenshots/023-terrain-decouverte-api${android.os.Build.VERSION.SDK_INT}.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
            compose.onNodeWithText("Stade de démonstration").performClick()
            compose.onNodeWithTag("place-confirm").performScrollTo().performClick()
            compose.onNodeWithText("Aucun terrain choisi").assertDoesNotExist()
            compose.onNodeWithText("Stade de démonstration").assertExists()
            assertTrue(controller.state.value.places.isEmpty())
            assertTrue(runBlocking { vm.repo.current() }.none { it.kind in setOf("activity", "session", "route") })
        } finally { controller.cancel(); scope.cancel() }
    }
}
