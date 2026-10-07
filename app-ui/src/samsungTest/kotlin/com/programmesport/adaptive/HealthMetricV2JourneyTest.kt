package com.programmesport.adaptive

import android.graphics.Bitmap
import android.database.Cursor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteQuery
import com.programmesport.healtharchive.*
import java.time.*
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthMetricV2JourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun capture(name: String) {
        val file = File("build/screenshots/v2-$name-SYNTHETIC.png"); file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun record(day: LocalDate = LocalDate.now(ZoneId.systemDefault())): RawHealthRecord {
        val zone = ZoneId.systemDefault()
        val start = day.atTime(10, 0).atZone(zone).toInstant()
        return EpisodeFixtures.record(99, "HeartRateRecord", buildJsonObject {
            put("samples", buildJsonArray {
                listOf(62, 84, 70).forEachIndexed { index, value -> add(buildJsonObject {
                    put("time", start.plusSeconds(12 * 60 + 34 + index * 60L).toString())
                    put("beatsPerMinute", buildJsonObject { put("value", value); put("unit", "bpm") })
                }) }
            })
        }).copy(time = MeasureTime(start.toString(), start.plusSeconds(1800).toString()))
    }

    @Test fun fineOnlyHeartRateOpensHonestHourlyUniverseAndExactPointSource() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val raw = record()
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                HealthHomeScreen({}, {}, { _, _ -> }, data)
            } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Fréquence cardiaque").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Fréquence cardiaque").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Minimum observé").assertExists()
            compose.onNodeWithText("Maximum observé").assertExists()
            compose.onNodeWithText("3 observations", substring = true).assertExists()
            compose.onNodeWithText("Minimum observé").performScrollTo()
            capture("heart-rate-hour-minmax")
            compose.onNodeWithTag("health-metric-chart").performScrollTo().performTouchInput { click(center) }
            compose.onNodeWithTag("health-point-evidence").performScrollTo().assertExists()
            compose.onNodeWithText("Contexte non établi", substring = true).assertExists()
            compose.onNodeWithText("Source du point inspecté").assertExists()
            capture("heart-rate-hour-evidence")
            compose.onNodeWithText("Retour à Santé").performScrollTo()
            compose.onNodeWithTag("period-DAY").performScrollTo().performClick()
            compose.onNodeWithTag("period-DAY").assertIsSelected()
            compose.waitUntil(20000) { compose.onAllNodesWithText("3 observations", substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("period-DAY").performScrollTo()
            capture("heart-rate-day")
            assertEquals(raw, data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun detailReaderNeverConvertsAnExcludedSampleOrMissingWindowIntoZero() = runBlocking {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val raw = record()
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            val from = Instant.parse(raw.time.start); val until = Instant.parse(raw.time.end!!)
            val original = data.current(from, until).records.single()
            val point = HealthEpisodes.points(original).first()
            data.correct(HealthCorrection.exclude(point))
            val read = readHealthMetricWindow(data, HealthMetricRange(from, until), ZoneId.systemDefault())
            assertFalse(read.limited)
            assertEquals(listOf(70, 84), read.values.map { it.value.toInt() }.sorted())
            assertFalse(read.values.any { it.id == point.id })
            val empty = readHealthMetricWindow(data, HealthMetricRange(until, until.plusSeconds(3600)), ZoneId.systemDefault())
            assertTrue(empty.values.isEmpty())
            assertEquals(raw, data.current(from, until).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun anIncomingMetricReopensAfterOverviewWasSavedInTheHealthTab() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val raw = record()
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        val point = HealthEpisodes.points(data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single()).first()
        val metric = HealthMetricExplorer.value(point, raw)!!
        val key = "${metric.metric}|${metric.unit}|${metric.sourceKey}"
        try {
            compose.setContent {
                var health by remember { mutableStateOf(true) }
                var incoming by remember { mutableStateOf<String?>(null) }
                val state = rememberSaveableStateHolder()
                MaterialTheme {
                    Column {
                        Button({ health = false }, Modifier.testTag("fixture-today")) { Text("Aujourd’hui") }
                        Button({ incoming = key; health = true }, Modifier.testTag("fixture-signal")) { Text("Signal cardio") }
                        if (health) state.SaveableStateProvider("health-tab") { HealthHomeScreen({}, {}, { _, _ -> }, data, incoming) }
                    }
                }
            }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Mesures à explorer").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("fixture-today").performClick()
            compose.onNodeWithTag("fixture-signal").performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithText("Retour à Santé").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Retour à Santé").performScrollTo().performClick()
            compose.onNodeWithTag("fixture-today").performClick()
            compose.onNodeWithTag("fixture-signal").performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithText("Retour à Santé").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Retour à Santé").performScrollTo()
            compose.onNodeWithTag("period-HOUR").performScrollTo().performClick()
            compose.onNodeWithTag("period-HOUR").assertIsSelected()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
        } finally { database.helper.close() }
    }

    @Test fun anHourSelectedBeforeIncomingMetricMetadataLoadsUsesTheObservedHour() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val raw = record()
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        val original = data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single()
        val metric = HealthMetricExplorer.value(HealthEpisodes.points(original).first(), raw)!!
        val key = "${metric.metric}|${metric.unit}|${metric.sourceKey}"
        val metadata = DeferredMetadata(database.helper.writableDatabase)
        try {
            compose.setContent { MaterialTheme { HealthHomeScreen({}, {}, { _, _ -> }, metadata.data, key) } }
            compose.awaitOrDump("La lecture des métadonnées synthétiques est bloquée", 20000) {
                metadata.entered.count == 0L && compose.onAllNodesWithText("Ouverture de l’archive locale…")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            // The return action and hour choice are already live while metadata is pending.
            compose.onNodeWithText("Retour à Santé").assertExists()
            compose.onNodeWithTag("period-HOUR").performScrollTo().performClick()
            compose.onNodeWithTag("period-HOUR").assertIsSelected()
            compose.onNodeWithTag("health-metric-chart").assertDoesNotExist()
            println("SYNTHETIC_PENDING_METADATA_HOUR\n${compose.screen()}")
            metadata.release.countDown()
            compose.awaitOrDump("La métrique synthétique est résolue", 20000) {
                compose.onAllNodesWithText("Fréquence cardiaque").fetchSemanticsNodes().isNotEmpty()
            }
            val zone = ZoneId.systemDefault()
            val start = Instant.parse(raw.time.start).atZone(zone).withMinute(0).withSecond(0).withNano(0)
            val expected = "${start.format(healthExactDate)} → ${start.plusHours(1).format(healthExactDate)}"
            println("SYNTHETIC_RESOLVED_METADATA_HOUR\n${compose.screen()}")
            compose.awaitOrDump("L’heure demandée rejoint l’observation source résolue", 20000) {
                compose.onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(expected).assertExists()
            compose.onNodeWithTag("period-HOUR").assertIsSelected()
            compose.awaitOrDump("Les mesures de l’heure source sont affichées", 20000) {
                compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText("3 observations", substring = true).assertExists()
            assertEquals(raw, data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single().raw)
        } finally { metadata.release.countDown(); database.helper.close() }
    }

    @Test fun explicitPreviousHourCancelsThePendingAlignmentWithoutMovingTheUsersWindow() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val zone = ZoneId.systemDefault()
        val day = LocalDate.now(zone)
        val raw = record(day.minusDays(1))
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        val original = data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single()
        val metric = HealthMetricExplorer.value(HealthEpisodes.points(original).first(), raw)!!
        val key = "${metric.metric}|${metric.unit}|${metric.sourceKey}"
        val metadata = DeferredMetadata(database.helper.writableDatabase)
        try {
            compose.setContent { MaterialTheme { HealthHomeScreen({}, {}, { _, _ -> }, metadata.data, key) } }
            compose.awaitOrDump("Les métadonnées sont en attente avant navigation horaire", 20000) {
                metadata.entered.count == 0L && compose.onAllNodesWithText("Ouverture de l’archive locale…")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("period-HOUR").performScrollTo().performClick()
            compose.onNodeWithTag("period-HOUR").assertIsSelected()
            compose.onNodeWithText("← Précédent").performScrollTo().performClick()
            val end = day.atStartOfDay(zone)
            val expected = "${end.minusHours(1).format(healthExactDate)} → ${end.format(healthExactDate)}"
            compose.onNodeWithText(expected).assertExists()
            metadata.release.countDown()
            compose.awaitOrDump("La source se résout sans déplacer la fenêtre choisie", 20000) {
                compose.onAllNodesWithText("Fréquence cardiaque").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithText("Aucune valeur dans cette fenêtre").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(expected).assertExists()
            compose.onNodeWithTag("period-HOUR").assertIsSelected()
            compose.onNodeWithTag("health-metric-chart").assertDoesNotExist()
            assertEquals(raw, data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single().raw)
        } finally { metadata.release.countDown(); database.helper.close() }
    }

    @Test fun selectingDayWhileMetadataIsPendingKeepsThatPeriodAfterResolution() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val raw = record()
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        val original = data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single()
        val metric = HealthMetricExplorer.value(HealthEpisodes.points(original).first(), raw)!!
        val key = "${metric.metric}|${metric.unit}|${metric.sourceKey}"
        val metadata = DeferredMetadata(database.helper.writableDatabase)
        try {
            compose.setContent { MaterialTheme { HealthHomeScreen({}, {}, { _, _ -> }, metadata.data, key) } }
            compose.awaitOrDump("Les métadonnées sont en attente avant choix du jour", 20000) {
                metadata.entered.count == 0L && compose.onAllNodesWithText("Ouverture de l’archive locale…")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("period-HOUR").performScrollTo().performClick()
            compose.onNodeWithTag("period-HOUR").assertIsSelected()
            compose.onNodeWithTag("period-DAY").performScrollTo().performClick()
            compose.onNodeWithTag("period-DAY").assertIsSelected()
            metadata.release.countDown()
            compose.awaitOrDump("Le jour demandé charge ses mesures exactes", 20000) {
                compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("period-DAY").assertIsSelected()
            compose.onNodeWithTag("period-HOUR").assertIsNotSelected()
            compose.onNodeWithText("3 observations", substring = true).assertExists()
            assertEquals(raw, data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single().raw)
        } finally { metadata.release.countDown(); database.helper.close() }
    }

    /** Pause the real asynchronous SQL boundary; no metric values or metadata are mocked. */
    private class DeferredMetadata(sqlite: SupportSQLiteDatabase) {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        private val armed = AtomicBoolean(true)
        val data = HealthDataStore(object : SupportSQLiteDatabase by sqlite {
            override fun query(query: SupportSQLiteQuery): Cursor {
                if (query.sql.startsWith("SELECT MIN(r.startSecond),MAX(r.endSecond)") &&
                    armed.compareAndSet(true, false)) {
                    entered.countDown()
                    check(release.await(20, TimeUnit.SECONDS)) { "SYNTHETIC_METADATA_GATE_TIMEOUT" }
                }
                return sqlite.query(query)
            }
        })
    }

    @Test fun globalSearchOpensTheOldFineMetricInsteadOfAnotherMetricsLatestYear() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val zone = ZoneId.systemDefault()
        val old = record(LocalDate.now(zone).minusYears(2))
        val recent = EpisodeFixtures.record(100, "WeightRecord", buildJsonObject {
            put("weight", buildJsonObject { put("value", 81); put("unit", "kg") })
        }).copy(time = MeasureTime(LocalDate.now(zone).atTime(8, 0).atZone(zone).toInstant().toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(old, recent)).id, true)
        try {
            compose.setContent { MaterialTheme { HealthHomeScreen({}, {}, { _, _ -> }, data) } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Poids").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("health-global-search").performScrollTo().performTextReplacement("fréquence cardiaque")
            compose.waitUntil(30000) { compose.onAllNodesWithText("Fréquence cardiaque").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Fréquence cardiaque").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("3 observations", substring = true).assertExists()
            compose.onNodeWithText("Minimum observé").performScrollTo().performClick()
            compose.onNodeWithTag("health-point-evidence").performScrollTo().assertExists()
            val expected = Instant.parse(old.time.start).plusSeconds(12 * 60 + 34).atZone(zone).format(healthExactDate)
            compose.onNode(hasText(expected) and hasAnyAncestor(hasTestTag("health-point-evidence"))).assertExists()
            compose.onNodeWithTag("health-metric-chart-inspected").assertTextContains("$expected · 62 bpm", substring = true)
            compose.onNodeWithText("Maximum observé").performScrollTo().performClick()
            val maximumTime = Instant.parse(old.time.start).plusSeconds(13 * 60 + 34).atZone(zone).format(healthExactDate)
            compose.onNodeWithTag("health-metric-chart-inspected").assertTextContains("$maximumTime · 84 bpm", substring = true)
            compose.onNodeWithText("Retour à Santé").performScrollTo().performClick()
            compose.onNodeWithTag("health-global-search").assertTextContains("fréquence cardiaque")
            assertEquals(old, data.current(Instant.parse(old.time.start), Instant.parse(old.time.end!!)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun allHistoryHasNoPreviousWindowToInvertAnArchiveBoundary() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val raw = record()
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            compose.setContent { MaterialTheme { HealthHomeScreen({}, {}, { _, _ -> }, data) } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Mesures à explorer").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("period-ALL").performScrollTo().performClick()
            compose.onNodeWithText("← Précédent").assertIsNotEnabled()
            compose.onNodeWithText("Suivant →").assertIsNotEnabled()
        } finally { database.helper.close() }
    }

    @Test fun sourceSummaryNeverBecomesAnExtraFineSampleOrFallbackAfterExclusion() = runBlocking {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val from = LocalDate.now(ZoneId.systemDefault()).atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant()
        val at = from.plusSeconds(1).plusNanos(123456789)
        fun q(number: Number, unit: String) = buildJsonObject { put("value", number); put("unit", unit) }
        val raw = EpisodeFixtures.record(102, "HeartRateType", buildJsonObject {
            put("HEART_RATE", q(99, "bpm"))
            put("SERIES_DATA", buildJsonArray {
                add(buildJsonObject { put("startTime", at.toString()); put("endTime", from.plusSeconds(2).toString()); put("heartRate", q(101.25, "bpm")) })
                add(buildJsonObject { put("heartRate", JsonNull) })
                add(buildJsonObject { put("heartRate", q(42, "UNVERIFIED")) })
            })
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(300).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            val original = data.current(from, from.plusSeconds(300)).records.single()
            val point = HealthEpisodes.points(original).single()
            val range = HealthMetricRange(from, from.plusSeconds(300))
            val read = readHealthMetricWindow(data, range, ZoneId.systemDefault())
            val statistics = HealthMetricExplorer.statistics(read.values, ZoneId.systemDefault())!!
            assertEquals(1, statistics.observations)
            assertEquals(0, statistics.mean.compareTo(java.math.BigDecimal("101.25")))
            assertEquals(at, read.values.single().at)
            data.correct(HealthCorrection.exclude(point))
            assertTrue(readHealthMetricWindow(data, range, ZoneId.systemDefault()).values.isEmpty())
            val withoutPoint = HealthMetricRange(from.plusSeconds(3), from.plusSeconds(300))
            assertTrue(readHealthMetricWindow(data, withoutPoint, ZoneId.systemDefault()).values.isEmpty())
            assertEquals(raw, data.current(from, from.plusSeconds(300)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun theObservedBaselineUsesEightActualComparablePreviousHourPoints() {
        val database = SyntheticHealthDatabase()
        val data = database.data
        val current = record()
        val from = Instant.parse(current.time.start).minusSeconds(3600)
        val previous = EpisodeFixtures.record(98, "HeartRateRecord", buildJsonObject {
            put("samples", buildJsonArray { repeat(8) { index -> add(buildJsonObject {
                put("time", from.plusSeconds(12 * 60 + 34 + index * 60L).toString())
                put("beatsPerMinute", buildJsonObject { put("value", 60 + index * 2); put("unit", "bpm") })
            }) } })
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(1800).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(previous, current)).id, true)
        try {
            compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                HealthHomeScreen({}, {}, { _, _ -> }, data)
            } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Fréquence cardiaque").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Fréquence cardiaque").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-observed-baseline").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("health-observed-baseline").performScrollTo()
                .assertTextContains("63,5 – 70,5 bpm", substring = true)
            compose.onNodeWithText("3 observations contre 8", substring = true).assertExists()
            capture("heart-rate-baseline")
            assertEquals(setOf(previous, current), data.current(from, Instant.parse(current.time.end!!)).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }

    @Test fun changingWindowDropsAnUnavailableContextAndAnExplicitExtremeShowsItsActualPoint() {
        val zone = ZoneId.systemDefault()
        val from = Instant.parse(record().time.start)
        val raw = record()
        val sourceKey = HealthMetricExplorer.sourceKey(raw)
        fun point(id: String, seconds: Long, number: Int) = HealthDashboardValue("heart_rate", "Cardio", "Fréquence cardiaque",
            java.math.BigDecimal(number), "bpm", from.plusSeconds(seconds), id, "Source synthétique", "samples[$id]", sourceKey)
        val a = point("context-a", 600, 62)
        val b = point("context-b", 4200, 74)
        val c = point("context-c", 7800, 70)
        val maximum = point("context-maximum", 8100, 84)
        fun run(start: Instant, end: Instant) = HealthEpisode("context-run", HealthEpisodeKind.RUN, "Course observée",
            start, end, ContextConfidence.OBSERVED, emptyList(), emptyList(), emptyList(), "Intervalle source synthétique")
        val descriptor = HealthMetricDescriptor(a.metric, a.family, a.label, a.unit, a.source, a.sourceKey, a.revision, a.at, fine = true)
        compose.setContent { MaterialTheme {
            var phase by remember { mutableIntStateOf(0) }
            var chosen by remember { mutableStateOf<String?>(null) }
            val start = from.plusSeconds(phase * 3600L)
            Page("Contexte de la mesure") {
                Button({ phase = (phase + 1).coerceAtMost(2); chosen = null }, Modifier.testTag("fixture-next-window")) { Text("Fenêtre suivante") }
                Button({ chosen = maximum.id }, Modifier.testTag("fixture-open-extreme")) { Text("Ouvrir l’extrême reçu") }
                HealthMetricDetails(descriptor, when (phase) { 0 -> listOf(a); 1 -> listOf(b); else -> listOf(c, maximum) },
                    when (phase) { 0 -> listOf(run(from, from.plusSeconds(1800))); 1 -> emptyList(); else -> listOf(run(c.at.minusSeconds(1), c.at.plusSeconds(1))) },
                    emptyList(), false, HealthMetricRange(start, start.plusSeconds(3600)), HealthMetricPeriod.HOUR, true,
                    {}, {}, {}, {}, {}, initialInspectedId = chosen) {}
            }
        } }
        compose.waitUntil(20000) { compose.onAllNodesWithTag("health-context-Course").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("health-context-Course").performClick()
        compose.onNodeWithTag("health-context-Course").assertIsSelected()
        compose.onNodeWithTag("fixture-next-window").performScrollTo().performClick()
        compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("health-context-Course").assertDoesNotExist()
        assertTrue(compose.onAllNodesWithText("74").fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithTag("fixture-next-window").performScrollTo().performClick()
        compose.waitUntil(20000) { compose.onAllNodesWithTag("health-context-Course").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("health-context-Course").performClick()
        compose.onNodeWithTag("health-context-Course").assertIsSelected()
        compose.onNodeWithTag("fixture-open-extreme").performScrollTo().performClick()
        compose.waitUntil(20000) { compose.onAllNodesWithTag("health-point-evidence").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("health-context-Tout").assertIsSelected()
        compose.onNodeWithTag("health-metric-chart-inspected").assertTextContains("84 bpm", substring = true)
        compose.onNode(hasText(maximum.at.atZone(zone).format(healthExactDate)) and hasAnyAncestor(hasTestTag("health-point-evidence"))).assertExists()
    }

    @Test fun calculatedMeansUseReadablePrecisionWhileOriginalObservationValuesRemainExact() {
        assertEquals("≈ 86,67", healthCalculatedMetricValue(java.math.BigDecimal("86.666667"), "bpm"))
        assertEquals("72", healthCalculatedMetricValue(java.math.BigDecimal("72.000000"), "bpm"))
        assertEquals("120", healthMetricValue(java.math.BigDecimal("120"), "bpm"))
        assertEquals("120,123456789", healthMetricValue(java.math.BigDecimal("120.123456789"), "bpm"))
    }
}
