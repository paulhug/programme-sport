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

    @Test fun calculatedMeansUseReadablePrecisionWhileOriginalObservationValuesRemainExact() {
        assertEquals("≈ 86,67", healthCalculatedMetricValue(java.math.BigDecimal("86.666667"), "bpm"))
        assertEquals("72", healthCalculatedMetricValue(java.math.BigDecimal("72.000000"), "bpm"))
        assertEquals("120", healthMetricValue(java.math.BigDecimal("120"), "bpm"))
        assertEquals("120,123456789", healthMetricValue(java.math.BigDecimal("120.123456789"), "bpm"))
    }
}
