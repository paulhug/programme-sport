package com.programmesport.adaptive

import com.programmesport.healtharchive.*
import com.programmesport.AssistantModelPrivacy
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthSportFactsTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val day = LocalDate.of(2026, 10, 9)
    private val window = HealthFacts.Window.today(day)
    private class Port : HealthSportFacts.Port {
        var inventory = HealthSportFacts.Inventory(emptyMap(), false)
        var totals = emptyList<HealthConnectDailyTotal>()
        var days = emptyMap<LocalDate, HealthMetricRead>()
        var inventoryReads = 0; var observationReads = 0
        var inventoryTypes = emptySet<String>()
        override suspend fun inventory(window: HealthFacts.Window, zone: ZoneId, types: Set<String>): HealthSportFacts.Inventory {
            inventoryReads++; inventoryTypes = types; return inventory
        }
        override suspend fun observations(day: LocalDate, zone: ZoneId, types: Set<String>): HealthMetricRead {
            observationReads++; return days[day] ?: HealthMetricRead(emptyList(), emptyList(), false)
        }
        override suspend fun daily(window: HealthFacts.Window, zone: ZoneId) = totals
    }
    private fun total(type: String, value: Double?, ownDay: LocalDate = day, ownZone: ZoneId = zone,
        at: Instant = ownDay.plusDays(1).atStartOfDay(ownZone).toInstant()) =
        HealthConnectDailyTotal(type, ownDay.toString(), ownZone.id, value, if (type == "DistanceRecord") "m" else if (type == "StepsRecord") "count" else "kcal", at.toString())
    private fun heart(id: String, value: Int, source: String, at: Instant = day.atTime(12, 0).atZone(zone).toInstant(),
        decision: HealthPointDecision = HealthPointDecision.INCLUDED) =
        HealthDashboardValue("heart_rate", "Cardio", "Fréquence cardiaque", BigDecimal(value), "bpm", at, "revision-$id",
            source, "samples.$id", source, RecordKey("health_connect", "HeartRateRecord", id),
            revisionInfo = HealthRevisionInfo(true, true), personalDecision = decision, observationKey = id)

    @Test fun catalogExactlyMatches31RequestedFamiliesAndNeverReenablesNineExcludedDecoders() = runBlocking {
        val expected = HealthConnectArchiveMapping.requested.map { requireNotNull(it.simpleName) }.toSet()
        assertEquals(31, expected.size)
        assertEquals(expected, HealthSportFacts.catalog.map { it.type }.toSet())
        val excluded = HealthConnectArchiveMapping.notRequested.map { requireNotNull(it.simpleName) }.toSet()
        assertEquals(9, excluded.size)
        assertTrue(expected.intersect(excluded).isEmpty())
        val port = Port().apply { inventory = HealthSportFacts.Inventory(mapOf("BloodGlucoseRecord" to 99, "HeartRateRecord" to 2), false) }
        val catalog = HealthSportFacts.catalog(port, window, zone).data!!
        assertEquals(31, catalog.size)
        assertTrue(catalog.none { it.family.type in excluded })
        assertEquals(HealthSportFacts.State.IMPORTED_WITHOUT_USABLE_FACT, catalog.single { it.family.type == "HeartRateRecord" }.state)
        assertTrue(HealthSportFacts.read(port, "BloodGlucoseRecord", window, zone).limited)
        assertEquals(1, port.inventoryReads) // rejected family never reaches the port
        var opened = false
        val output = HealthFactsTool(open = { opened = true; error("UNEXPECTED_ARCHIVE") }, permitted = { true }, zone = zone, today = { day })
            .run(buildJsonObject { put("mesure", "BloodGlucoseRecord") })
        assertFalse(opened)
        assertTrue(output.text.contains("périmètre sport autorisé"))
    }

    @Test fun distanceUsesOnlyCanonicalDailyTotalsPreservesRealZeroAndNullAndNeverAddsRawIntervals() = runBlocking {
        val port = Port().apply {
            inventory = HealthSportFacts.Inventory(mapOf("DistanceRecord" to 8), false)
            totals = listOf(total("DistanceRecord", 4500.25), total("DistanceRecord", 0.0, day.minusDays(1)),
                total("DistanceRecord", null, day.minusDays(2)), total("DistanceRecord", 999999.0, ownZone = ZoneId.of("UTC")))
        }
        val reading = HealthSportFacts.read(port, "DistanceRecord", HealthFacts.Window.lastDays(3, day), zone)
        assertEquals(listOf(null, 0.0, 4500.25), reading.data!!.daily.map { it.value })
        assertEquals(0, port.observationReads)
        val text = HealthSportFactsText.facts(reading)
        assertTrue(text.contains("4500,25 m")); assertTrue(text.contains("0 m"))
        assertTrue(text.contains("total non reçu")); assertFalse(text.contains("999999"))
        assertTrue(text.contains("Aucun intervalle brut n’est additionné"))
        port.totals = emptyList()
        val missing = HealthSportFacts.read(port, "DistanceRecord", window, zone).data!!
        assertTrue(missing.daily.isEmpty())
        assertEquals(HealthSportFacts.State.IMPORTED_WITHOUT_USABLE_FACT, missing.state)
    }

    @Test fun samsungContinuousHeartRateIsDiscoverableInTheSameAlreadyReadableFamily() = runBlocking {
        val port = Port().apply {
            inventory = HealthSportFacts.Inventory(mapOf("HeartRateType" to 2), false)
            days = mapOf(day to HealthMetricRead(listOf(heart("samsung", 73, "Samsung Health").copy(
                recordKey = RecordKey("samsung_direct", "HeartRateType", "samsung"))), emptyList(), false))
        }
        val catalog = HealthSportFacts.catalog(port, window, zone)
        assertTrue("inventory must request the already readable Samsung record", "HeartRateType" in port.inventoryTypes)
        assertEquals(31, catalog.data!!.size)
        val heart = catalog.data!!.single { it.family.type == "HeartRateRecord" }
        assertEquals(2, heart.records)
        assertEquals(HealthSportFacts.State.IMPORTED_WITHOUT_USABLE_FACT, heart.state)
        assertTrue(catalog.data!!.none { it.family.type == "HeartRateType" })
        val read = HealthSportFacts.read(port, "HeartRateRecord", window, zone)
        assertEquals(2, read.data!!.importedRecords)
        assertEquals(BigDecimal(73), read.data!!.series.single().latest.value)
        assertTrue(HealthSportFactsText.catalog(catalog).contains("fréquence cardiaque Samsung déjà importée"))
    }

    @Test fun activeEnergyNeverBecomesTotalEnergyAndLatestCachedDailyRevisionWinsWithoutASum() = runBlocking {
        val start = day.atStartOfDay(zone).toInstant()
        val port = Port().apply { totals = listOf(total("ActiveCaloriesBurnedRecord", 150.0, at = start.plusSeconds(3600)),
            total("ActiveCaloriesBurnedRecord", 275.5, at = start.plusSeconds(7200)), total("TotalCaloriesBurnedRecord", 2100.0)) }
        val reading = HealthSportFacts.read(port, "ActiveCaloriesBurnedRecord", window, zone)
        assertEquals(275.5, reading.data!!.daily.single().value!!, 0.0)
        val text = HealthSportFactsText.facts(reading)
        assertTrue(text.contains("275,5 kcal")); assertFalse(text.contains("2100")); assertFalse(text.contains("425,5"))
        assertTrue(text.contains("journée encore incomplète"))
    }

    @Test fun heartRateKeepsSourcesAndQualitySeparateAndNeverIncludesPersonallyExcludedPoints() = runBlocking {
        val points = listOf(heart("a1", 60, "Montre"), heart("a2", 80, "Montre"), heart("b1", 120, "Téléphone"),
            heart("b2", 130, "Téléphone", decision = HealthPointDecision.RESTORED), heart("excluded", 999, "Montre", decision = HealthPointDecision.EXCLUDED))
        val port = Port().apply {
            inventory = HealthSportFacts.Inventory(mapOf("HeartRateRecord" to 2), false)
            days = mapOf(day to HealthMetricRead(points, emptyList(), false, HealthExclusionCounts(emptyList(), true)))
        }
        val read = HealthSportFacts.read(port, "HeartRateRecord", window, zone)
        val series = read.data!!.series.associateBy { it.source }
        assertEquals(2, series.size)
        assertEquals(BigDecimal(60), series.getValue("Montre").minimum)
        assertEquals(BigDecimal(80), series.getValue("Montre").maximum)
        assertEquals(2, series.getValue("Téléphone").count)
        assertEquals(1, series.getValue("Téléphone").restored)
        assertEquals(2, series.getValue("Montre").revisions.size)
        val text = HealthSportFactsText.facts(read)
        assertTrue(text.contains("source Montre")); assertTrue(text.contains("source Téléphone"))
        assertTrue(text.contains("Révision fournie")); assertTrue(text.contains("restaurée")); assertFalse(text.contains("999"))
        assertTrue(text.contains("sans diagnostic"))
    }

    @Test fun deviceDstWindowKeepsIts25HoursAndDenseLaterDayRefusesAllEarlierValues() = runBlocking {
        val device = ZoneId.of("America/New_York")
        val date = LocalDate.of(2026, 11, 1)
        assertEquals(25, Duration.between(date.atStartOfDay(device), date.plusDays(1).atStartOfDay(device)).toHours())
        val measured = Instant.parse("2026-11-02T04:30:00Z")
        val port = Port().apply { days = mapOf(date to HealthMetricRead(listOf(heart("late", 77, "Montre", measured)), emptyList(), false)) }
        val read = HealthSportFacts.read(port, "HeartRateRecord", HealthFacts.Window.today(date), device)
        assertEquals(77, read.data!!.series.single().latest.value.toInt())
        port.days = port.days + (date.plusDays(1) to HealthMetricRead(emptyList(), emptyList(), true))
        val refused = HealthSportFacts.read(port, "HeartRateRecord", HealthFacts.Window.between(date, date.plusDays(1)), device)
        assertTrue(refused.limited); assertNull(refused.data)
        assertFalse(HealthSportFactsText.facts(refused).contains("77"))
        val before = port.inventoryReads
        assertTrue(HealthSportFacts.read(port, "HeartRateRecord", HealthFacts.Window.lastDays(91, date), device).limited)
        assertEquals(before, port.inventoryReads)
    }

    @Test fun productionArchivePortReadsRealCanonicalFineSamplesAndReceivedDailyAggregates() = runBlocking {
        HealthFactDatabase().use { db ->
            val start = day.atTime(12, 0).atZone(zone).toInstant()
            val raw = HealthFactFixture.record(id = "SYNTHETIC-heart", a = start, b = start.plusSeconds(60), type = "HeartRateRecord", fields = buildJsonObject {
                putJsonArray("samples") { for (n in 1..3) add(buildJsonObject {
                    put("time", start.plusSeconds(n * 10L).toString())
                    putJsonObject("beatsPerMinute") { put("value", 69 + n); put("unit", "bpm") }
                }) }
            })
            HealthFactFixture.put(db.data, listOf(raw))
            db.data.putHealthConnectDailyTotals(listOf(total("DistanceRecord", 4200.25), total("ActiveCaloriesBurnedRecord", 312.75)))
            val heart = HealthFacts.sport(db.data, "HeartRateRecord", window, zone)
            assertFalse(heart.limited)
            assertEquals(3, heart.data!!.series.single().count)
            assertEquals(BigDecimal(70), heart.data!!.series.single().minimum)
            val output = HealthFactsTool(open = { db.data }, permitted = { true }, zone = zone, today = { day })
                .run(buildJsonObject { put("mesure", "distance"); put("periode", "aujourd_hui") })
            assertTrue(output.text, output.text.contains("4200,25 m"))
            assertFalse(output.text.contains("312,75"))
            assertTrue(output.text.contains("Health Connect"))
            assertTrue(output.text, AssistantModelPrivacy.containsHealthFacts(output.text))
        }
    }
}
