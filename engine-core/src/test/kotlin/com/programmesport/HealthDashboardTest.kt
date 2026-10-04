package com.programmesport

import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.Instant
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HealthDashboardTest {
    private fun sample(id: String = "a", type: String = "BodyCompositionType", field: String = "WEIGHT",
        value: String = "70500", unit: String = "g", at: String = "2024-03-12T10:00:00Z", device: String = "watch-a") =
        VersionedHealthRecord(id, RawHealthRecord(RecordKey("samsung_direct", type, id), MeasureTime(at,
            if (type == "SleepType") Instant.parse(at).plusSeconds(28800).toString() else null),
            Provenance("test.synthetic", deviceId = device, model = "same-model", sdkVersion = "SYNTHETIC"),
            "2026-10-04T10:00:00Z", buildJsonObject { put(field, buildJsonObject { put("value", value); put("unit", unit) }) }))

    @Test fun sourceDateWinsOverImportDateAndGramsNormalizeExactly() {
        val value = HealthDashboard.values(sample()).single()
        assertEquals(0, BigDecimal("70.500").compareTo(value.value))
        assertEquals("kg", value.unit)
        assertEquals(Instant.parse("2024-03-12T10:00:00Z"), value.at)
        assertEquals("fields.WEIGHT", value.path)
    }

    @Test fun sleepUsesProvidedDurationNotTheBedtimeEnvelope() {
        val value = HealthDashboard.values(sample(type = "SleepType", field = "DURATION", value = "390", unit = "min")).single()
        assertEquals(BigDecimal("23400"), value.value)
        assertEquals("s", value.unit)
        assertEquals("sleep_duration", value.metric)
        assertTrue(HealthDashboard.values(sample(type = "SleepSessionRecord", field = "unrelated")).isEmpty())
    }

    @Test fun incompatibleUnknownMissingAndNegativeValuesNeverBecomeZero() {
        listOf(sample(unit = "bpm"), sample(unit = "unknown"), sample(value = "NaN"), sample(value = "-1")).forEach {
            assertTrue(HealthDashboard.values(it).isEmpty())
        }
        val source = sample()
        assertTrue(HealthDashboard.values(source.copy(raw = source.raw.copy(fields = JsonObject(emptyMap())))).isEmpty())
        assertTrue(HealthDashboard.values(source.copy(navigationIssue = "HEALTH_VIEW_SUMMARY_LIMIT")).isEmpty())
    }

    @Test fun sameModelOnTwoDevicesDoesNotCreateOneTrendAndReplaysDoNotDuplicate() {
        val a = HealthDashboard.values(sample("a", device = "device-one")).single()
        val b = HealthDashboard.values(sample("b", device = "device-two")).single()
        val c = HealthDashboard.values(sample("c", at = "2024-03-13T10:00:00Z", device = "device-one")).single()
        val rows = HealthDashboard.series(listOf(c, b, a, a))
        assertEquals(listOf(1, 2), rows.map { it.size }.sorted())
        assertEquals(listOf("a", "c"), rows.single { it.size == 2 }.map { it.revision })
    }

    @Test fun globalSearchCombinesAccentsSourceDateSportAndDevice() {
        val at=Instant.parse("2024-03-12T10:00:00Z");val zone=java.time.ZoneId.of("Europe/Paris")
        assertTrue(HealthDashboard.matches("vélo en mars 2024", "Vélo Samsung Watch",at,zone))
        assertTrue(HealthDashboard.matches("velo watch 2024-03-12", "Vélo Samsung Watch",at,zone))
        assertFalse(HealthDashboard.matches("vélo octobre 2026", "Vélo Samsung Watch",at,zone))
        assertFalse(HealthDashboard.matches("velo apple", "Vélo Samsung Watch",at,zone))
    }

    @Test fun providedCardioAndNutritionScalarsKeepTheirActualDimensions() {
        assertEquals("bpm",HealthDashboard.values(sample(type="HeartRateType",field="HEART_RATE",value="62",unit="bpm")).single().unit)
        assertEquals("kcal",HealthDashboard.values(sample(type="NutritionType",field="CALORIES",value="600",unit="kcal")).single().unit)
        val water=HealthDashboard.values(sample(type="BodyWaterMassRecord",field="mass",value="42",unit="kg")).single()
        assertEquals("body_water_mass",water.metric);assertEquals("kg",water.unit)
        assertTrue(HealthDashboard.values(sample(type="BloodOxygenType",field="OXYGEN_SATURATION",value="98",unit="UNVERIFIED_SOURCE_UNIT")).isEmpty())
    }

    @Test fun historicalSettingsStillDecodeAndHomeChoicesSurviveBackupEncoding() {
        val legacy = Codec.json.decodeFromString<Settings>("{\"theme\":\"dark\"}")
        assertTrue("week" in legacy.homeSections)
        val changed = legacy.copy(homeSections = listOf("recent", "session"))
        assertEquals(changed, Codec.json.decodeFromString<Settings>(Codec.json.encodeToString(Settings.serializer(), changed)))
    }

    @Test fun excludedSourcePointStaysExcludedUntilAnExplicitRestore() {
        val source = sample(type = "RestingHeartRateRecord", field = "beatsPerMinute", value = "62", unit = "bpm")
        val point = HealthEpisodes.points(source).single()
        val excluded = HealthCorrection.exclude(point)
        assertTrue(HealthDashboard.values(source, HealthCorrections(listOf(excluded))).isEmpty())
        val restored = HealthCorrection.exclude(point, restore = true)
        assertEquals(1, HealthDashboard.values(source, HealthCorrections(listOf(excluded, restored))).size)
        assertEquals(1, HealthDashboard.values(source).size)
    }
}
