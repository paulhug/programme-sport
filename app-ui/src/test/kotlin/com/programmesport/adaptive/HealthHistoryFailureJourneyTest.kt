package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.sqlite.db.*
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.programmesport.healtharchive.HealthDataStore
import com.programmesport.experience.health.SeriesKey
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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
}
