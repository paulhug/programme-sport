package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.HealthAutoStatus
import com.programmesport.experience.health.*
import java.time.Instant
import java.time.ZoneId
import java.io.File
import android.graphics.Bitmap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthSyncReadablePageTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pageShowsFamiliesTheirOwnDatesOneAutomaticSwitchAndCollapsedTechnicalDetails() {
        val now = Instant.parse("2026-11-06T08:24:00Z").toEpochMilli()
        val rows = listOf(
            SyncFamilyResult("hc:steps", "Pas", now - 60_000, true, true),
            SyncFamilyResult("hc:sleep", "Sommeil", now - 86_400_000, false, false, "autorisation retirée"))
        val facts = SyncFacts(SyncAvailability.AVAILABLE, emptyList(), true, HealthAutoStatus.READY,
            false, false, false, now, now, 0, false, false, null, null, now, ZoneId.of("UTC"),
            result = SyncResultFacts("Health Connect", rows.first().latestAt, now, rows))
        var rendered by mutableStateOf(facts)
        var dark by mutableStateOf(false)
        var cardOnly by mutableStateOf(false)
        compose.setContent { MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                if (cardOnly) Box(Modifier.width(411.dp).padding(16.dp)) {
                    HealthSyncGlance2027(HealthSync.scene(rendered).glance, {})
                } else Page("Synchronisation", "") {
                    HealthSyncOverview2027(HealthSync.scene(rendered), {}, {}, automatic = true)
                }
            }
        } }
        compose.onNodeWithText("Pas").assertExists()
        compose.onNodeWithText("✓ jusqu'à aujourd'hui, 8 h 23").assertExists()
        compose.onNodeWithText("Sommeil").assertExists()
        compose.onNodeWithText("non autorisé · jusqu'à hier, 8 h 24").assertExists()
        compose.onNodeWithText("Autoriser").assertExists()
        compose.onAllNodesWithText("Synchroniser maintenant").assertCountEquals(1)
        compose.onNodeWithTag("health-sync-auto").assertIsOn()
        compose.onNodeWithTag("health-sync-steps").assertDoesNotExist()
        compose.onNodeWithText("Détail des lectures").assertDoesNotExist()
        compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
        compose.onNodeWithText("Tes données de santé restent sur ce téléphone.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Arrêter : trois choses différentes").assertDoesNotExist()
        compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
        // Requested visual recipe, SYNTHETIC JVM only. No device/permission or imported-data claim.
        System.getenv("D57_CAPTURES_DIR")?.takeIf { it.isNotBlank() }?.let { directory ->
            val out = File(directory).also { it.mkdirs() }
            val complete = facts.result!!.copy(families = rows.map { it.copy(authorized = true, complete = true, reasonFr = null) })
            val states = listOf(
                "current" to facts.copy(result = complete),
                "review" to facts.copy(result = complete.copy(pending = 3)),
                "late" to facts.copy(result = complete.copy(families = rows.map { it.copy(authorized = true) })),
                "stopped" to facts.copy(autoEnabled = false, autoStatus = HealthAutoStatus.DISABLED, result = complete))
            fun capture(name: String, node: SemanticsNodeInteraction) {
                File(out, "synthetic-jvm-d57-$name.png").outputStream().use {
                    check(node.captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it))
                }
            }
            listOf(false, true).forEach { night ->
                val theme = if (night) "dark" else "light"
                compose.runOnIdle { dark = night; rendered = facts; cardOnly = false }
                compose.onNodeWithTag("health-sync-glance").performScrollTo()
                capture("page-$theme", compose.onRoot())
                states.forEach { (name, state) ->
                    compose.runOnIdle { rendered = state; cardOnly = true }
                    capture("$name-$theme", compose.onNodeWithTag("health-sync-glance"))
                }
            }
            compose.runOnIdle { rendered = facts; dark = false; cardOnly = false }
        }
        compose.runOnIdle {
            rendered = facts.copy(result = facts.result!!.copy(families = emptyList(), latestAt = null,
                problemFr = "État local indisponible", journalKnown = false))
        }
        compose.onAllNodesWithText("Aucune donnée importée").assertCountEquals(0)
        compose.onNodeWithText("Date des données indisponible").assertExists()
        compose.runOnIdle { rendered = facts }
        compose.onNodeWithTag("health-sync-advanced").performScrollTo().performClick()
        compose.onNodeWithText("Détail des lectures").assertExists()
    }
}
