package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.io.File
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * L-CL-28 — la carte d'un canal Santé et l'historique, sur des faits SYNTHÉTIQUES aux formats réels (#112), petite
 * fenêtre 360 × 640 dp et police 200 % : titre, phrase et action entendus par TalkBack, périodes disjointes dépliées,
 * action transmise à l'hôte, deux canaux aux dates différentes, historique « pas encore relu » distinct d'un vide relu,
 * lecture en échec distincte d'une archive modifiée, retour arrière. Captures synthétiques : pas un essai sur Galaxy.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h640dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthChannel2027JourneyTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val dir = File(System.getProperty("captures.dir") ?: "/tmp/claude-0/-home-user-programme-sport/fb2d86a7-fc43-5168-b276-9c6baf53da7a/scratchpad/ui-captures/health-l-cl-28")
    private val zone = ZoneId.of("Europe/Paris")
    private val today = LocalDate.parse("2026-10-19")
    private val now = Instant.parse("2026-10-19T07:30:00Z")
    private val actions = mutableListOf<ChannelAction>()

    private fun run(channel: BackfillChannel, started: String, status: HealthImportStatus, automatic: Boolean) = HealthImportRun("r-$started",
        (if (channel == BackfillChannel.HEALTH_CONNECT) buildJsonObject {
            put("hcChoice", buildJsonObject { put("from", "2026-10-16"); put("until", "2026-10-20"); put("zone", zone.id); put("automatic", automatic)
                putJsonArray("types") { add(JsonPrimitive("WeightRecord")) } }); put("backfillSlice", automatic)
        } else buildJsonObject { put("from", "2026-10-16"); put("until", "2026-10-20"); put("zone", zone.id); put("automatic", automatic)
            putJsonArray("families") { add(JsonPrimitive("HEART_RATE")) }; put("backfillSlice", automatic) }),
        listOf(HealthImportTask("t", buildJsonObject { put("kind", "RECORD:HEART_RATE") }, result = HealthTaskResult.SUCCESS)), started, status,
        pages = 3, records = 120, finishedAt = started, source = if (channel == BackfillChannel.HEALTH_CONNECT) HealthImportSource.HEALTH_CONNECT else HealthImportSource.SAMSUNG_DIRECT)

    private val disjoint = BackfillCursor(coverage = listOf(BackfillRange(LocalDate.parse("2024-01-01"), LocalDate.parse("2024-03-01")),
        BackfillRange(LocalDate.parse("2026-09-20"), today)), recentUntil = Instant.parse("2026-10-19T07:12:00Z"))
    private fun plan(c: BackfillCursor) = BackfillLedger.plan(today, zone, c, LocalDate.parse("2024-01-01"), true, null, BackfillPhase.HISTORY)

    private val samsung = HealthChannels.scene(ChannelFacts(BackfillChannel.SAMSUNG_DIRECT, ChannelAccess.GRANTED, LocalDate.parse("2024-01-01"), plan(disjoint),
        null, false, listOf(run(BackfillChannel.SAMSUNG_DIRECT, "2026-10-19T07:12:00Z", HealthImportStatus.CONFIRMED, true)), null,
        Instant.parse("2026-10-19T06:00:00Z"), now, zone, supported = HOST_CHANNEL_ACTIONS))
    private val hcStale = HealthChannels.scene(ChannelFacts(BackfillChannel.HEALTH_CONNECT, ChannelAccess.GRANTED, LocalDate.parse("2024-01-01"),
        plan(disjoint.copy(recentUntil = Instant.parse("2026-10-10T06:00:00Z"))), null, false,
        listOf(run(BackfillChannel.HEALTH_CONNECT, "2026-10-10T06:00:00Z", HealthImportStatus.CONFIRMED, false)), null,
        Instant.parse("2026-10-10T05:00:00Z"), now, zone, HistoryAccess2027.GRANTED, supported = HOST_CHANNEL_ACTIONS))

    /** Sans défilement ajouté : l'écran d'historique défile lui-même. */
    private fun screen(scale: Float, content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { Surface(Modifier.fillMaxSize()) { content() } }
        }
    }

    private fun themed(scale: Float, content: @Composable () -> Unit) = compose.setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
                }
            }
        }
    }

    private fun capture(name: String) {
        compose.waitForIdle(); dir.mkdirs()
        File(dir, "$name.png").outputStream().use { compose.onAllNodes(isRoot()).onLast().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun assertNothingCut() {
        compose.onAllNodes(SemanticsMatcher("texte") { it.config.contains(SemanticsProperties.Text) }, useUnmergedTree = true).fetchSemanticsNodes().forEach { n ->
            val layouts = mutableListOf<TextLayoutResult>()
            n.config.getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }?.action?.invoke(layouts)
            layouts.forEach { l ->
                assertFalse("« ${l.layoutInput.text} » coupé", l.didOverflowHeight)
                (0 until l.lineCount).forEach { i -> assertFalse("« ${l.layoutInput.text} » : ellipse", l.isLineEllipsized(i)) }
            }
        }
    }

    @Test fun aKeptChannelSaysWhatWasReadAndUnfoldsDisjointPeriodsAt200Percent() {
        themed(2f) { HealthChannelCard2027(samsung, { actions += it }) }
        compose.onNodeWithTag("channel-samsung_direct-head").assertContentDescriptionEquals(samsung.accessibilityFr)
        assertTrue(samsung.accessibilityFr.startsWith("Samsung Health direct : Conservé automatiquement il y a 18 min."))
        compose.onNodeWithTag("channel-samsung_direct-fact-kept").performScrollTo().assertExists()
        compose.onNodeWithText(HealthChannels.AUTO_KEPT_FR, substring = true).assertExists()
        capture("01-samsung-conserve-200")
        compose.onNodeWithTag("channel-samsung_direct-details").performScrollTo()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "replié")).performClick()
        compose.onNodeWithTag("channel-samsung_direct-details").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "déplié"))
        listOf("Lu et conservé du 1 janvier au 29 février 2024", "Reste à relire du 1 mars 2024 au 19 septembre", "Lu et conservé du 20 septembre au 18 octobre")
            .forEachIndexed { i, t -> compose.onNodeWithTag("channel-samsung_direct-span-$i").performScrollTo().assertTextContains(t, substring = true) }
        compose.onNodeWithText(HealthChannels.UNREAD_FR).performScrollTo().assertExists()
        capture("02-samsung-periodes-200")
        assertNothingCut()
        compose.onNodeWithTag("channel-samsung_direct-primary").performScrollTo().assertTextEquals("Lire la prochaine période (du 23 août au 19 septembre)").performClick()
        assertEquals(listOf(ChannelAction.READ_NEXT), actions)
    }

    @Test fun bothChannelsKeepTheirOwnDatesInTheOverview() {
        val opened = mutableListOf<BackfillChannel>()
        themed(1f) { HealthChannelsOverview2027(listOf(samsung, hcStale), { opened += it }); HealthChannelCard2027(hcStale, { actions += it }) }
        compose.onNodeWithTag("channels-overview-samsung_direct").assertTextContains("Conservé automatiquement il y a 18 min", substring = true)
        compose.onNodeWithTag("channels-overview-health_connect").assertTextContains("Pas de lecture réussie depuis 9 jours", substring = true)
        compose.onNodeWithTag("channel-health_connect-head").performScrollTo()
        compose.onNodeWithTag("channel-health_connect-body", useUnmergedTree = true).assertTextContains("(dernière mesure : 10 octobre) restent consultables", substring = true)
        capture("03-deux-canaux")
        compose.onNodeWithTag("channels-overview-health_connect").performClick()
        assertEquals(listOf(BackfillChannel.HEALTH_CONNECT), opened)
    }

    private fun bucket(from: LocalDate, through: LocalDate) = HistoryBucket(SeriesKey("resting_heart_rate", "bpm", "samsung"), "Samsung Health",
        from, through, 30, BigDecimal(58 * 30), BigDecimal(50), BigDecimal(70), BigDecimal(58), Instant.parse("${through}T07:00:00Z"))

    @Test fun threeYearsOfHistoryTellUnreadMonthsFromEmptyReadOnesAndBackLeaves() {
        val from = LocalDate.parse("2023-11-01")
        val cov = SourceCoverage(BackfillChannel.SAMSUNG_DIRECT, listOf(from to LocalDate.parse("2024-02-29"), LocalDate.parse("2024-04-01") to today.minusDays(1)))
        val months = generateSequence(from) { it.plusMonths(1) }.takeWhile { it <= today }.toList()
        val buckets = months.filterNot { it == LocalDate.parse("2024-03-01") || it == LocalDate.parse("2025-06-01") }.map { bucket(it, minOf(it.plusMonths(1).minusDays(1), today)) }
        val scene = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", from, today, HistoryResolution.MONTH,
            HistoryRead.Ready(buckets), null, today, zone, mapOf("samsung" to cov)))
        assertTrue(scene.coverageFr!!.contains("1 mois pas encore relu · 1 mois relu sans mesure"))
        var back = 0
        screen(1f) {
            androidx.activity.compose.BackHandler { back++ }
            HealthHistory2027(scene, null, {}, {}, {}, {}, {}, {}, {}, {})
        }
        compose.onNodeWithText(scene.coverageFr!!, substring = true).performScrollTo().assertExists()
        capture("04-historique-trois-ans")
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertEquals(1, back)
    }

    @Test fun aFailedReadIsNotAChangedArchive() {
        fun s(read: HistoryRead) = HealthHistory.scene(HistoryInputs("resting_heart_rate", "bpm", "FC au repos", LocalDate.parse("2025-01-01"), LocalDate.parse("2025-12-31"),
            HistoryResolution.MONTH, read, null, today, zone))
        var retried = 0
        screen(2f) { HealthHistory2027(s(HistoryRead.Failed), null, {}, {}, {}, {}, {}, {}, { retried++ }, {}) }
        compose.onNodeWithText("Lecture impossible", substring = true).assertExists()
        compose.onAllNodesWithText("a changé", substring = true).assertCountEquals(0)
        capture("05-lecture-en-echec-200")
        assertNothingCut()
        compose.onNodeWithText("Réessayer", substring = true).performScrollTo().performClick()
        assertEquals(1, retried)
    }
}
