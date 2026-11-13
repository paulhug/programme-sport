package com.programmesport.adaptive

import com.programmesport.HealthAutoConfig
import com.programmesport.HealthCategory
import com.programmesport.healtharchive.HealthConnectDailyTotal
import kotlinx.coroutines.*
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HealthRecentDailyTotalsTest {
    private fun row(type: String = "StepsRecord") = HealthConnectDailyTotal(type, "2026-11-13", "Europe/Paris",
        123.0, if (type == "StepsRecord") "count" else "m", "2026-11-13T12:00:00Z")

    @Test fun providerPermissionsNeverExpandTheLocallySelectedFamilies() {
        val config = HealthAutoConfig(categories = setOf(HealthCategory.WEIGHT))
        assertTrue(HealthRecentDailyTotals.selectedTypes(config, null).isEmpty())
        assertEquals(setOf("StepsRecord"), HealthRecentDailyTotals.selectedTypes(
            config.copy(categories = setOf(HealthCategory.STEPS)), null))
        val choice = HealthConnectImportChoice("2026-11-01", "2026-11-14", "Europe/Paris",
            listOf("DistanceRecord", "WeightRecord"), automatic = true)
        val encoded = Json.encodeToString(HealthConnectImportChoice.serializer(), choice)
        assertEquals(setOf("DistanceRecord"), HealthRecentDailyTotals.selectedTypes(config, encoded))
        assertTrue(HealthRecentDailyTotals.selectedTypes(config,
            Json.encodeToString(HealthConnectImportChoice.serializer(), choice.copy(automatic = false))).isEmpty())
        assertTrue(HealthRecentDailyTotals.selectedTypes(config, "invalid").isEmpty())
    }

    @Test fun retiringTheGenerationDuringProviderReadDiscardsRowsAndStopsOtherFamilies() = runBlocking {
        var current = true
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val readTypes = mutableListOf<String>()
        val published = mutableListOf<HealthConnectDailyTotal>()
        val job = launch {
            HealthRecentDailyTotals.refresh(linkedSetOf("StepsRecord", "DistanceRecord"), { current }, { true },
                { type -> readTypes += type; started.complete(Unit); release.await(); listOf(row(type)) },
                { published += it })
        }
        started.await()
        current = false
        release.complete(Unit)
        job.join()
        assertEquals(listOf("StepsRecord"), readTypes)
        assertTrue(published.isEmpty())
    }

    @Test fun revokingPermissionDuringReadPreventsPublication() = runBlocking {
        var granted = true
        var writes = 0
        HealthRecentDailyTotals.refresh(setOf("StepsRecord"), { true }, { granted },
            { granted = false; listOf(row()) }, { writes++ })
        assertEquals(0, writes)
    }

    @Test fun retiringConsentDuringPermissionInspectionDoesNotReadAnyRecords() = runBlocking {
        var current = true
        var reads = 0
        HealthRecentDailyTotals.refresh(setOf("StepsRecord"), { current }, { current = false; true },
            { reads++; listOf(row()) }, { fail("Retired consent cannot publish") })
        assertEquals(0, reads)
    }

    @Test fun anIndependentProviderFailureDoesNotDiscardTheOtherAuthorizedFamily() = runBlocking {
        val published = mutableListOf<HealthConnectDailyTotal>()
        val completed = HealthRecentDailyTotals.refresh(linkedSetOf("StepsRecord", "DistanceRecord"), { true }, { true },
            { type -> if (type == "StepsRecord") error("SYNTHETIC_PROVIDER_FAILURE") else listOf(row(type)) },
            { published += it })
        assertEquals(listOf("DistanceRecord"), published.map { it.type })
        assertEquals(setOf("DistanceRecord"), completed)
    }

    @Test fun cancellationIsPropagatedWithoutPublishing() = runBlocking {
        val job = launch {
            HealthRecentDailyTotals.refresh(setOf("StepsRecord"), { true }, { true },
                { throw CancellationException("SYNTHETIC_CANCEL") }, { fail("Cancelled read cannot publish") })
        }
        job.join()
        assertTrue(job.isCancelled)
    }
}
