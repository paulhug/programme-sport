package com.programmesport.adaptive

import android.content.Context
import android.database.Cursor
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.HealthDataStore
import com.programmesport.healtharchive.HealthMetricExplorer
import com.programmesport.experience.health.SeriesKey
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthHistoryFailureJourneyTest {
    @get:Rule val compose = createComposeRule()
    @Test fun aRealClosedDatabaseIsAReadFailureWithRetryAndNeverAnInventedArchiveChange() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(SupportSQLiteOpenHelper.Configuration.builder(context)
            .callback(object : SupportSQLiteOpenHelper.Callback(HealthDataStore.SCHEMA_VERSION) {
                override fun onConfigure(db: SupportSQLiteDatabase) = HealthDataStore.configureDatabase(db)
                override fun onCreate(db: SupportSQLiteDatabase) = HealthDataStore.createSchema(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, old: Int, next: Int) = Unit
            }).build())
        val store = HealthDataStore(helper.writableDatabase)
        helper.close()
        val day = LocalDate.parse("2026-10-19")
        compose.setContent { MaterialTheme { HealthHistoryHost2027(store, SeriesKey("weight", "kg", "SYNTHETIC"),
            day to day, ZoneId.of("UTC"), day, 0, { _, _ -> }, {}) } }
        val message = "Lecture impossible : l'archive locale n'a pas pu être lue. Rien n'a été effacé."
        compose.awaitOrDump("panne de lecture réelle") { compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(message).assertExists()
        compose.onNodeWithTag("health-history-retry").performScrollTo().performClick()
        compose.awaitOrDump("panne relue sans faux motif") { compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(compose.onAllNodesWithText("l'archive a changé", substring = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    @Config(qualifiers = "fr-rFR-w411dp-h1000dp")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun receivedMeasurementsRemainSelectableWhileTheirImportProvenanceIsStillReading() {
        HealthFactDatabase().use { db ->
            val first = HealthFactFixture.record(type = "WeightRecord", v = 70)
            val second = HealthFactFixture.record(id = "b", type = "WeightRecord", v = 71,
                a = HealthFactFixture.t.plusSeconds(86400), b = HealthFactFixture.t.plusSeconds(90000))
            HealthFactFixture.put(db.data, listOf(first, second))
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val slowMetadata = object : SupportSQLiteDatabase by db.db {
                override fun query(query: SupportSQLiteQuery): Cursor {
                    if ("SELECT r.id,p.runId,p.task,r.recordKey" in query.sql) {
                        entered.countDown()
                        check(release.await(30, TimeUnit.SECONDS)) { "SYNTHETIC_PROVENANCE_WAIT_EXPIRED" }
                    }
                    return db.db.query(query)
                }
            }
            val store = HealthDataStore(slowMetadata)
            val from = LocalDate.parse("2026-10-09")
            val through = from.plusDays(1)
            val pending = "Provenance en cours de vérification"
            try {
                compose.setContent { MaterialTheme { HealthHistoryHost2027(store,
                    SeriesKey("weight", "kg", HealthMetricExplorer.sourceKey(first)), from to through,
                    ZoneId.of("UTC"), through.plusDays(1), 0, { _, _ -> }, {}) } }
                compose.awaitOrDump("lecture secondaire suspendue", 10000) { entered.count == 0L }
                compose.onNodeWithTag("health-history-chart").performScrollTo().assertIsDisplayed()
                compose.onNodeWithTag("health-history-reading-evidence").assertTextContains(pending, substring = true)
                // La base est occupée par readingScopes : sélectionner un fait déjà reçu reste une action locale.
                compose.onNodeWithTag("health-history-chart").performTouchInput { click(percentOffset(.25f, .5f)) }
                compose.mainClock.advanceTimeBy(400)
                compose.onNode(hasAnyAncestor(hasTestTag("health-history-detail")) and hasText("9 octobre", substring = true)).assertExists()
                compose.onNodeWithTag("health-history-open").assertExists()
                assertEquals("la provenance n'est pas encore libérée", 1L, release.count)
            } finally {
                release.countDown()
            }
            compose.awaitOrDump("provenance secondaire terminée", 10000) {
                compose.onAllNodesWithText(pending, substring = true).fetchSemanticsNodes().isEmpty()
            }
            compose.onNode(hasAnyAncestor(hasTestTag("health-history-detail")) and hasText("9 octobre", substring = true)).assertExists()
        }
    }
}
