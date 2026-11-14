package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import com.programmesport.HealthAutoStatus
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.HealthImportStatus
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * « Données et sources » (P1-2) : rendus SYNTHÉTIQUES. La page réelle dans l'application (journal vide, archives vides),
 * puis l'état et les sources rendus seuls sur des faits de banc écrits ici (aucune donnée personnelle). Pas une preuve
 * Galaxy ni GPU.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
class SourcesCaptureTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val out = File(System.getProperty("capture.out") ?: "build/screenshots/sources")
    // Cached after the first read on Main: repository fixtures call vm() off Main, where the Activity is unreachable.
    private var vmCached: AppModel? = null
    private fun vm(): AppModel = vmCached ?: ViewModelProvider(compose.activity)[AppModel::class.java].also { vmCached = it }
    private fun capture(name: String) {
        compose.waitForIdle(); out.mkdirs()
        File(out, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onFirst().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun page(prefix: String) {
        val model = vm()
        compose.repositoryFixture { model.repo.reset() }
        compose.awaitOrDump("journal", 20_000) { vm().state.value.loaded }
        compose.openProductDestination("sync")
        compose.awaitOrDump("page synchronisation", 20_000) { compose.onAllNodesWithTag("health-sync-advanced").fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithTag("sources-state").fetchSemanticsNodes().isNotEmpty() }
        compose.openSyncAdvanced()
        compose.awaitOrDump("sources", 20_000) { compose.onAllNodesWithTag("sources-state").fetchSemanticsNodes().isNotEmpty() }
        compose.awaitOrDump("bilans locaux lus", 20_000) {
            compose.onAllNodesWithText("Lecture de l’état local…").fetchSemanticsNodes().isEmpty()
        }
        capture("$prefix-01-page")
        compose.onNodeWithTag("source-files").performScrollTo()
        capture("$prefix-02-sources")
        if (compose.onAllNodesWithTag("sync-diagnostics").fetchSemanticsNodes().isEmpty())
            compose.onNodeWithTag("health-sync-advanced").performScrollTo().performClick()
        compose.onNodeWithTag("sync-diagnostics").performScrollTo()
        capture("$prefix-03-consulter")
        // Le diagnostic est replié : la vérification n'apparaît qu'après un geste.
        compose.onAllNodesWithTag("sync-last-run").assertCountEquals(0)
        compose.onNodeWithTag("sync-diagnostics").performClick()
        compose.onNodeWithTag("sync-last-run").performScrollTo().assertExists()
        capture("$prefix-04-diagnostic")
        compose.onNodeWithTag("sync-back").performScrollTo().performClick()
        compose.awaitOrDump("page fermée", 20_000) { compose.onAllNodesWithTag("sources-state").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun light() = page("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h800dp-night") fun dark() = page("sombre")
    @Test @Config(fontScale = 2f) fun large() = page("grand")

    private val zone = ZoneId.of("Europe/Paris")
    private fun ms(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant().toEpochMilli()
    private fun inst(s: String): Instant = Instant.ofEpochMilli(ms(s))
    private val now = ms("2026-10-11T10:00:00")
    private fun sync(cats: List<SyncCategory>, enabled: Boolean, success: Long?, attempt: Long? = success) =
        SyncFacts(SyncAvailability.AVAILABLE, cats, enabled, HealthAutoStatus.READY, false, true, false, attempt, success, 0, false, false,
            null, null, now, zone)

    private fun scenarios(): List<Pair<String, SourcesHub>> {
        val empty = ArchiveChannelFacts(null, null, null, 0)
        val confirmed = ArchiveAttempt(inst("2026-10-05T09:12:00"), inst("2026-10-05T09:14:00"), HealthImportStatus.CONFIRMED, false, 1_240)
        val cancelled = ArchiveAttempt(inst("2026-10-11T08:00:00"), null, HealthImportStatus.CANCELLED, false, 0)
        val review = ArchiveAttempt(inst("2026-10-11T09:20:00"), null, HealthImportStatus.REVIEW, false, 48)
        val none = listOf(SyncCategory("Pas quotidiens", false, false), SyncCategory("Sommeil quotidien", false, false))
        val granted = listOf(SyncCategory("Pas quotidiens", false, true), SyncCategory("Sommeil quotidien", false, true), SyncCategory("Poids", false, false))
        val auto = listOf(SyncCategory("Pas quotidiens", true, true), SyncCategory("Sommeil quotidien", true, true))
        fun hub(s: SyncFacts, samsung: ArchiveChannelFacts, hc: ArchiveChannelFacts, files: Int = 0) =
            HealthSources2027.of(SourcesFacts(s, HealthSync.scene(s), ArchiveRead.READY, samsung, hc, true, files))
        return listOf(
            "a-premiere" to hub(sync(none, false, null), empty, empty),
            "b-samsung-annule" to hub(sync(granted, false, null), ArchiveChannelFacts(cancelled, confirmed, null, 0), empty, files = 2),
            "c-hc-attente" to hub(sync(auto, true, ms("2026-10-11T07:00:00")), ArchiveChannelFacts(confirmed, confirmed, null, 0),
                ArchiveChannelFacts(review, null, ArchivePending.REVIEW, 1)),
            "d-auto" to hub(sync(auto, true, ms("2026-10-10T23:04:00"), ms("2026-10-11T08:30:00")), ArchiveChannelFacts(confirmed, confirmed, null, 0), empty),
        )
    }

    private fun states(prefix: String) {
        scenarios().forEach { (name, hub) ->
            compose.activity.setContent {
                MaterialTheme(colorScheme = sportColors(androidx.compose.foundation.isSystemInDarkTheme()), typography = SportTypography, shapes = SportShapes) {
                    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp)) {
                        SourcesOverview2027(hub, {}, {}, {}, {}, {})
                    }
                }
            }
            compose.waitForIdle()
            capture("$prefix-etat-$name")
        }
        // Ce qui doit rester vrai : la réussite ancienne est dite à côté de la tentative récente annulée.
        val b = scenarios().first { it.first == "b-samsung-annule" }.second
        assertTrue(b.lastSuccessFr!!.contains("lecture confirmée"))
        assertTrue(b.lastAttemptFr!!.contains("annulé"))
        assertEquals("Autorisé, jamais lu", b.sources.first { it.key == SourceKey.HEALTH_CONNECT }.stateFr)
    }

    @Test @Config(qualifiers = "fr-rFR-w360dp-h1400dp") fun statesLight() = states("clair")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h1400dp-night") fun statesDark() = states("sombre")
    @Test @Config(qualifiers = "fr-rFR-w360dp-h2200dp", fontScale = 2f) fun statesLarge() = states("grand")
}
