package com.programmesport.adaptive

import android.os.Looper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.programmesport.HealthBrowseWindow
import com.programmesport.healtharchive.*
import java.time.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual UI/read helper and domain analyzer; source-work counters are synthetic, never
 * archive truncation, hardware latency or a replacement for a real provider test. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class HealthPeriodAnalysisReadJourneyTest {
    @get:Rule val compose=createComposeRule()
    private val zone=ZoneId.of("Europe/Paris")
    private val range=HealthBrowseWindow("2026-10-25",28).range(zone)
    private val from=range.first.atZone(zone).toString()
    private val until=range.second.atZone(zone).toString()
    @Test fun actualEntryZonedBoundsReachTheDomainAnalysisInsteadOfFailingLocalDateParse() {
        val expected=EpisodeEvidenceQuery.analyze(emptyList(),range.first,range.second)
        compose.setContent {MaterialTheme {Page("SYNTHETIC archive","Local analysis") {
            HealthPeriodAnalysis(emptyList(),from,until)
        }}}
        compose.onNodeWithText("Observations et tendances de la période").performScrollTo().performClick()
        compose.awaitOrDump("Actual zoned source window analyzed",30_000) {
            compose.onAllNodesWithText("${expected.observations} observation(s) utilisable(s)",substring=true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onAllNodesWithText("Analyse indisponible",substring=true).assertCountEquals(0)
    }
    private class Episodes:AbstractList<HealthEpisode>() {
        val comparisons=AtomicInteger();val visits=AtomicInteger()
        private val value=HealthEpisode("SYNTHETIC-event",HealthEpisodeKind.UNASSIGNED,"SYNTHETIC day",
            Instant.EPOCH,Instant.EPOCH.plusSeconds(1),ContextConfidence.UNKNOWN,emptyList(),emptyList(),emptyList(),"SYNTHETIC")
        override val size=10_000 // Existing overview bound, not all525653 archived raw records.
        override fun get(index:Int):HealthEpisode {require(index in 0 until size);visits.incrementAndGet();return value}
        override fun equals(other:Any?):Boolean {comparisons.incrementAndGet();return super.equals(other)}
        override fun hashCode():Int=super.hashCode()
        fun clear() {comparisons.set(0);visits.set(0)}
    }
    private fun replacement(oldFails:Boolean) {
        val first=Episodes();val next=Episodes()
        // Counterfactual actual List.equals used by former Compose keys, on this SAME fixture.
        assertTrue(first==next);assertEquals(10_000,first.visits.get());assertEquals(10_000,next.visits.get())
        first.clear();next.clear()
        var episodes by mutableStateOf<List<HealthEpisode>>(first,referentialEqualityPolicy())
        var end by mutableStateOf(until)
        val oldEntered=CountDownLatch(1);val oldRelease=CountDownLatch(1)
        val newEntered=CountDownLatch(1);val newRelease=CountDownLatch(1)
        val analyzer:(List<HealthEpisode>,Instant,Instant)->HealthEvidenceReport={source,a,b->
            assertNotSame(Looper.getMainLooper(),Looper.myLooper())
            if(source===first) {
                oldEntered.countDown();check(oldRelease.await(30,TimeUnit.SECONDS))
                if(oldFails)error("SYNTHETIC_PRIVATE_OLD_FAILURE")
            } else {assertSame(next,source);newEntered.countDown();check(newRelease.await(30,TimeUnit.SECONDS))}
            HealthEvidenceReport(emptyList(),emptyList(),if(source===first)1 else 2,a,b)
        }
        try {
            compose.setContent {MaterialTheme {
                val read=rememberHealthPeriodAnalysisRead(episodes,from,end,true,zone,analyzer)
                Text(read.value?.let {"SYNTHETIC current ${it.observations}"} ?: read.error ?: "SYNTHETIC pending")
            }}
            compose.awaitOrDump("First Default analysis held",30_000) {oldEntered.count==0L}
            val newUntil=range.second.plusSeconds(3600)
            compose.runOnIdle {episodes=next;end=newUntil.toString()}
            compose.awaitOrDump("Current source owns a pending slot before old completion",30_000) {newEntered.count==0L}
            compose.onNodeWithText("SYNTHETIC pending").assertExists()
            oldRelease.countDown();compose.waitForIdle()
            compose.onNodeWithText("SYNTHETIC current 1").assertDoesNotExist()
            compose.onAllNodesWithText("SYNTHETIC_PRIVATE_OLD_FAILURE",substring=true).assertCountEquals(0)
            compose.onNodeWithText("SYNTHETIC pending").assertExists()
            assertEquals(0,first.comparisons.get());assertEquals(0,next.comparisons.get())
            assertEquals(0,first.visits.get());assertEquals(0,next.visits.get())
            newRelease.countDown()
            compose.awaitOrDump("Current report published",30_000) {
                compose.onAllNodesWithText("SYNTHETIC current 2").fetchSemanticsNodes().isNotEmpty()
            }
        } finally {oldRelease.countDown();newRelease.countDown()}
    }
    @Test fun sourceAndWindowReplacementNeverDeepCompareEpisodeGraphsOrPublishALateReport() {replacement(false)}
    @Test fun retiredNonCooperativeFailureCannotReplaceCurrentPendingStatus() {replacement(true)}
    @Test fun closedDetailsDoNotAnalyzeOrEnumerateTheLargeOverview() {
        val source=Episodes();val calls=AtomicInteger()
        val analyzer:(List<HealthEpisode>,Instant,Instant)->HealthEvidenceReport={_,a,b->
            calls.incrementAndGet();HealthEvidenceReport(emptyList(),emptyList(),0,a,b)
        }
        compose.setContent {
            val read=rememberHealthPeriodAnalysisRead(source,from,until,false,zone,analyzer)
            Text(if(read.value==null)"SYNTHETIC closed" else "Unexpected")
        }
        compose.waitForIdle();assertEquals(0,calls.get());assertEquals(0,source.visits.get());assertEquals(0,source.comparisons.get())
    }
    @Test fun explicitOffsetsArePreservedAndLegacyCivilDatesStillRespectDst() {
        val explicit=healthPeriodBounds(from,until,ZoneId.of("America/New_York"))
        assertEquals(range,explicit)
        val spring=healthPeriodBounds("2026-03-29","2026-03-30",zone)
        assertEquals(23L,Duration.between(spring.first,spring.second).toHours())
        val autumn=healthPeriodBounds("2026-10-25","2026-10-26",zone)
        assertEquals(25L,Duration.between(autumn.first,autumn.second).toHours())
    }
}
