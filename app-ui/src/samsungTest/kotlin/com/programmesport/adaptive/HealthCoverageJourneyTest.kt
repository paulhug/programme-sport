package com.programmesport.adaptive

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.programmesport.healtharchive.*
import java.time.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class HealthCoverageJourneyTest {
    @get:Rule val compose = createComposeRule()
    private fun selectProducer(tag:String) {
        // The chips have a horizontal scroll parent inside the vertically scrolled page.
        // Bring the row into the viewport first; a horizontal scroll alone cannot do that.
        compose.onNodeWithTag("coverage-producer-options").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
    }
    @Test fun calendarShowsRealSourceDaysAndPreservesMonthChannelAndSelection() {
        val db = SyntheticHealthDatabase()
        val data = db.data
        val month = YearMonth.of(2024, 3)
        val record = EpisodeFixtures.record(1, "ExerciseType").copy(time = MeasureTime("2024-03-12T10:00:00Z"), importedAt = "2026-10-07T00:00:00Z")
        data.confirm(EpisodeFixtures.put(data, listOf(record)).id, true)
        var archive = false
        var sources = false
        val restore = StateRestorationTester(compose)
        try {
            restore.setContent { MaterialTheme { HealthDataCoverageScreen({}, { archive = true }, { sources = true }, data, month) } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("coverage-record-count").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("coverage-days-present").assertTextEquals("1 / 31")
            compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
            compose.onNodeWithTag("coverage-completeness").assertTextEquals("Le bilan ne permet pas de vérifier que la source a transmis toutes ses données.")
            compose.onNodeWithTag("coverage-day-2024-03-12").performScrollTo().performClick()
            compose.onNodeWithTag("coverage-selected-day").performScrollTo().assertExists()
            compose.onNodeWithText("Explorer les enregistrements").performScrollTo().performClick()
            assertTrue(archive)
            compose.onNodeWithTag("coverage-source-HEALTH_CONNECT").performScrollTo().performClick()
            compose.onNodeWithTag("coverage-days-present").assertTextEquals("0 / 31")
            restore.emulateSavedInstanceStateRestore()
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("coverage-days-present").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("coverage-days-present").assertTextEquals("0 / 31")
            compose.onNodeWithTag("coverage-month").assertTextContains("2024", substring = true).assertWidthIsAtLeast(300.dp)
            compose.onNodeWithText("Sources et diagnostic").performScrollTo().performClick()
            assertTrue(sources)
            assertEquals(record, data.current(Instant.parse("2024-03-01T00:00:00Z"), Instant.parse("2024-04-01T00:00:00Z")).records.single().raw)
        } finally { db.helper.close() }
    }

    @Test fun oldPausedImportDoesNotHideANewerReadingOrItsRequestedWindow() = latestReadWithOldPause(confirmLatest = false)

    @Test fun oldPausedImportDoesNotHideANewerConfirmationOrItsRequestedWindow() = latestReadWithOldPause(confirmLatest = true)

    private fun latestReadWithOldPause(confirmLatest: Boolean) {
        val db = SyntheticHealthDatabase()
        val data = db.data
        try {
            // Legacy runs can coexist. The resumption queue deliberately keeps oldest first.
            val oldChoice = SamsungImportChoice("2024-02-01", "2024-02-02", "UTC", listOf("RECORD:HEART_RATE"))
            val old = data.begin(oldChoice.json(), oldChoice.tasks(), Instant.parse("2026-10-05T10:00:00Z"))
            data.pause(old.id)
            val nextChoice = oldChoice.copy(from = "2024-03-01", until = "2024-03-05")
            var next = data.begin(nextChoice.json(), nextChoice.tasks(), Instant.parse("2026-10-07T10:00:00Z"))
            if (confirmLatest) {
                val task = next.tasks.single()
                val cursor = ArchiveCursor("test", next.id, null)
                next = data.append(next.id, task.id, ArchiveBatch(cursor, cursor.copy(page = 1, complete = true), emptyList(), requestContext = task.spec))
                data.confirm(next.id, true)
                next = requireNotNull(data.run(next.id))
            }
            assertEquals(old.id, data.pendingImports(HealthImportSource.SAMSUNG_DIRECT).first().id)
            compose.setContent { MaterialTheme { HealthDataCoverageScreen({}, {}, {}, data, YearMonth.of(2024, 3)) } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("coverage-read-state").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("coverage-read-state").assertTextEquals(if (confirmLatest) "Fenêtre demandée parcourue" else "Lecture en cours")
            compose.onNodeWithTag("coverage-request-window").performScrollTo().assertTextContains("1 mars 2024", substring = true).assertTextContains("5 mars 2024", substring = true)
            if (confirmLatest) {
                compose.onNodeWithTag("coverage-last-confirmed").performScrollTo().assertTextEquals("Dernière lecture confirmée · ${coverageReadTime(next.finishedAt ?: next.startedAt, ZoneId.systemDefault())}")
            } else {
                compose.onNodeWithTag("coverage-latest-attempt").performScrollTo().assertTextEquals("Dernier essai commencé · ${coverageReadTime(next.startedAt, ZoneId.systemDefault())}")
            }
            compose.onNodeWithTag("coverage-other-pending").performScrollTo().assertTextContains("1 autre import en attente conservé", substring = true)
            assertEquals(HealthImportStatus.PAUSED, data.run(old.id)?.status)
            assertTrue(data.pendingImports(HealthImportSource.SAMSUNG_DIRECT).any { it.id == old.id })
            assertEquals(next, data.run(next.id))
        } finally { db.helper.close() }
    }

    /** Two representative renders of the actual screen, with sparse SYNTHETIC sources.
     * This is a phone/large-type UI check, not a claim of Galaxy or private-data validation. */
    @Test
    @Config(sdk = [34], qualifiers = "fr-rFR-w360dp-h800dp", application = TestSportApplication::class)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun coverageCalendarIsReadableWithLargeTypeInLightAndDarkAndEmptyDaysRemainInspectable() {
        val db = SyntheticHealthDatabase()
        val data = db.data
        val month = YearMonth.of(2024, 3)
        val records = listOf(2, 12, 21, 28).map { day ->
            EpisodeFixtures.record(day, if (day == 12) "SleepType" else "ExerciseType")
                .copy(time = MeasureTime("2024-03-${day.toString().padStart(2, '0')}T10:00:00Z"))
        }
        data.confirm(EpisodeFixtures.put(data, records).id, true)
        var dark by mutableStateOf(false)
        fun capture(name: String) {
            val file = File("build/screenshots/v2-coverage-$name-SYNTHETIC.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use { compose.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        try {
            compose.setContent {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                    MaterialTheme(colorScheme = sportColors(dark), typography = SportTypography, shapes = SportShapes) {
                        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
                            HealthDataCoverageScreen({}, {}, {}, data, month)
                        }
                    }
                }
            }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("coverage-calendar").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("coverage-days-present").performScrollTo().assertTextEquals("4 / 31")
            capture("overview-light")
            compose.onNodeWithTag("coverage-calendar").performScrollTo()
            capture("calendar-light")
            compose.onNodeWithTag("coverage-day-2024-03-12").assertWidthIsAtLeast(40.dp).assertHeightIsAtLeast(40.dp)
                .assertContentDescriptionContains("1 enregistrement", substring = true).performClick()
            compose.onNodeWithTag("coverage-day-2024-03-12").assertIsSelected()
            compose.runOnIdle { dark = true }
            compose.waitForIdle()
            capture("calendar-dark")
            compose.onNodeWithTag("coverage-day-2024-03-14").performScrollTo().performClick()
            compose.onNodeWithText("Aucun enregistrement dans cette vue").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("coverage-day-2024-03-14").assertIsSelected()
        } finally { db.helper.close() }
    }

    @Test fun healthConnectProducerFiltersKeepUnknownExplicitAndDoNotMixInSamsungDirect() {
        val db = SyntheticHealthDatabase()
        val data = db.data
        val restore = StateRestorationTester(compose)
        val applications = listOf("com.sec.android.app.shealth", "com.strava", null)
        val records = applications.mapIndexed { index, application ->
            EpisodeFixtures.record(100+index,"HeartRateRecord").copy(key=RecordKey("health_connect","HeartRateRecord","HC-producer-$index"),
                time=MeasureTime("2024-03-${12+index*2}T10:00:00Z"),provenance=EpisodeFixtures.record(index).provenance.copy(application=application))
        } + EpisodeFixtures.record(200).copy(time=MeasureTime("2024-03-12T10:00:00Z"),provenance=EpisodeFixtures.record(200).provenance.copy(application="com.sec.android.app.shealth"))
        val run = EpisodeFixtures.put(data, records);data.confirm(run.id,true)
        val bytes = ArchiveCodec.encode(data.pendingPage(run.id,0))
        try {
            restore.setContent { MaterialTheme { HealthDataCoverageScreen({}, {}, {}, data, YearMonth.of(2024,3)) } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("coverage-record-count").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("coverage-days-present").assertTextEquals("1 / 31")
            compose.onNodeWithTag("coverage-source-HEALTH_CONNECT").performScrollTo().performClick()
            compose.onNodeWithTag("coverage-days-present").assertTextEquals("3 / 31")
            selectProducer("coverage-producer-application:com.sec.android.app.shealth")
            compose.onNodeWithTag("coverage-days-present").performScrollTo().assertTextEquals("1 / 31")
            compose.onNodeWithTag("coverage-record-count").assertTextContains("1 enregistrement",substring=true)
            selectProducer("coverage-producer-application:com.strava")
            compose.onNodeWithTag("coverage-day-2024-03-14").performScrollTo().assertContentDescriptionContains("Strava · 1 enregistrement",substring=true)
            compose.onNodeWithTag("coverage-day-2024-03-12").assertContentDescriptionContains("0 enregistrements",substring=true)
            selectProducer("coverage-producer-unknown")
            compose.onNodeWithTag("coverage-producer-selected").assertTextEquals("Vue filtrée · Application non renseignée")
            compose.onNodeWithTag("coverage-day-2024-03-16").performScrollTo().assertContentDescriptionContains("Application non renseignée · 1 enregistrement",substring=true)
            restore.emulateSavedInstanceStateRestore()
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("coverage-producer-selected").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("coverage-producer-selected").assertTextEquals("Vue filtrée · Application non renseignée")
            compose.onNodeWithTag("coverage-days-present").performScrollTo().assertTextEquals("1 / 31")
            selectProducer("coverage-producer-all")
            compose.onNodeWithTag("coverage-days-present").performScrollTo().assertTextEquals("3 / 31")
            compose.onAllNodesWithText("com.strava",substring=true).assertCountEquals(0)
            compose.onNodeWithTag("coverage-producer-diagnostic-toggle").performScrollTo().performClick()
            compose.onNodeWithTag("coverage-producer-diagnostic-application:com.strava").performScrollTo().assertTextEquals("Strava")
            compose.onNodeWithText("Comment c’est calculé").performScrollTo().performClick()
            compose.onNodeWithTag("coverage-completeness").assertTextEquals("Le bilan ne permet pas de vérifier que la source a transmis toutes ses données.")
            assertArrayEquals(bytes,ArchiveCodec.encode(data.pendingPage(run.id,0)))
            assertEquals(records.associateBy { it.key },data.current(Instant.parse("2024-03-01T00:00:00Z"),Instant.parse("2024-04-01T00:00:00Z")).records.map { it.raw }.associateBy { it.key })
        } finally { db.helper.close() }
    }

    @Test fun unreadableProducerBackfillLeavesTheChannelCalendarAvailableAndDoesNotBecomeUnknownSamsungData() {
        val db = SyntheticHealthDatabase()
        val data = db.data
        try {
            val raw = EpisodeFixtures.record(300,"HeartRateRecord").copy(key=RecordKey("health_connect","HeartRateRecord","HC-unindexed"),
                time=MeasureTime("2024-03-12T10:00:00Z"),provenance=EpisodeFixtures.record(300).provenance.copy(application="com.strava"))
            data.confirm(EpisodeFixtures.put(data,listOf(raw)).id,true)
            db.helper.writableDatabase.execSQL("UPDATE coverage_producers SET rule='SYNTHETIC-OLD-RULE'")
            db.helper.writableDatabase.execSQL("UPDATE chunks SET body=X'00'")
            compose.setContent { MaterialTheme { HealthDataCoverageScreen({}, {}, {}, data, YearMonth.of(2024,3)) } }
            compose.waitUntil(20_000) { compose.onAllNodesWithTag("coverage-record-count").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag("coverage-source-HEALTH_CONNECT").performScrollTo().performClick()
            compose.onNodeWithTag("coverage-producer-incomplete").assertExists()
            compose.onNodeWithText("Réessayer la lecture locale").assertExists()
            compose.onNodeWithTag("coverage-producer-unknown").assertDoesNotExist()
            compose.onNodeWithTag("coverage-days-present").performScrollTo().assertTextEquals("1 / 31")
            compose.onNodeWithTag("coverage-day-2024-03-12").performScrollTo().assertContentDescriptionContains("Health Connect · 1 enregistrement",substring=true)
        } finally { db.helper.close() }
    }

    @Test fun futureCalendarDaysAreNotOfferedAsMissingDataToInspect() {
        val month = YearMonth.of(2024, 3)
        val channel = HealthCoverageChannel(HealthImportSource.SAMSUNG_DIRECT, emptyList(), emptyMap(), 0)
        var selected: LocalDate? = null
        compose.setContent {
            MaterialTheme { HealthCoverageCalendar(month, channel, "Tout", null, month.atDay(15)) { selected = it } }
        }
        compose.onNodeWithTag("coverage-day-2024-03-15").assertIsEnabled().performClick()
        assertEquals(month.atDay(15), selected)
        compose.onNodeWithTag("coverage-day-2024-03-16").assertIsNotEnabled().assertContentDescriptionContains("jour à venir", substring = true)
    }
}
