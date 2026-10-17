package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class OutdoorJournalContractTest {
    private fun recorded(qualified:Boolean)=Activity("outdoor-synthetic","run",1000,"UTC",duration=60,distanceM=100.0,
        sources=listOf(Source(Origin.MEASURED,if(qualified) OutdoorJournal.SOURCE else OutdoorJournal.INCOMPLETE_SOURCE,"outdoor:synthetic",1000)),
        state=if(qualified) ActivityState.COMPLETED else ActivityState.PARTIAL,
        reviewState=if(qualified) ReviewState.VERIFIED else ReviewState.TO_REVIEW)
    @Test fun fusionCannotTurnAnUnqualifiedGpsSourceIntoAProgressReference() {
        val partial=recorded(false)
        val merged=ActivityFusion.merge(listOf(RawActivityObservation("outdoor:synthetic",partial,receivedAt=1000)))
        // Existing fusion deliberately derives review from numerical conflicts only. Its rules stay unchanged.
        assertEquals(ReviewState.VERIFIED,merged.reviewState)
        assertTrue(ActivityFacts.outdoorNeedsReview(merged));assertFalse(ActivityFacts.isTrainingInput(merged))
        val progress=EnduranceProgress.build(listOf(merged),"run",2000)
        assertTrue(progress.latest!!.reviewRequired);assertNull(progress.longest);assertNull(progress.fastestRecent)
    }
    @Test fun ordinaryPartialStrengthSetsAndVerifiedGpsKeepTheirExistingSemantics() {
        val strength=Activity("strength","strength",1000,"UTC",sources=emptyList(),state=ActivityState.PARTIAL)
        assertTrue(ActivityFacts.setsAreFacts(strength));assertTrue(ActivityFacts.isTrainingInput(strength))
        assertTrue(ActivityFacts.isTrainingInput(recorded(true)))
        assertFalse(ActivityFacts.isTrainingInput(recorded(true).copy(reviewState=ReviewState.TO_REVIEW)))
    }
    @Test fun legacyValidatedManualCorrectionKeepsAnExplicitlyClearedValueUnknown() {
        val original=recorded(true)
        val manual=Source(Origin.MANUAL,"correction manuelle",at=2000)
        val corrected=original.copy(duration=null,corrected=true,fieldSources=mapOf("duration" to manual))
        val raw=RawActivityObservation("outdoor:synthetic",original,receivedAt=1000)
        val merged=ActivityFusion.merge(listOf(RawActivityObservation("canonical:${corrected.id}",corrected,receivedAt=1000),raw),preferFirst=true)
        assertEquals(60L,merged.duration) // Existing engine rules stay unchanged.
        val safe=OutdoorJournal.preserveCorrections(corrected,merged)
        assertNull(safe.duration);assertEquals(manual,safe.fieldSources["duration"]);assertTrue(safe.corrected)
        assertEquals(60L,raw.activity.duration)
    }

    @Test fun associationHasValidatedIdentityAndSurvivesTheExistingBackupFormatWithoutCoordinates() {
        val link=OutdoorActivityLink("synthetic","outdoor:synthetic","activity","a".repeat(64),1000,true)
        val payload=kotlinx.serialization.json.Json.encodeToString(OutdoorActivityLink.serializer(),link)
        val entry=Entry("event","synthetic","outdoor_activity_link",1000,1000,"UTC",payload,null,false)
        assertTrue(Journal.validate(listOf(entry)).isEmpty())
        val backup=Backup(Versions.DB,1000,listOf(entry))
        val serialized=kotlinx.serialization.json.Json.encodeToString(Backup.serializer(),backup)
        assertEquals(backup,Journal.inspect(serialized))
        assertTrue(Journal.validate(listOf(entry.copy(entity="wrong"))).isNotEmpty())
    }
}
