package com.programmesport.programme

import com.programmesport.*
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class ProgramUnreviewedEvidenceJourneyTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val day = 86_400_000L
    private val sheet = ProgramSheet.Sheet(listOf(ProgramSheet.Goal(ProgramSheet.Kind.REPS,
        "Tractions", start=2.0, targets=listOf(12.0), unit="répétitions", exercise="pullup")), null, null)
    private val activities = (0..2).map { index ->
        val at = now - (2-index)*14*day
        Activity("recorded-$index", "strength", at, "UTC", sources=emptyList(),
            sets=listOf(SetResult("set-$index", "pull", "pullup", Block.MAIN, 1, at,
                Load(LoadKind.BODYWEIGHT), reps=6+2*index, rir=2, techniqueOk=true)))
    }

    private fun read(rows: List<Activity>): ProgramProgress.Reading {
        val heads = rows.map { Entry("head-${it.id}", it.id, "activity", it.at, now, "UTC", Codec.json.encodeToString(it)) }
        val snapshot = SportJournalSnapshot.fromCurrent(pack, heads)
        assertEquals(rows, snapshot.input.activities)
        return ProgramProgress.read(sheet, snapshot.input, emptyList(), now, zone=ZoneOffset.UTC).single()
    }

    @Test fun unreviewedOrConflictingSeriesRemainInTheJournalWithoutBecomingRecordsOrForecasts() {
        for (rows in listOf(activities.map { it.copy(reviewState=ReviewState.TO_REVIEW) },
            activities.map { it.copy(conflicts=mapOf("reps" to listOf(4.0, 12.0))) })) {
            val reading = read(rows)
            assertTrue(reading.points.isEmpty())
            assertEquals("Pas encore de date estimable.", reading.forecastFr)
            assertFalse(reading.reviewRecommended)
            val reference = ProgramReferences.fromReadings(listOf(reading)).single()
            assertNull(reference.measured)
            assertEquals(2.0, reference.declared!!, 0.0)
            assertEquals(2.0, reference.current!!, 0.0)
        }
        val verified = read(activities)
        assertEquals(listOf(6.0, 8.0, 10.0), verified.points.map { it.value })
        assertTrue(verified.forecastFr.contains("Estimation conditionnelle"))
        assertEquals(10.0, ProgramReferences.fromReadings(listOf(verified)).single().measured!!, 0.0)
    }

    @Test fun aLaterUnreviewedResultDoesNotReplaceTheLastVerifiedConvention() {
        val pending = activities.last().copy(id="pending", at=now+1,
            reviewState=ReviewState.TO_REVIEW,
            sets=activities.last().sets.map { it.copy(id="pending-set", at=now,
                reps=30, load=Load(LoadKind.BODYWEIGHT_PLUS, 10.0)) })
        val reading = read(activities + pending.copy(at=now))
        assertEquals(listOf("set-0", "set-1", "set-2"), reading.points.map { it.sourceId })
        assertTrue(reading.forecastFr.contains("Estimation conditionnelle"))
        assertEquals(10.0, ProgramReferences.fromReadings(listOf(reading)).single().measured!!, 0.0)
    }
}
