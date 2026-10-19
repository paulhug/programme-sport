package com.programmesport.adaptive

import android.database.sqlite.SQLiteDiskIOException
import com.programmesport.experience.health.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * L-CL-28 — l'adaptateur de lecture sur le VRAI `HealthDataStore` v2 (base SYNTHÉTIQUE, aucune donnée personnelle) :
 * il ne réécrit pas le registre, ne met pas en pause un import en attente, et rend des plages disjointes telles que
 * `confirmBackfillRead` les a confirmées. Puis la classification des lectures d'historique (CV-SANTE-11).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class HealthChannelFactsHostTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val nine = Instant.parse("2026-10-19T07:00:00Z")
    private val today = LocalDate.parse("2026-10-19")
    private val horizon = LocalDate.parse("2024-01-01")
    private val selection = "Europe/Paris|WeightRecord"

    private fun choose(data: HealthDataStore, from: LocalDate = horizon) = data.setting("hc_auto_choice", buildJsonObject {
        put("from", from.toString()); put("until", today.plusDays(1).toString()); put("zone", zone.id)
        put("types", buildJsonArray { add("WeightRecord") }); put("automatic", true)
    }.toString())

    /** Une lecture Health Connect SYNTHÉTIQUE d'une période, complète ou non, confirmée ou laissée en attente. */
    private fun read(data: HealthDataStore, from: LocalDate, until: LocalDate, automatic: Boolean = false, complete: Boolean = true, confirm: Boolean = true): HealthImportRun {
        val choice = buildJsonObject {
            put("from", from.toString()); put("until", until.toString()); put("zone", zone.id)
            put("types", buildJsonArray { add("WeightRecord") }); put("automatic", automatic)
        }
        val request = buildJsonObject { put("hcChoice", choice); put("hcExpected", buildJsonObject {}); if (automatic) put("backfillSlice", true) }
        val spec = buildJsonObject { put("channel", "health_connect"); put("type", "WeightRecord"); put("mode", "snapshot")
            put("from", from.atStartOfDay(zone).toInstant().toString()); put("until", until.atStartOfDay(zone).toInstant().toString()) }
        val run = data.begin(request, listOf(HealthImportTask("window", spec)), nine, HealthImportSource.HEALTH_CONNECT)
        val before = ArchiveCursor("SYNTHETIC", run.id, null)
        data.append(run.id, "window", ArchiveBatch(before, before.copy(page = 1, complete = complete, token = if (complete) null else "SYNTHETIC-NEXT"), emptyList(), requestContext = spec))
        if (complete && confirm) data.confirm(run.id, true) else if (!complete) data.pause(run.id)
        return data.run(run.id)!!
    }

    private fun settings(d: HealthDataStore) = listOf("hc_auto_backfill", "hc_auto_backfill_selection", "hc_auto_choice", "hc_auto_last").associateWith { d.setting(it) }

    @Test fun twoSeparateConfirmedPeriodsStaySeparateAndTheAdapterWritesNothing() = runBlocking {
        HealthFactDatabase().use { f ->
            choose(f.data)
            val old = read(f.data, LocalDate.parse("2024-01-01"), LocalDate.parse("2024-01-29"))
            assertTrue(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT, old, old.from(), old.until(), selection, zone, automaticSlice = false))
            val recent = read(f.data, today.minusDays(2), today.plusDays(1))
            assertTrue(f.data.confirmBackfillRead(BackfillChannel.HEALTH_CONNECT, recent, recent.from(), recent.until(), selection, zone, automaticSlice = false))
            val before = settings(f.data)
            val facts = f.data.channelFacts(BackfillChannel.HEALTH_CONNECT, ChannelAccess.GRANTED, history = HistoryAccess2027.GRANTED, now = nine.plusSeconds(600))
            assertEquals("lecture seule : aucun réglage du registre n'a changé", before, settings(f.data))
            val scene = HealthChannels.scene(facts)
            assertEquals(listOf(SpanKind.COVERED, SpanKind.UNREAD, SpanKind.COVERED), scene.spans.map { it.kind })
            assertEquals("Lu et conservé du 1 janvier au 28 janvier 2024", scene.spans[0].textFr)
            assertEquals(LocalDate.parse("2024-01-29"), scene.spans[1].from)
            assertEquals(HealthChannels.MANUAL_KEPT_FR, scene.facts.single { it.key == "kept" }.valueFr)
            assertEquals("pas « à jour » : une période reste à relire", ChannelState.KEPT, scene.state)
            assertEquals(SourceCoverage(BackfillChannel.HEALTH_CONNECT, listOf(LocalDate.parse("2024-01-01") to LocalDate.parse("2024-01-28"),
                today.minusDays(2) to today.minusDays(1)), null), facts.sourceCoverage())
        }
    }

    @Test fun aPausedReadStaysPausedAndIsSaidInterruptedNotKept() = runBlocking {
        HealthFactDatabase().use { f ->
            choose(f.data)
            val paused = read(f.data, today.minusDays(2), today.plusDays(1), complete = false)
            val facts = f.data.channelFacts(BackfillChannel.HEALTH_CONNECT, ChannelAccess.GRANTED, history = HistoryAccess2027.GRANTED, now = nine)
            assertEquals(HealthImportStatus.PAUSED, f.data.run(paused.id)!!.status)
            val scene = HealthChannels.scene(facts)
            assertEquals(ChannelState.INTERRUPTED, scene.state)
            assertEquals("rien de conservé par cette lecture", scene.facts.single { it.key == "kept" }.valueFr)
            assertFalse(scene.spans.any { it.kind == SpanKind.COVERED })
        }
    }

    @Test fun withoutASelectionNoCoverageIsClaimed() = runBlocking {
        HealthFactDatabase().use { f ->
            val facts = f.data.channelFacts(BackfillChannel.HEALTH_CONNECT, now = nine)
            assertNull(facts.plan); assertNull(facts.sourceCoverage())
            val scene = HealthChannels.scene(facts)
            assertEquals(ChannelState.NOT_CONNECTED, scene.state)
            assertTrue(scene.spans.isEmpty())
        }
    }

    @Test fun aHistoryReadErrorIsFailedAViewLimitTooDenseAndCriticalErrorsAreNeverSwallowed() {
        assertSame(HistoryRead.Failed, historyReadFailure(SQLiteDiskIOException("SYNTHETIC")))
        assertSame(HistoryRead.Failed, historyReadFailure(IllegalStateException("HEALTH_LOCAL_OPEN")))
        assertSame(HistoryRead.TooDense, historyReadFailure(IllegalStateException("HEALTH_VIEW_LIMIT")))
        assertThrows(CancellationException::class.java) { historyReadFailure(CancellationException("quitté")) }
        assertThrows(OutOfMemoryError::class.java) { historyReadFailure(OutOfMemoryError("SYNTHETIC")) }
    }

    private fun HealthImportRun.choice() = (request["hcChoice"] as JsonObject)
    private fun HealthImportRun.from() = LocalDate.parse(choice()["from"]!!.jsonPrimitive.content)
    private fun HealthImportRun.until() = LocalDate.parse(choice()["until"]!!.jsonPrimitive.content)
}
