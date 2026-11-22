package com.programmesport.adaptive

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import com.programmesport.*
import java.time.*
import java.util.TimeZone
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[36],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class OutdoorCivilDateJourneyTest {
    @get:Rule val compose=createAndroidComposeRule<MainActivity>()
    private lateinit var previous:TimeZone
    @Before fun travel() {previous=TimeZone.getDefault();TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))}
    @After fun reset() {TimeZone.setDefault(previous)}
    private val a=Activity("outdoor-synthetic-zone","walk",Instant.parse("2026-10-19T21:30:00Z").toEpochMilli(),"Europe/Paris",
        sources=listOf(Source(Origin.MEASURED,"Outdoor GPS","outdoor:synthetic-zone",0)))
    @Test fun actualJournalAndActivitySheetKeepDepartureDateAfterTravel() {
        val vm=ViewModelProvider(compose.activity)[AppModel::class.java]
        val e=Entry("event-zone",a.id,"activity",a.at,a.at,a.zone,Codec.json.encodeToString(Activity.serializer(),a))
        compose.activity.setContent {MaterialTheme {Surface {HistoryScreen(Snapshot(listOf(e),true),vm,{},{},{})}}}
        compose.onNodeWithTag("activity-history-time-${a.id}", useUnmergedTree = true).performScrollTo().assertTextContains("19 oct. 2026 · 23:30",substring=true)
        compose.onNodeWithTag("activity-history-detail-${a.id}").performScrollTo().performClick()
        compose.onNodeWithTag("activity-sheet-date").assertTextContains("19 oct., 23:30",substring=true)
            .assertTextContains("heure de Paris",substring=true)
    }
    @Test fun actualCalendarAndItsActivitySheetUseSameDepartureDay() {
        val day=LocalDate.of(2026,10,19)
        compose.activity.setContent {MaterialTheme {Column(Modifier.verticalScroll(rememberScrollState())) {ProductActivityCalendar(listOf(a),day,day)}}}
        compose.onNodeWithTag("calendar-exact-day").performScrollTo().assertTextContains("1 activité",substring=true)
        compose.onNodeWithTag("calendar-day-details").performScrollTo().performClick()
        compose.onNodeWithTag("calendar-activity-time-${a.id}",useUnmergedTree=true).assertTextContains("19 oct. 2026 · 23:30",substring=true)
        compose.onNodeWithTag("calendar-activity-${a.id}").performClick()
        compose.onNodeWithTag("activity-sheet-date").assertTextContains("19 oct., 23:30",substring=true)
            .assertTextContains("heure de Paris",substring=true)
    }
}
