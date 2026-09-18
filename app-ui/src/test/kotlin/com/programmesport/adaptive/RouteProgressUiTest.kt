package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.programmesport.*
import java.io.File
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RouteProgressUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun anIncompleteSearchOffersRetryWithoutDiscardingTheAvailableLoop() {
        val fixture =
            javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val calls = mutableListOf<String>()
        val controller =
            RouteController(
                scope,
                RouteService {
                    calls += it
                    if (calls.size == 2) throw MapServiceUnavailable("Service indisponible")
                    fixture
                },
            )
        try {
            compose.setContent {
                val state by controller.state.collectAsState()
                MaterialTheme {
                    Surface {
                        Column(
                            Modifier.fillMaxSize().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                "Carte et parcours",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            RouteSearchStatus(state, controller::cancel, controller::retry)
                            state.selected?.let {
                                Text("Parcours conservé · ${number(it.distanceM / 1000)} km")
                            }
                        }
                    }
                }
            }
            compose.runOnIdle {
                controller.calculate(RouteRequest(GeoPoint(48.8674, 2.3637), distanceM = 2500.0))
            }
            compose.onNodeWithText("Recherche incomplète", substring = true).assertExists()
            compose.onNodeWithText("Parcours conservé", substring = true).assertExists()
            compose.onNodeWithText("Détail des 5 tentatives").performClick()
            compose.onNodeWithText("Tentative 1 · Parcours obtenu").assertExists()
            compose.onNodeWithText("Tentative 2 · Calcul interrompu").assertExists()
            val file = File("build/screenshots/16-recherche-incomplete.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use {
                compose
                    .onRoot()
                    .captureToImage()
                    .asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            compose.onNodeWithText("Réessayer avec les mêmes paramètres").performClick()
            compose.onNodeWithText("Recherche incomplète", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Parcours conservé", substring = true).assertExists()
            compose.runOnIdle {
                assertFalse(controller.state.value.loading)
                assertEquals(calls[0], calls[2])
                assertEquals(2589.6, controller.state.value.selected!!.distanceM, .01)
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aPartialLoopCanBeKeptAndTheSameSearchRestartedFromTheScreen() {
        val fixture =
            javaClass.getResourceAsStream("/ign-public-loop.json")!!.bufferedReader().readText()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        var calls = 0
        val controller =
            RouteController(
                scope,
                RouteService {
                    if (++calls % 2 == 1) fixture else awaitCancellation()
                },
            )
        try {
            compose.setContent {
                val state by controller.state.collectAsState()
                MaterialTheme {
                    Surface {
                        Column(
                            Modifier.fillMaxSize().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                "Carte et parcours",
                                style = MaterialTheme.typography.headlineMedium,
                            )
                            RouteSearchStatus(state, controller::cancel, controller::retry)
                            state.selected?.let {
                                Text(
                                    "Parcours déjà disponible",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text("${it.name} · ${number(it.distanceM / 1000)} km")
                            }
                        }
                    }
                }
            }
            compose.runOnIdle {
                controller.calculate(RouteRequest(GeoPoint(48.8674, 2.3637), distanceM = 2500.0))
            }
            compose.onNodeWithText("Parcours déjà disponible").assertExists()
            val file = File("build/screenshots/15-recherche-progressive.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use {
                compose
                    .onRoot()
                    .captureToImage()
                    .asAndroidBitmap()
                    .compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            compose.onNodeWithText("Arrêter la recherche").performClick()
            compose.onNodeWithText("Parcours déjà disponible").assertExists()
            assertFalse(controller.state.value.loading)
            compose.onNodeWithText("Réessayer avec les mêmes paramètres").performClick()
            compose.onNodeWithText("Arrêter la recherche").assertExists()
            compose.runOnIdle {
                assertTrue(controller.state.value.loading)
                assertEquals(4, calls)
            }
        } finally {
            scope.cancel()
        }
    }
}
