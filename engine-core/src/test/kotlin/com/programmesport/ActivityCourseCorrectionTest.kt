package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ActivityCourseCorrectionTest {
    private val manual = Source(Origin.MANUAL, "Choix du cours", at = 2000)
    private val imported = Source(Origin.IMPORTED, "Fichier", at = 1000)
    private val ref = ActivityCourseRef("club", 0)
    private val old = Activity("a", "swim", 1000, "UTC", duration = 3300, sources = listOf(imported), activeDuration = 3200)

    @Test fun aManualAssociationAndItsRemovalPreserveSourceFactsAndSurviveReimport() {
        val proposed = old.copy(course = ref, sources = old.sources + manual)
        val linked = ActivityFormCorrection.apply(old, proposed, setOf("course"))
        assertEquals(ref, linked.course); assertEquals(old.activeDuration, linked.activeDuration)
        assertEquals(Origin.MANUAL, linked.fieldSources["course"]?.origin)
        val raw = RawActivityObservation("file", old, receivedAt = 3000)
        val merged = ActivityFusion.merge(listOf(RawActivityObservation("canonical:a", linked, receivedAt = 2000), raw), preferFirst = true)
        assertEquals(ref, merged.course)
        val cleared = ActivityFormCorrection.apply(linked, proposed.copy(course = null), setOf("course"))
        val again = ActivityFusion.merge(listOf(RawActivityObservation("canonical:a", cleared, receivedAt = 4000), raw), preferFirst = true)
        assertNull(again.course); assertEquals(Origin.MANUAL, again.fieldSources["course"]?.origin)
        assertEquals(old.activeDuration, again.activeDuration)
    }

    @Test fun rawImportedReferencesNeverBecomeAVoluntaryAssociation() {
        val raw = old.copy(course = ref)
        val merged = ActivityFusion.merge(listOf(RawActivityObservation("file", raw, receivedAt = 1000)))
        assertNull(merged.course)
    }

    @Test fun theCurrentCanonicalRemovalWinsOverAnOlderObservationEvenAfterClockRollback() {
        val linked = old.copy(course = ref, fieldSources = mapOf("course" to manual))
        val earlierClock = manual.copy(at = 500)
        val cleared = ActivityFormCorrection.apply(linked, linked.copy(course = null, sources = linked.sources + earlierClock), setOf("course"))
        val merged = ActivityFusion.merge(listOf(
            RawActivityObservation("canonical:a", cleared, receivedAt = 500),
            RawActivityObservation("manual:old-observation", linked, receivedAt = 2000)), preferFirst = true)
        assertNull("The canonical correction, not a source timestamp, owns the voluntary choice", merged.course)
    }
}
