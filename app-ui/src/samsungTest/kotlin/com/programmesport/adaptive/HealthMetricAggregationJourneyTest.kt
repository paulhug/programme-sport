package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.programmesport.healtharchive.*
import java.io.File
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HealthMetricAggregationJourneyTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.systemDefault()
    private fun q(number: Number, unit: String) = buildJsonObject { put("value", number); put("unit", unit) }
    private fun record(id: Int, day: LocalDate, vararg values: Int, secondsOffset: Long = 0): RawHealthRecord {
        val from = day.atTime(10, 0).atZone(zone).toInstant()
        return EpisodeFixtures.record(id, "HeartRateRecord", buildJsonObject {
            putJsonArray("samples") { values.forEachIndexed { index, value -> add(buildJsonObject {
                put("time", from.plusSeconds(secondsOffset + index * 60L).plusNanos(123456789).toString()); put("beatsPerMinute", q(value, "bpm"))
            }) } }
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(1800).toString()))
    }
    private fun capture(name: String) {
        val file = File("build/screenshots/v2-$name-SYNTHETIC.png"); file.parentFile!!.mkdirs()
        file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test fun streamingDaysKeepWeightedMeanMissingDaySourceIsolationAndCorrections() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val today = LocalDate.now(zone); val first = today.minusDays(2)
        val a = record(1, first, 80, 120); val c = record(2, today, 60)
        val other = record(3, first, 200).copy(provenance = a.provenance.copy(deviceId = "OTHER-WATCH"))
        data.confirm(EpisodeFixtures.put(data, listOf(a, c, other)).id, true)
        try {
            val range = HealthMetricRange(first.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant())
            val key = HealthMetricExplorer.sourceKey(a)
            val read = readHealthMetricAggregation(data, "heart_rate", "bpm", key, range, zone)
            assertFalse(read.limited); assertEquals(listOf(first, today), read.days.map { it.day })
            val stats = HealthMetricAggregates.statistics(read.days)!!
            assertEquals(3L, stats.observations); assertEquals(BigDecimal("86.666667"), stats.mean)
            assertEquals(BigDecimal(120), stats.maximum.value); assertEquals(BigDecimal(60), stats.minimum.value)
            assertEquals(123456789, stats.minimum.at.nano)
            val original = data.current(Instant.parse(a.time.start), Instant.parse(a.time.end!!)).records.first { it.raw.key == a.key }
            data.correct(HealthCorrection.exclude(HealthEpisodes.points(original).last()))
            val corrected = readHealthMetricAggregation(data, "heart_rate", "bpm", key, range, zone)
            assertEquals(2L, HealthMetricAggregates.statistics(corrected.days)!!.observations)
            assertEquals(BigDecimal("70.000000"), HealthMetricAggregates.statistics(corrected.days)!!.mean)
            assertEquals(setOf(a, c, other), data.current(range.from, range.until).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }
    @Test fun denseDayRechunksByActualHoursWithoutCountingHeadersOrDroppingPoints() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val day = LocalDate.now(zone); val from = day.atStartOfDay(zone).toInstant()
        val raw = EpisodeFixtures.record(4, "HeartRateType", buildJsonObject {
            put("HEART_RATE", q(999, "bpm"))
            putJsonArray("SERIES_DATA") { repeat(9000) { index -> add(buildJsonObject {
                put("time", from.plusSeconds(index.toLong()).toString()); put("heartRate", q(65 + index % 10, "bpm"))
            }) } }
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(9000).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            val read = readHealthMetricAggregation(data, "heart_rate", "bpm", HealthMetricExplorer.sourceKey(raw), HealthMetricPeriod.DAY.range(day, zone), zone)
            assertFalse(read.limited)
            val statistics = HealthMetricAggregates.statistics(read.days)!!
            assertEquals(9000L, statistics.observations); assertEquals(BigDecimal("69.500000"), statistics.mean)
            assertEquals(BigDecimal(74), statistics.maximum.value)
            assertEquals(raw, data.current(from, from.plusSeconds(9000)).records.single().raw)
        } finally { database.helper.close() }
    }
    @Test fun calendarMonthShowsCalculatedDaysAndOpensAnOriginalDay() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val today = LocalDate.now(zone); val first = today.minusDays(2)
        val originals = listOf(record(5, first, 80, 120), record(6, today, 60))
        data.confirm(EpisodeFixtures.put(data, originals).id, true)
        try {
            compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                HealthHomeScreen({}, {}, { _, _ -> }, data)
            } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Fréquence cardiaque").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Fréquence cardiaque").performScrollTo().performClick()
            compose.onNodeWithTag("period-MONTH").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-daily-chart").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("3 mesures · 2 jours représentés").assertExists()
            compose.onNode(hasText("≈ 86,67") and hasAnyAncestor(hasTestTag("health-metric-aggregate-summary"))).assertExists()
            compose.onNodeWithText("120").assertExists()
            compose.onNodeWithTag("health-metric-aggregate-summary").performScrollTo()
            capture("heart-rate-month-summary")
            compose.onNodeWithTag("health-metric-daily-chart").performScrollTo()
            capture("heart-rate-month-observed-days")
            compose.onNodeWithTag("health-metric-daily-chart").performTouchInput { click(Offset(9f, center.y)) }
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("period-DAY").assertIsSelected()
            compose.onNodeWithText("2 observations", substring = true).assertExists()
            assertEquals(originals.toSet(), data.current(first.atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }
    @Test fun suppliedSamsungEnergyAndSkinExtremaRemainDrillableWithAReceivedSkinSeries() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val from = LocalDate.now(zone).atTime(10, 0).atZone(zone).toInstant()
        val energy = EpisodeFixtures.record(7, "EnergyScoreType", buildJsonObject { put("ENERGY_SCORE", q(82, "score Samsung 0..100")) }).copy(time = MeasureTime(from.toString()))
        val skin = EpisodeFixtures.record(8, "SkinTemperatureType", buildJsonObject {
            put("SKIN_TEMPERATURE", q(34.2, "degC")); put("MIN_SKIN_TEMPERATURE", q(33.8, "degC")); put("MAX_SKIN_TEMPERATURE", q(34.6, "degC"))
            putJsonArray("SERIES_DATA") { add(buildJsonObject {
                put("time", from.plusSeconds(600).toString()); put("skinTemperature", q(34.4, "degC"))
            }) }
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(1800).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(energy, skin)).id, true)
        try {
            compose.setContent { MaterialTheme { HealthHomeScreen({}, {}, { _, _ -> }, data) } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Score d’énergie Samsung").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Score d’énergie Samsung").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Source de la dernière observation").performScrollTo().assertExists()
            compose.onNodeWithText("Retour à Santé").performScrollTo().performClick()
            compose.onNodeWithText("Température cutanée minimale · source").performScrollTo().performClick()
            compose.onNodeWithText("Retour à Santé").performScrollTo()
            compose.onNodeWithTag("period-DAY").performScrollTo().performClick()
            compose.onNodeWithTag("period-DAY").assertIsSelected()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            assertTrue(compose.onAllNodesWithText("33,8").fetchSemanticsNodes().isNotEmpty())
            compose.onNodeWithText("Retour à Santé").performScrollTo().performClick()
            compose.onNodeWithText("Température cutanée").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            assertTrue(compose.onAllNodesWithText("34,4").fetchSemanticsNodes().isNotEmpty())
            assertEquals(setOf(energy, skin), data.current(from, from.plusSeconds(1800)).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }
    @Test fun unknownSkinSeriesUnitDoesNotBecomeZeroOrOverrideItsDeclaredSourceHeader() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val from = LocalDate.now(zone).atTime(10, 0).atZone(zone).toInstant()
        val raw = EpisodeFixtures.record(9, "SkinTemperatureType", buildJsonObject {
            put("SKIN_TEMPERATURE", q(34.2, "degC"))
            putJsonArray("SERIES_DATA") { add(buildJsonObject { put("time", from.plusSeconds(60).toString()); put("skinTemperature", q(0, "UNVERIFIED_SOURCE_UNIT")) }) }
        }).copy(time = MeasureTime(from.toString(), from.plusSeconds(1800).toString()))
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            val range = HealthMetricRange(from, from.plusSeconds(1800))
            assertTrue(readHealthMetricWindow(data, range, zone).values.isEmpty())
            val supplied = readHealthMetricWindow(data, range, zone, includeSourceSummaries = true).values.single()
            assertEquals(BigDecimal("34.2"), supplied.value); assertEquals("fields.SKIN_TEMPERATURE", supplied.path)
            assertTrue(HealthMetricExplorer.catalog(raw).isEmpty())
        } finally { database.helper.close() }
    }

    @Test fun healthConnectSleepWindowsHaveThreeMonthHistoryWithoutInventingActualSleepDuration() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val today = LocalDate.now(zone)
        val originals = listOf(1L, 40L).mapIndexed { index, offset ->
            val from = today.minusDays(offset).atTime(23, 0).atZone(zone).toInstant()
            EpisodeFixtures.record(20 + index, "SleepSessionRecord", buildJsonObject {
                putJsonArray("stages") { add(buildJsonObject {
                    put("startTime", from.toString()); put("endTime", from.plusSeconds(3600).toString()); put("stage", 4)
                }) }
            }).let { it.copy(key = it.key.copy(provider = "health_connect"),
                time = MeasureTime(from.toString(), from.plusSeconds((if (index == 0) 8 else 7) * 3600L).toString())) }
        }
        data.confirm(EpisodeFixtures.put(data, originals).id, true)
        try {
            compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                HealthHomeScreen({}, {}, { _, _ -> }, data)
            } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Fenêtre de sommeil · calcul").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Fenêtre de sommeil · calcul").performScrollTo().performClick()
            compose.onNodeWithTag("period-QUARTER").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithText("2 observations", substring = true).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Les réveils sont inclus", substring = true).assertExists()
            compose.onNodeWithText("Durée de sommeil fournie").assertDoesNotExist()
            compose.onNodeWithTag("health-metric-chart").performScrollTo()
            capture("sleep-health-connect-window")
            assertEquals(originals.toSet(), data.current(today.minusDays(50).atStartOfDay(zone).toInstant(), today.plusDays(1).atStartOfDay(zone).toInstant()).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }

    @Test fun openingAnAggregateExtremeIncludesThePointAfterAFifteenMinutePreference() {
        val database = SyntheticHealthDatabase(); val data = database.data
        val day = LocalDate.now(zone)
        val raw = record(30, day, 80, 120, secondsOffset = 1200)
        data.confirm(EpisodeFixtures.put(data, listOf(raw)).id, true)
        try {
            compose.setContent { MaterialTheme { HealthHomeScreen({}, {}, { _, _ -> }, data) } }
            compose.waitUntil(20000) { compose.onAllNodesWithText("Fréquence cardiaque").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Fréquence cardiaque").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-chart").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Retour à Santé").performScrollTo()
            compose.onNodeWithText("15 min").performScrollTo().performClick()
            compose.onNodeWithText("15 min").assertIsSelected()
            compose.onNodeWithText("Retour à Santé").performScrollTo()
            compose.onNodeWithTag("period-MONTH").performScrollTo().performClick()
            compose.onNodeWithTag("period-MONTH").assertIsSelected()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-metric-daily-chart").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Maximum observé").performScrollTo().performClick()
            compose.waitUntil(20000) { compose.onAllNodesWithTag("health-point-evidence").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("period-HOUR").assertIsSelected()
            compose.onNodeWithText("1 h").assertIsSelected()
            compose.onNodeWithTag("health-metric-chart-inspected").assertTextContains("120 bpm", substring = true)
            assertEquals(raw, data.current(Instant.parse(raw.time.start), Instant.parse(raw.time.end!!)).records.single().raw)
        } finally { database.helper.close() }
    }

    @Test fun excludedOriginalAliasesCannotReappearInLongSourceStatistics() = runBlocking {
        val database = SyntheticHealthDatabase(); val data = database.data
        val day = LocalDate.now(zone); val from = day.atTime(10, 0).atZone(zone).toInstant()
        val cases = listOf(
            Triple("OxygenSaturationRecord", "percentage", "oxygen" to "%"),
            Triple("BodyTemperatureRecord", "temperature", "temperature" to "degC"),
            Triple("RespiratoryRateRecord", "rate", "respiration" to "breaths/min"),
        )
        val raws = cases.mapIndexed { index, (type, field, identity) ->
            EpisodeFixtures.record(40 + index, type, buildJsonObject { put(field, q(if (index == 0) 98 else if (index == 1) 36 else 18, identity.second)) })
                .copy(time = MeasureTime(from.toString()))
        }
        data.confirm(EpisodeFixtures.put(data, raws).id, true)
        try {
            val range = HealthMetricRange(day.minusDays(2).atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant())
            raws.forEachIndexed { index, raw ->
                val identity = cases[index].third
                assertEquals(1L, HealthMetricAggregates.statistics(readHealthMetricAggregation(data, identity.first, identity.second,
                    HealthMetricExplorer.sourceKey(raw), range, zone).days)!!.observations)
            }
            data.current(from, from.plusSeconds(1)).records.forEach { original ->
                data.correct(HealthCorrection.exclude(HealthEpisodes.points(original).single()))
            }
            raws.forEachIndexed { index, raw ->
                val identity = cases[index].third
                val corrected = readHealthMetricAggregation(data, identity.first, identity.second, HealthMetricExplorer.sourceKey(raw), range, zone)
                assertFalse(corrected.limited); assertTrue(corrected.days.isEmpty())
            }
            assertEquals(raws.toSet(), data.current(range.from, range.until).records.map { it.raw }.toSet())
        } finally { database.helper.close() }
    }
}
