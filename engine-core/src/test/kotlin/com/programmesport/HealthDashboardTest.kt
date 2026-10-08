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

    @Test fun samsungEnergyAndSkinTemperatureUseOnlyTheirDeclaredQuantities() {
        val energy = sample(type = "EnergyScoreType", field = "ENERGY_SCORE", value = "0", unit = "score Samsung 0..100")
        val value = HealthDashboard.values(energy).single()
        assertEquals("energy_score", value.metric); assertEquals(BigDecimal.ZERO, value.value)
        assertEquals(Instant.parse(energy.raw.time.start), value.at)
        assertTrue("EnergyScoreType" in HealthBrowseProjection.dashboardTypes)
        assertTrue("SkinTemperatureType" in HealthBrowseProjection.dashboardTypes)
        listOf("-1", "101", "NaN").forEach { n ->
            assertTrue(HealthDashboard.values(sample(type = "EnergyScoreType", field = "ENERGY_SCORE", value = n, unit = "score Samsung 0..100")).isEmpty())
        }
        assertTrue(HealthDashboard.values(energy.copy(raw = energy.raw.copy(fields = JsonObject(emptyMap())))).isEmpty())
        assertTrue(HealthDashboard.values(sample(type = "EnergyScoreType", field = "ENERGY_SCORE", unit = "kcal")).isEmpty())
        val skin = HealthDashboard.values(sample(type = "SkinTemperatureType", field = "SKIN_TEMPERATURE", value = "-0.2", unit = "degC")).single()
        assertEquals("skin_temperature", skin.metric); assertEquals(BigDecimal("-0.2"), skin.value)
        assertTrue(HealthDashboard.values(sample(type = "SkinTemperatureType", field = "SKIN_TEMPERATURE", value = "0.2", unit = "degC_delta")).isEmpty())
        val evidence = com.programmesport.healtharchive.presentation.TrustedHealthDisplay.quantity(energy.raw, value.path, energy.raw.fields.getValue("ENERGY_SCORE") as JsonObject)!!
        val point = EpisodeMetricPoint(energy.revision, energy.raw.key, value.path, value.metric, value.at, value.at, evidence)
        assertTrue(HealthDashboard.values(energy, HealthCorrections(listOf(HealthCorrection.exclude(point)))).isEmpty())
        assertEquals(BigDecimal.ZERO, HealthDashboard.values(energy).single().value)
    }

    @Test fun healthConnectDeclaredSleepWindowIsDistinctFromSuppliedSleepAndUsesExactInstants() {
        val a = Instant.parse("2026-10-24T22:00:00.123456789Z")
        val b = Instant.parse("2026-10-25T07:00:00.623456789Z")
        val raw = sample(type = "SleepSessionRecord", field = "unrelated").raw.copy(
            key = RecordKey("health_connect", "SleepSessionRecord", "sleep"),
            time = MeasureTime(a.toString(), b.toString()), fields = JsonObject(emptyMap()))
        val value = HealthDashboard.values(VersionedHealthRecord("sleep", raw)).single()
        assertEquals("sleep_window", value.metric); assertEquals("s", value.unit)
        assertEquals(0, BigDecimal("32400.5").compareTo(value.value))
        assertEquals(a, value.at); assertEquals("time.interval", value.path)
        assertTrue(value.label.contains("calcul"))
        val compact = VersionedHealthRecord("sleep", HealthBrowseProjection.compact(raw))
        assertEquals(value, HealthDashboard.values(compact).single())
        val supplied = raw.copy(fields = buildJsonObject { put("duration", buildJsonObject { put("value", 390); put("unit", "min") }) })
        val both = HealthDashboard.values(VersionedHealthRecord("sleep", supplied))
        assertEquals(setOf("sleep_window", "sleep_duration"), both.map { it.metric }.toSet())
        assertEquals(BigDecimal("23400"), both.single { it.metric == "sleep_duration" }.value)
        assertTrue(HealthDashboard.values(VersionedHealthRecord("bad", raw.copy(time = MeasureTime(a.toString(), a.toString())))).isEmpty())
        assertTrue(HealthDashboard.values(VersionedHealthRecord("bad", raw.copy(time = MeasureTime(a.toString())))).isEmpty())
        assertTrue(HealthDashboard.values(VersionedHealthRecord("bad", raw, navigationIssue = "HEALTH_VIEW_SUMMARY_LIMIT")).isEmpty())
    }

    private fun verifyAliasExclusion(type: String, field: String, unit: String, sourceMetric: String, dashboardMetric: String) {
        val source = sample(type = type, field = field, value = "98", unit = unit)
        val original = HealthEpisodes.points(source).single()
        assertEquals(sourceMetric, original.metric)
        assertEquals(dashboardMetric, HealthDashboard.values(source).single().metric)
        val exclude = HealthCorrection.exclude(original)
        assertTrue(HealthDashboard.values(source, HealthCorrections(listOf(exclude))).isEmpty())
        val restore = HealthCorrection.exclude(original, restore = true)
        assertEquals(BigDecimal("98"), HealthDashboard.values(source, HealthCorrections(listOf(exclude, restore))).single().value)
        assertEquals(dashboardMetric, HealthDashboard.values(source).single().metric)
    }

    @Test fun anOriginalOxygenExclusionAlsoSuppressesTheCanonicalDashboardScalar() =
        verifyAliasExclusion("OxygenSaturationRecord", "percentage", "%", "spo2", "oxygen")
    @Test fun anOriginalTemperatureExclusionAlsoSuppressesTheCanonicalDashboardScalar() =
        verifyAliasExclusion("BodyTemperatureRecord", "temperature", "degC", "body_temperature", "temperature")
    @Test fun anOriginalRespirationExclusionAlsoSuppressesTheCanonicalDashboardScalar() =
        verifyAliasExclusion("RespiratoryRateRecord", "rate", "breaths/min", "respiratory_rate", "respiration")
}
