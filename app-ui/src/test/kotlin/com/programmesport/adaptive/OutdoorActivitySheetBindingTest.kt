package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.experience.journal.*
import org.junit.Assert.*
import org.junit.Test

class OutdoorActivitySheetBindingTest {
    private val gps=Source(Origin.MEASURED,"Nom quelconque","outdoor:SYNTHETIC",1L)
    private fun activity()=Activity("SYNTHETIC-activity","run",1L,"Europe/Paris",duration=120L,distanceM=80.0,
        sources=listOf(gps),fieldSources=mapOf("sport" to gps,"distanceM" to gps,"duration" to gps),
        effortContinuity=EffortContinuity.DATA_GAPS)
    @Test fun sourcesAreIdentifiedByTheirIdentityAndNeverByTheirDisplayName() {
        val a=activity()
        assertEquals("SYNTHETIC",outdoorTraceIdentity(a))
        val scene=outdoorActivitySheet(a,null,TraceState2027.ABSENT,false)
        assertTrue(scene.provenanceFr.contains("Distance · trace GPS"))
        assertTrue(scene.provenanceFr.contains("Type · votre choix"))
        val renamed=a.copy(sources=listOf(gps.copy(name="Un autre titre")),fieldSources=a.fieldSources.mapValues { it.value.copy(name="Un autre titre") })
        assertEquals(scene,outdoorActivitySheet(renamed,null,TraceState2027.ABSENT,false))
    }
    @Test fun conflictingOutdoorIdentitiesNeverSelectAnArbitraryTrace() {
        val a=activity().copy(sources=listOf(gps,gps.copy(recordId="outdoor:OTHER")))
        assertNull(outdoorTraceIdentity(a))
    }
    @Test fun manualCorrectionKeepsItsOwnProvenanceAndNeverBecomesAMeasuredDistance() {
        val a=activity().copy(distanceM=100.0,corrected=true,fieldSources=mapOf("distanceM" to Source(Origin.MANUAL,"Déclaration",at=2)))
        val scene=outdoorActivitySheet(a,null,TraceState2027.PRESENT,true)
        assertEquals("Distance",scene.distanceLabelFr)
        assertEquals("Corrigée après enregistrement",scene.correctedFr)
        assertEquals(listOf("Distance · saisie manuelle"),scene.provenanceFr)
        assertEquals(100.0,a.distanceM!!,0.0)
    }
    @Test fun absenceOfTraceNeverClaimsDeletionAndUnqualifiedDoesNotBecomeAConflict() {
        val a=activity().copy(reviewState=ReviewState.TO_REVIEW)
        val link=OutdoorActivityLink("SYNTHETIC","outdoor:SYNTHETIC",a.id,"fingerprint",2,false)
        val scene=outdoorActivitySheet(a,link,TraceState2027.ABSENT,true)
        assertEquals(JournalStatusKind2027.NOT_RETAINED,scene.status.kind)
        assertFalse(scene.status.alert)
        assertEquals(JournalStatus.OTHER_SENTENCE_FR,scene.status.sentenceFr)
        assertTrue(scene.trace!!.noteFr!!.contains("pas encore restaurée"))
        assertFalse(scene.trace!!.noteFr!!.contains("définitivement"))
        assertEquals(ActivityDurations.Case.DATA_GAPS,activityDurationCase(a))
    }
    @Test fun aRealConflictHasPriorityAndOldDurationsRemainUndocumented() {
        val a=activity().copy(effortContinuity=EffortContinuity.PAR_DEFAULT,conflicts=mapOf("distanceM" to listOf(80.0,100.0)))
        assertEquals(ActivityDurations.Case.UNDOCUMENTED,activityDurationCase(a))
        val scene=outdoorActivitySheet(a,null,TraceState2027.UNREADABLE,true)
        assertEquals(JournalStatusKind2027.TO_REVIEW,scene.status.kind)
        assertTrue(scene.status.alert)
        assertNull(scene.trace!!.intent)
        assertEquals(120L,a.duration)
    }
}
