package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.*
import java.io.File
import java.time.Instant
import kotlinx.coroutines.launch
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(
    sdk = [34, 35, 36],
    qualifiers = "fr-rFR-w411dp-h891dp",
    application = TestSportApplication::class,
)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val now = Instant.parse("2026-09-16T12:00:00Z").toEpochMilli()
    private val incoming =
        HealthImport.observation(
            HealthCategory.WEIGHT,
            "record/w",
            "weight",
            80.0,
            "kg",
            now - 1000,
            "UTC",
            "test.source",
            now - 1000,
        )

    private fun capture(name: String) {
        val file = File("build/screenshots/$name-api${android.os.Build.VERSION.SDK_INT}.png")
        file.parentFile!!.mkdirs()
        val bitmap = compose.runOnIdle {
            val view = org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also {
                view.draw(android.graphics.Canvas(it))
            }
        }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun samsungIsPreselectedAndChoosingADistinctCopyCancelsItsRetirement() {
        val samsung =
            HealthImport.activity(
                "record/s",
                "run",
                now,
                "UTC",
                1800,
                HealthSourcePriority.SAMSUNG,
                now,
                "Samsung",
            )
        val other =
            HealthImport.activity(
                "record/o",
                "run",
                now,
                "UTC",
                1790,
                "com.strava",
                now,
                "Strava",
            )
        val review = HealthImport.review(listOf(samsung, other), emptyList())
        var chosen: Map<String, HealthImportChoice>? = null
        compose.setContent {
            MaterialTheme {
                HealthConnectContent(
                    HealthImportState(
                        access = HealthAccess(HealthAvailability.AVAILABLE),
                        review = review,
                    ),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    { chosen = it },
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithTag("health-prefer-${samsung.entity}").performScrollTo().assertIsOn()
        capture("37-health-priorite-samsung")
        compose.onNodeWithTag("health-confirm").performScrollTo().performClick()
        assertEquals(HealthImportAction.PREFER_SAMSUNG, chosen!![samsung.entity]!!.action)
        assertEquals(HealthImportAction.SKIP, chosen!![other.entity]!!.action)
        compose.onNodeWithTag("health-separate-${other.entity}").performScrollTo().performClick()
        compose.onNodeWithTag("health-prefer-${samsung.entity}").assertIsOff()
        compose.onNodeWithTag("health-confirm").performScrollTo().performClick()
        assertEquals(HealthImportAction.KEEP_SEPARATE, chosen!![other.entity]!!.action)
        assertEquals(HealthImportAction.SKIP, chosen!![samsung.entity]!!.action)
    }

    @Test
    fun collidingUpdateIsUncheckedAndShowsBothSourcesBeforeConfirmation() {
        val old =
            HealthImport.observation(
                HealthCategory.WEIGHT,
                "record/samsung",
                "weight",
                80.0,
                "kg",
                now - 3600000,
                "UTC",
                "Samsung Health",
                now,
            )
        val updated =
            HealthImport.observation(
                HealthCategory.WEIGHT,
                "record/samsung",
                "weight",
                81.0,
                "kg",
                now,
                "UTC",
                "Samsung Health",
                now,
            )
        val heads =
            listOf(old, incoming).map { r ->
                Entry(
                    "head-${r.entity}",
                    r.entity,
                    r.kind,
                    r.at,
                    now,
                    "UTC",
                    r.payload,
                    null,
                    false,
                    HealthImport.SOURCE,
                    r.sourceId,
                )
            }
        val review = HealthImport.review(listOf(updated), heads)
        var chosen: Map<String, HealthImportChoice>? = null
        compose.setContent {
            MaterialTheme {
                HealthConnectContent(
                    HealthImportState(
                        access = HealthAccess(HealthAvailability.AVAILABLE),
                        review = review,
                    ),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    { chosen = it },
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithTag("health-select-${updated.entity}").performScrollTo().assertIsOff()
        compose.onNodeWithTag("health-confirm").assertIsNotEnabled()
        compose
            .onNodeWithText("Doublon possible · mettre à jour en conservant les autres")
            .assertExists()
        compose.onNodeWithTag("health-select-${updated.entity}").performClick()
        compose.onNodeWithTag("health-confirm").performScrollTo().performClick()
        assertEquals(HealthImportAction.KEEP_SEPARATE, chosen!![updated.entity]!!.action)
        capture("36-health-doublon-mise-a-jour")
    }

    @Test
    fun unavailableSystemUpdateOpensAndroidSettingsWithoutOfferingTheLegacyApp() {
        val context =
            androidx.test.core.app.ApplicationProvider.getApplicationContext<
                android.content.Context
            >()
        val intent = healthSystemSettings(context)
        assertTrue(
            intent.action in
                setOf(
                    "android.health.connect.action.HEALTH_HOME_SETTINGS",
                    "android.health.connect.action.MANAGE_HEALTH_DATA",
                )
        )
        assertNull(intent.data)
        var opened = 0
        compose.setContent {
            MaterialTheme {
                HealthConnectContent(
                    HealthImportState(access = HealthAccess(HealthAvailability.UPDATE_REQUIRED)),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    {},
                    {},
                    {},
                    { opened++ },
                )
            }
        }
        compose.onNodeWithText("Installer / mettre à jour Health Connect").assertDoesNotExist()
        compose
            .onNodeWithText("Ouvrir les réglages Health Connect")
            .performScrollTo()
            .performClick()
        assertEquals(1, opened)
        compose.onNodeWithTag("health-read").assertDoesNotExist()
    }

    @Test
    fun dataSelectionPreviewAndExplicitConfirmationAreSeparateActions() {
        var reads = 0
        var writes = 0
        var authorized = emptySet<HealthCategory>()
        val gateway =
            object : HealthGateway {
                override suspend fun access() =
                    HealthAccess(HealthAvailability.AVAILABLE, setOf(HealthCategory.WEIGHT))

                override suspend fun read(
                    categories: Set<HealthCategory>,
                    window: HealthWindow,
                ): HealthReadResult {
                    assertEquals(setOf(HealthCategory.WEIGHT), categories)
                    reads++
                    return HealthReadResult(listOf(incoming))
                }

                override suspend fun disconnect() = Unit
            }
        val importer =
            HealthImporter(
                gateway,
                { HealthJournalSnapshot(emptyList()) },
                { _, choices ->
                    assertEquals(HealthImportAction.IMPORT, choices[incoming.entity]!!.action)
                    ++writes
                },
            )
        compose.setContent {
            val state by importer.state.collectAsState()
            val scope = rememberCoroutineScope()
            LaunchedEffect(Unit) { importer.refresh() }
            MaterialTheme {
                HealthConnectContent(
                    state,
                    {},
                    { authorized = it },
                    { scope.launch { importer.refresh() } },
                    { types, days ->
                        scope.launch { importer.read(types, HealthWindow.recent(days, now, "UTC")) }
                    },
                    { choices -> scope.launch { importer.confirm(choices) } },
                    { scope.launch { importer.disconnect() } },
                    importer::discardPreview,
                    {},
                )
            }
        }
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("health-type-WEIGHT").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, reads)
        assertEquals(0, writes)
        // Every category is preselected since 06/11 (2070857b2): the granted WEIGHT can be read, nothing is read yet.
        compose.onNodeWithTag("health-read").assertIsEnabled()
        // Keep exactly WEIGHT and HRV chosen: deselect every other preselected category.
        HealthCategory.entries.filter { it != HealthCategory.WEIGHT && it != HealthCategory.HRV }.forEach { category ->
            if (compose.onAllNodesWithTag("health-type-${category.name}").fetchSemanticsNodes().isNotEmpty())
                compose.onNodeWithTag("health-type-${category.name}").performScrollTo().performClick()
        }
        compose.onNodeWithText("Autoriser les catégories choisies").performScrollTo().performClick()
        assertEquals(setOf(HealthCategory.WEIGHT, HealthCategory.HRV), authorized)
        compose.onNodeWithTag("health-read").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("health-confirm").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, reads)
        assertEquals(0, writes)
        compose.onNodeWithTag("health-confirm").performScrollTo().assertIsEnabled()
        compose
            .onNodeWithTag("health-date-${incoming.entity}")
            .assertTextEquals("16 sept. 2026 · 11:59 · UTC")
        capture("26-health-connect-apercu")
        compose.onNodeWithTag("health-select-${incoming.entity}").performScrollTo().performClick()
        compose.onNodeWithTag("health-confirm").assertIsNotEnabled()
        compose.onNodeWithTag("health-select-${incoming.entity}").performClick()
        compose.onNodeWithTag("health-confirm").performScrollTo().performClick()
        compose.waitUntil(10000) {
            compose.onAllNodesWithTag("health-message").fetchSemanticsNodes().any {
                it.config.toString().contains("Import confirmé")
            }
        }
        assertEquals(1, writes)
        compose.onNodeWithTag("health-confirm").assertDoesNotExist()
    }

    @Test
    fun unavailableProviderExplainsFallbackAndPrivacyWithoutAnImportButton() {
        compose.setContent {
            MaterialTheme {
                HealthConnectContent(
                    HealthImportState(access = HealthAccess(HealthAvailability.UNAVAILABLE)),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    {},
                    {},
                    {},
                    {},
                )
            }
        }
        compose
            .onNodeWithText(
                "Health Connect indisponible sur cet appareil. La saisie manuelle reste disponible."
            )
            .assertExists()
        compose.onNodeWithTag("health-read").assertDoesNotExist()
        // The privacy explanation now lives in « Comment c'est calculé » of the same screen.
        compose.onNodeWithTag("health-connect-calculation").performScrollTo().performClick()
        compose.onNodeWithText(healthPrivacy[2]).performScrollTo().assertExists()
        capture("27-health-connect-confidentialite")
    }

    @Test
    fun sourceDeletionIsUncheckedUntilExplicitlySelectedAndShownWithItsLocalValue() {
        val local =
            Entry(
                "local",
                incoming.entity,
                incoming.kind,
                incoming.at,
                now,
                "UTC",
                incoming.payload,
                null,
                false,
                HealthImport.SOURCE,
                incoming.sourceId,
            )
        val review =
            HealthImport.review(
                emptyList(),
                HealthJournalSnapshot(listOf(local)),
                listOf(HealthDeletion(HealthCategory.WEIGHT, incoming.sourceId, now)),
            )
        val deletion = review.deletionItems.single()
        var confirmed: Map<String, HealthImportChoice>? = null
        compose.setContent {
            MaterialTheme {
                HealthConnectContent(
                    HealthImportState(
                        access =
                            HealthAccess(
                                HealthAvailability.AVAILABLE,
                                setOf(HealthCategory.WEIGHT),
                            ),
                        review = review,
                        categories = setOf(HealthCategory.WEIGHT),
                        window = HealthWindow.recent(7, now, "UTC"),
                        resumable = true,
                    ),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    { confirmed = it },
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithTag("health-delete-${deletion.entity}").performScrollTo().assertIsOff()
        compose.onNodeWithText("Poids : 80 kg").assertExists()
        compose.onNodeWithTag("health-delete-${deletion.entity}").performClick().assertIsOn()
        capture("28-health-connect-suppression")
        compose.onNodeWithTag("health-confirm").performScrollTo().performClick()
        assertEquals(HealthImportAction.REMOVE_SOURCE_COPY, confirmed!![deletion.entity]!!.action)
    }

    @Test
    fun resettingSyncRequiresItsOwnConfirmationAndExplainsJournalRetention() {
        var resets = 0
        compose.setContent {
            MaterialTheme {
                HealthConnectContent(
                    HealthImportState(
                        access = HealthAccess(HealthAvailability.AVAILABLE),
                        resumable = true,
                    ),
                    {},
                    {},
                    {},
                    { _, _ -> },
                    {},
                    {},
                    {},
                    {},
                    resetSync = { resets++ },
                )
            }
        }
        compose
            .onNodeWithText("Réinitialiser le suivi des imports")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Repartir d’une nouvelle lecture ?").assertExists()
        assertEquals(0, resets)
        compose.onNodeWithText("Annuler").performClick()
        assertEquals(0, resets)
        compose
            .onNodeWithText("Réinitialiser le suivi des imports")
            .performScrollTo()
            .performClick()
        compose.onNodeWithText("Réinitialiser le suivi").performClick()
        assertEquals(1, resets)
    }
}
