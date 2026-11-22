package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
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
class HealthSportFactsPublicationTest {
    private val zone = ZoneId.of("America/New_York")
    private val day = LocalDate.of(2026, 11, 1)
    private val args = buildJsonObject { put("mesure", "frequence_cardiaque"); put("periode", "aujourd_hui") }
    private fun port(afterAwait: suspend () -> Unit = {}, onZone: (ZoneId) -> Unit = {}) = object : HealthSportFacts.Port {
        override suspend fun inventory(window: HealthFacts.Window, zone: ZoneId, types: Set<String>): HealthSportFacts.Inventory {
            onZone(zone); return HealthSportFacts.Inventory(mapOf("HeartRateRecord" to 1), false)
        }
        override suspend fun daily(window: HealthFacts.Window, zone: ZoneId) = emptyList<HealthConnectDailyTotal>()
        override suspend fun observations(day: LocalDate, zone: ZoneId, types: Set<String>): HealthMetricRead {
            yield(); afterAwait()
            return HealthMetricRead(listOf(HealthDashboardValue("heart_rate", "Cardio", "Fréquence cardiaque", BigDecimal("77.25"), "bpm",
                day.atTime(23, 30).atZone(zone).toInstant(), "SYNTHETIC-private-revision", "SYNTHETIC-watch", "samples.0", "SYNTHETIC-watch",
                RecordKey("health_connect", "HeartRateRecord", "SYNTHETIC-heart"))), emptyList(), false)
        }
    }

    @Test fun revokeAndRegrantDuringTypedAwaitCannotPublishValuesFromTheOldAuthorization() = runBlocking {
        HealthFactDatabase().use { db ->
            var authorization = Any()
            var allowed = true
            val fake = port(afterAwait = { allowed = false; authorization = Any(); allowed = true })
            val output = HealthFactsTool(open = { db.data }, permitted = { allowed }, zone = zone, today = { day },
                accessRevision = { authorization }, sportPort = { fake }).run(args)
            assertTrue(output.text.contains("désactivé"))
            assertFalse(output.text.contains("77,25")); assertFalse(output.text.contains("SYNTHETIC-watch"))
        }
    }

    @Test fun canonicalSettingsHeadReplacementWithTheSameGrantedBooleanStillRetiresTheRead() = runBlocking {
        HealthFactDatabase().use { db ->
            val expected = Entry("settings-original", "preferences", "settings", 1, 1, "UTC",
                Codec.json.encodeToString(Settings(assistantHealthAccess = true)))
            var settings = listOf(expected)
            val fake = port(afterAwait = { settings = listOf(expected.copy(id = "settings-regranted")) })
            val output = HealthFactsTool(open = { db.data }, permitted = { healthAssistantReadAllowed(expected.id, settings) },
                zone = zone, today = { day }, sportPort = { fake }).run(args)
            assertTrue(output.text.contains("désactivé"))
            assertFalse(output.text.contains("77,25"))
        }
    }

    @Test fun archiveMutationDuringTheFinalSuspendedConsentCheckCannotPublishTypedFacts() = runBlocking {
        HealthFactDatabase().use { db ->
            var checks = 0
            val output = HealthFactsTool(open = { db.data }, permitted = {
                checks++
                if (checks == 3) db.data.putHealthConnectDailyTotals(listOf(HealthConnectDailyTotal("DistanceRecord", day.toString(), zone.id,
                    123.0, "m", day.plusDays(1).atStartOfDay(zone).toInstant().toString())))
                true
            }, zone = zone, today = { day }, sportPort = { port() }).run(args)
            assertEquals(3, checks)
            assertTrue(output.text, output.text.contains("ont changé"))
            assertFalse(output.text.contains("77,25")); assertFalse(output.text.contains("SYNTHETIC-watch"))
        }
    }

    @Test fun publicationUsesDeviceZoneAndRetiresAResultIfThatZoneChangesAfterAwait() = runBlocking {
        HealthFactDatabase().use { db ->
            val sportZone = ZoneId.of("Europe/Paris")
            var deviceZone = zone
            val seen = mutableListOf<ZoneId>()
            val typed = HealthFactsTool(open = { db.data }, permitted = { true }, zone = sportZone, today = { day },
                currentZone = { deviceZone }, sportPort = { port(onZone = seen::add) }).run(args)
            assertEquals(listOf(zone), seen)
            assertTrue(typed.text.contains(zone.id)); assertTrue(typed.text.contains("77,25 bpm"))
            assertFalse(typed.text.contains(sportZone.id))
            val retired = HealthFactsTool(open = { db.data }, permitted = { true }, zone = sportZone, today = { day },
                currentZone = { deviceZone }, sportPort = { port(afterAwait = { deviceZone = sportZone }) }).run(args)
            assertTrue(retired.text.contains("fuseau")); assertFalse(retired.text.contains("77,25"))
        }
    }
}
