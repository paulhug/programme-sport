package com.programmesport

import com.programmesport.outing.*
import java.time.Instant
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Raccord du vrai journal de l'enregistreur aux références sportives et aux fusions. */
class ActiveDurationIntegrationTest {
    private class Memory : OutingPersistence {
        val data = linkedMapOf<String, MutableList<String>>()
        override fun append(id: String, line: String) { data.getOrPut(id) { mutableListOf() }.add(line) }
        override fun lines(id: String) = data[id]?.toList().orEmpty()
        override fun ids() = data.keys.toList()
        override fun delete(id: String) = data.remove(id) != null
    }
    private val epoch = 1_800_000_000_000L
    private fun at(seconds: Long) = Instant.ofEpochMilli(epoch + seconds * 1000)

    @Test fun durableRecorderKeepsOnlyMeasuredIntervalsAfterALongPause() {
        val persistence = Memory()
        val store = OutingStore(persistence)
        store.create(OutingMetadata("paused", OutdoorKind.RUN, "Fixture synthétique", epoch))
        val session = OutdoorUse.Session("paused", OutdoorKind.RUN, null, store)
        session.start(at(0))
        session.accept(45.0, 6.0, at(0), 4.0, null)
        session.accept(45.0001, 6.0, at(10), 4.0, null)
        session.pause(at(11)); session.resume(at(600))
        session.accept(45.01, 6.0, at(601), 4.0, null)
        session.accept(45.0101, 6.0, at(611), 4.0, null)
        session.stop(at(612))
        val publication = OutdoorJournal.publication(OutingStore(persistence), "paused", false, epoch + 612000)
        val activity = publication.raw.activity
        assertTrue(publication.qualified)
        assertEquals(612L, activity.duration)
        assertEquals(20L, activity.activeDuration)
        assertEquals(EffortContinuity.PAUSES_DECLARED, activity.effortContinuity)
        assertEquals(20L, ActiveDuration.admissibleSeconds(activity))
        assertFalse(ActiveDuration.demonstratesContinuousRun(activity))
        assertEquals(20L, EnduranceProgress.build(listOf(activity), "run", epoch + 612000).latest!!.durationSeconds)
        val merged = ActivityFusion.merge(listOf(publication.raw))
        assertEquals(activity.activeDuration, merged.activeDuration)
        assertEquals(activity.effortContinuity, merged.effortContinuity)
        assertEquals(activity.fieldSources["activeDuration"], merged.fieldSources["activeDuration"])
    }

    @Test fun legacySerializationAndManualClearingRemainCompatible() {
        val legacy = """{"id":"old","sport":"run","at":1000,"zone":"UTC","duration":900,"sources":[]}"""
        val old = Codec.json.decodeFromString<Activity>(legacy)
        assertNull(old.activeDuration)
        assertEquals(EffortContinuity.PAR_DEFAULT, old.effortContinuity)
        assertEquals(900L, ActiveDuration.admissibleSeconds(old))
        val measured = old.copy(activeDuration = 600, effortContinuity = EffortContinuity.PAUSES_DECLARED)
        assertEquals(measured, Codec.json.decodeFromString<Activity>(Codec.json.encodeToString(measured)))
        val manual = Source(Origin.MANUAL, "Correction synthétique", at = 2000)
        val corrected = measured.copy(activeDuration = null, fieldSources = mapOf("activeDuration" to manual), corrected = true)
        val preserved = OutdoorJournal.preserveCorrections(corrected, measured)
        assertNull(preserved.activeDuration)
        assertEquals(manual, preserved.fieldSources["activeDuration"])
        assertEquals(600L, measured.activeDuration)
    }

    @Test fun fusionCannotUpgradeAnInterruptedSourceOrHideActiveDurationConflicts() {
        fun raw(id: String, continuity: EffortContinuity, active: Long) = RawActivityObservation(id,
            Activity(id, "run", epoch, "UTC", duration = 3600, sources = emptyList(),
                activeDuration = active, effortContinuity = continuity), receivedAt = epoch)
        val merged = ActivityFusion.merge(listOf(raw("a", EffortContinuity.CONTINUOUS, 3000), raw("b", EffortContinuity.DATA_GAPS, 1000)))
        assertEquals(EffortContinuity.DATA_GAPS, merged.effortContinuity)
        assertTrue("activeDuration" in merged.conflicts)
        assertNull(ActiveDuration.admissibleSeconds(merged))
        assertFalse(ActiveDuration.demonstratesContinuousRun(merged))
    }
}
