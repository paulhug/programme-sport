package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.experience.progress.ProgressPeriod
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** PR283 reception counterexamples only. Synthetic local archive; no real Health data or network. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class ProgressLongitudinalReceptionTest {
    @get:Rule val compose = createComposeRule()
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val now = System.currentTimeMillis()

    private fun open() = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration
        .builder(ApplicationProvider.getApplicationContext()).name(ShortFixtureDatabaseNames.next(androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()))
        .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
            override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
            override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
            override fun onUpgrade(db: SupportSQLiteDatabase, a: Int, b: Int) = HealthDataStore.upgradeSchema(db, a, b)
        }).build())

    private fun put(data: HealthDataStore, records: List<RawHealthRecord>) = runBlocking {
        val spec = buildJsonObject { put("legacyArchive", "SYNTHETIC") }
        var run = data.begin(spec, listOf(HealthImportTask("synthetic", spec)))
        val pages = records.chunked(200)
        pages.forEachIndexed { index, page ->
            val before = run.tasks.single().cursor ?: ArchiveCursor("synthetic", run.id, null)
            val end = index == pages.lastIndex
            run = data.append(run.id, "synthetic", ArchiveBatch(before, before.copy(page = before.page + 1,
                token = if (end) null else "SYNTHETIC-${index + 1}", complete = end), page, requestContext = spec))
        }
        data.confirm(run.id, true)
    }

    private fun record(id: String, type: String, start: Instant, end: Instant?, fields: JsonObject): RawHealthRecord {
        val producer = if (id.startsWith("dense-")) "dense" else id
        return RawHealthRecord(
        RecordKey("health_connect", type, "SYNTHETIC-reception-$id"), MeasureTime(start.toString(), end?.toString()),
        Provenance("synthetic.reception.$producer", deviceId = "SYNTHETIC-$producer", manufacturer = "SYNTHETIC", model = "SYNTHETIC-$producer",
            clientRecordId = "SYNTHETIC-$id", clientRecordVersion = 1, modifiedAt = "2026-10-01T00:00:00Z", sdkVersion = "SYNTHETIC"),
        "2026-10-02T00:00:00Z", fields)
    }

    private fun quantity(value: String, unit: String) = buildJsonObject { put("value", JsonPrimitive(BigDecimal(value))); put("unit", unit) }
    private fun text(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config
        .getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }.orEmpty()
    private fun shown(value: String) = compose.onAllNodesWithText(value, substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()

    @Test fun aRefusedDenseBodyPeriodMustSayLimitedRatherThanNoMeasuresReceived() {
        val helper = open()
        try {
            val data = HealthDataStore(helper.writableDatabase)
            val at = today.minusDays(1).atTime(8, 0).atZone(zone).toInstant()
            put(data, (1..2001).map { index -> record("dense-$index", "WeightRecord", at, null,
                buildJsonObject { put("weight", quantity("80", "kg")) }) })
            assertTrue("fixture must actually trigger the existing bounded reader", runBlocking {
                readDashboard(data, today.minusDays(89), today, zone).limited
            })
            val journal = listOf(Observation("SYNTHETIC-journal", "weight", 80.0, "kg", now, zone.id,
                Source(Origin.MANUAL, "SYNTHETIC journal", at = now)))
            var measures by mutableStateOf(journal)
            compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { BodyProgress2027(measures, {}, {}, {}, {}, dataOverride = data, now = now) } }
            compose.waitUntil(30_000) { compose.onAllNodesWithTag("body-progress-no-health").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithTag("body-progress-dense").fetchSemanticsNodes().isNotEmpty() }
            assertTrue("Reader refused 2001 real synthetic measures; observed UI=[${compose.onAllNodesWithTag("body-progress-no-health").fetchSemanticsNodes().size} absence nodes]",
                shown("Période trop dense"))
            assertFalse("A refused period is not an empty archive", shown("Mesures Santé : aucune reçue ici"))
            compose.runOnIdle { measures = emptyList() }
            compose.waitForIdle()
            assertTrue(shown("Période trop dense"))
            assertTrue(compose.onAllNodesWithTag("body-progress-empty").fetchSemanticsNodes().isEmpty())
            assertFalse(shown("Mesures Santé : aucune reçue ici"))
        } finally { helper.close() }
    }

    @Test fun selectingAnOlderReceivedNightMustShowItsExactSourceAndProvidedDuration() {
        val helper = open()
        try {
            val data = HealthDataStore(helper.writableDatabase)
            val oldDay = today.minusDays(3)
            fun night(id: String, day: LocalDate, minutes: Int) = record(id, "SleepSessionRecord",
                day.minusDays(1).atTime(23, 0).atZone(zone).toInstant(), day.atTime(7, 0).atZone(zone).toInstant(),
                buildJsonObject { put("title", "SYNTHETIC night"); put("duration", quantity((minutes * 60).toString(), "s")) })
            put(data, listOf(night("old", oldDay, 450), night("latest", today.minusDays(1), 480)))
            val old = runBlocking { HealthReading2027.universe(data, today.minusDays(89), today, zone) }
                .nights.single { it.end.atZone(zone).toLocalDate() == oldDay }
            val source = old.sourcesFr.joinToString(" / ")
            compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { ProgressRestActivity2027(emptyList(), ProgressPeriod.MONTHS3, {}, dataOverride = data, now = now) } }
            compose.waitUntil(15_000) { runCatching { text("progress-rest-nights").contains("2 nuits reçues") }.getOrDefault(false) }
            val date = oldDay.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH))
            compose.onNodeWithTag("progress-rest-calendar").performScrollToIndex(ProgressPeriod.MONTHS3.days!!.toInt() - 1 - 3)
            compose.onNodeWithContentDescription("$date · nuit reçue").performClick()
            compose.waitForIdle()
            assertTrue("Selected $oldDay is a received night but source [$source] is absent", shown(source))
            assertTrue("Selected night must keep its provided duration", shown("durée fournie ${HumanDuration.seconds(450 * 60L)}"))
        } finally { helper.close() }
    }

    @Test fun aSessionWithNoKnownDurationMustNotDisplayZeroRecordedSeconds() {
        val helper = open()
        try {
            val data = HealthDataStore(helper.writableDatabase)
            val activity = Activity("SYNTHETIC-unknown", "run", now - 86_400_000L, zone.id, duration = null,
                distanceM = 5_000.0, sources = listOf(Source(Origin.MANUAL, "SYNTHETIC journal", at = now)))
            compose.setContent { MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) { ProgressRestActivity2027(listOf(activity), ProgressPeriod.WEEKS4, {}, dataOverride = data, now = now) } }
            compose.waitUntil(15_000) { runCatching { text("progress-rest-activity-duration").isNotBlank() }.getOrDefault(false) }
            val duration = text("progress-rest-activity-duration")
            assertTrue(shown("1 activité sans durée renseignée"))
            assertFalse("All durations are unknown; observed UI=[$duration]", duration.contains(HumanDuration.seconds(0L)))
        } finally { helper.close() }
    }
}
