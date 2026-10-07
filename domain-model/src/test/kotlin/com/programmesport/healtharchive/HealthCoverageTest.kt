package com.programmesport.healtharchive

import java.time.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class HealthCoverageTest {
    @Test fun latestAttemptUsesChronologyAcrossTheOldestFirstPendingQueueAndConfirmedMilestones() {
        val oldPause = HealthImportRun("old", JsonObject(emptyMap()), emptyList(), "2026-10-05T10:00:00Z", status = HealthImportStatus.PAUSED)
        val newRead = oldPause.copy(id = "new", startedAt = "2026-10-07T10:00:00Z", status = HealthImportStatus.READING)
        assertEquals(newRead, HealthCoverage.latestAttempt(listOf(oldPause, newRead)))
        val confirmed = newRead.copy(status = HealthImportStatus.CONFIRMED)
        assertEquals(confirmed, HealthCoverage.latestAttempt(listOf(confirmed, oldPause)))
        assertEquals(confirmed, HealthCoverage.latestAttempt(listOf(confirmed, oldPause, newRead)))
        assertEquals(HealthImportStatus.PAUSED, oldPause.status)
    }

    @Test fun anEnvelopeNeverInventsMeasurementsOnAllDaysAndChannelsRemainSeparate() {
        val month = YearMonth.of(2026, 3)
        val accumulator = HealthCoverageAccumulator(month.atDay(1), month.atEndOfMonth(), ZoneId.of("Europe/Paris"))
        accumulator.add("samsung_direct", "SleepType", Instant.parse("2026-03-11T23:30:00Z"))
        accumulator.add("samsung_direct", "ExerciseType", Instant.parse("2026-03-12T12:00:00Z"))
        accumulator.add("health_connect", "HeartRateRecord", Instant.parse("2026-03-14T09:00:00Z"))
        accumulator.add("unknown", "HeartRateRecord", Instant.parse("2026-03-12T09:00:00Z"))
        accumulator.add("samsung_direct", "ExerciseType", Instant.parse("2026-04-01T09:00:00Z"))
        val result = accumulator.finish(false)
        val samsung = result.channels.single { it.source == HealthImportSource.SAMSUNG_DIRECT }
        val hc = result.channels.single { it.source == HealthImportSource.HEALTH_CONNECT }
        assertEquals(2, samsung.records)
        assertEquals(listOf(LocalDate.parse("2026-03-12")), samsung.days.map { it.day })
        assertEquals(mapOf("Sommeil" to 1, "Activité" to 1), samsung.categories)
        assertEquals(1, hc.records)
        assertEquals(listOf(LocalDate.parse("2026-03-14")), hc.days.map { it.day })
        assertFalse(result.limited)
    }

    @Test fun completedTasksProveTraversalButNeverProviderExhaustivity() {
        val cursor = ArchiveCursor("test", "test", null, complete = true)
        val task = HealthImportTask("task", buildJsonObject { put("kind", "RECORD:HEART_RATE") }, cursor = cursor)
        val request = buildJsonObject { put("from", "2026-10-01"); put("until", "2026-10-07") }
        val confirmed = HealthImportRun("run", request, listOf(task), "2026-10-07T00:00:00Z", status = HealthImportStatus.CONFIRMED)
        assertEquals(HealthCoverageReadState.WINDOW_READ, HealthCoverage.readState(confirmed, confirmed))
        val unproven = confirmed.copy(tasks = listOf(task.copy(cursor = null)))
        assertEquals(HealthCoverageReadState.UNVERIFIABLE, HealthCoverage.readState(unproven, unproven))
        assertEquals(HealthCoverageReadState.UNVERIFIABLE, HealthCoverage.readState(confirmed.copy(tasks = emptyList()), confirmed.copy(tasks = emptyList())))
        assertEquals(HealthCoverageReadState.UNVERIFIABLE, HealthCoverage.readState(confirmed.copy(request = JsonObject(emptyMap())), confirmed.copy(request = JsonObject(emptyMap()))))
        assertEquals(HealthCoverageReadState.CANCELLED, HealthCoverage.readState(confirmed.copy(status = HealthImportStatus.CANCELLED), confirmed))
        assertEquals(HealthCoverageReadState.NONE, HealthCoverage.readState(null, null))
    }

    @Test fun errorsAndPendingImportsCannotBecomeACompleteRead() {
        val fault = HealthImportFault(HealthImportCode.SAMSUNG_PERMISSION_REQUIRED, HealthImportStage.PERMISSION, result = HealthTaskResult.MISSING_PERMISSION)
        val task = HealthImportTask("task", JsonObject(emptyMap()), result = HealthTaskResult.MISSING_PERMISSION,
            diagnostic = HealthTaskDiagnostic("task", 1, fault = fault))
        val run = HealthImportRun("run", JsonObject(emptyMap()), listOf(task), "2026-10-07T00:00:00Z", status = HealthImportStatus.CONFIRMED)
        assertEquals(HealthCoverageReadState.PARTIAL, HealthCoverage.readState(run, run))
        assertEquals(HealthCoverageReadState.READING, HealthCoverage.readState(run.copy(status = HealthImportStatus.READING), run))
        assertEquals(HealthCoverageReadState.FAILED, HealthCoverage.readState(run, run, pendingProblem = true))
    }

    @Test fun requestDatesStaySeparateFromTheImportTimestampAndHcEnvelopeIsSupported() {
        val request = buildJsonObject { put("hcChoice", buildJsonObject { put("from", "2024-03-01"); put("until", "2024-04-01") }) }
        val run = HealthImportRun("run", request, emptyList(), "2026-10-07T00:00:00Z")
        assertEquals("2024-03-01" to "2024-04-01", HealthCoverage.requested(run))
        assertNull(HealthCoverage.requested(run.copy(request = JsonObject(emptyMap()))))
    }
}
