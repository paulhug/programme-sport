package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class ActivityFusionTest {
    private val now=1_800_000_000_000L
    private fun raw(id:String,at:Long=now,distance:Double?=5000.0,duration:Long?=1500,rpe:Double?=null,origin:Origin=Origin.IMPORTED,record:String?=id)=
        RawActivityObservation(id,Activity("a-$id","run",at,"UTC",duration,distance,rpe,sources=listOf(Source(origin,id,record,at))),receivedAt=now)

    @Test fun `successive reconciliation keeps field provenance conflicts and lineage`() {
        val watch=raw("watch",origin=Origin.MEASURED)
        val assistant=raw("assistant",rpe=9.0,origin=Origin.ASSISTANT)
        val merged=ActivityFusion.merge(listOf(watch,assistant))
        val next=ActivityFusion.merge(listOf(RawActivityObservation("canonical:watch",merged,receivedAt=now),raw("next")))
        assertEquals(Origin.ASSISTANT,next.fieldSources.getValue("rpe").origin)
        assertTrue(next.rawObservationIds.containsAll(setOf("watch","assistant","next")))
        val conflicted=merged.copy(conflicts=mapOf("duration" to listOf(1500.0,1900.0)),reviewState=ReviewState.TO_REVIEW)
        val retained=ActivityFusion.merge(listOf(RawActivityObservation("canonical:watch",conflicted,receivedAt=now),raw("next")))
        assertEquals(ReviewState.TO_REVIEW,retained.reviewState)
        assertEquals(listOf(1500.0,1900.0),retained.conflicts["duration"])
    }

    @Test fun `same five km from three relays becomes one canonical activity`() {
        val result=ActivityFusion.reconcile(listOf(raw("samsung",record="sensor-1"),raw("health",distance=5020.0),raw("strava",duration=1510)))
        assertEquals(1,result.canonical.size)
        assertEquals(3,result.canonical.single().rawObservationIds.size)
        assertTrue(result.canonical.single().distanceM in setOf(5000.0,5020.0))
    }

    @Test fun `two distinct runs the same day remain distinct`() {
        val result=ActivityFusion.reconcile(listOf(raw("morning"),raw("evening",at=now+6*60*60*1000)))
        assertEquals(2,result.canonical.size)
    }

    @Test fun `assistant enriches an imported activity without duplicating it`() {
        val result=ActivityFusion.reconcile(listOf(raw("watch"),raw("assistant",rpe=9.0,origin=Origin.ASSISTANT,record=null)))
        assertEquals(1,result.canonical.size)
        assertEquals(9.0,result.canonical.single().rpe!!,0.0)
        assertEquals(2,result.canonical.single().sources.size)
    }

    @Test fun `conflicting copies with the same external id are never averaged`() {
        val result=ActivityFusion.reconcile(listOf(raw("one",distance=5000.0,record="same"),raw("two",distance=5800.0,record="same")))
        val activity=result.canonical.single()
        assertEquals(ReviewState.TO_REVIEW,activity.reviewState)
        assertTrue(activity.distanceM==5000.0 || activity.distanceM==5800.0)
        assertNotEquals(5400.0,activity.distanceM!!,0.0)
        assertEquals(listOf(5000.0,5800.0),activity.conflicts["distanceM"])
    }

    @Test fun `human arbitration keeps lineage and marks the activity verified`() {
        val conflicted=ActivityFusion.reconcile(listOf(raw("one",distance=5000.0,record="same"),raw("two",distance=5800.0,record="same"))).canonical.single()
        val resolved=ActivityFusion.resolveConflict(conflicted,"distanceM",5800.0,now+1)
        assertEquals(5800.0,resolved.distanceM!!,0.0)
        assertEquals(ReviewState.VERIFIED,resolved.reviewState)
        assertEquals(setOf("one","two"),resolved.rawObservationIds)
        assertEquals(Origin.MANUAL,resolved.fieldSources.getValue("distanceM").origin)
    }

    @Test fun `explicit link can retain incompatible raw values for review`() {
        val manual=raw("manual",duration=1200,origin=Origin.MANUAL,record=null)
        val health=raw("health",duration=1800,origin=Origin.IMPORTED,record="health-1")
        assertFalse(ActivityFusion.compatible(manual,health))
        val linked=ActivityFusion.merge(listOf(manual,health),preferFirst=true)
        assertEquals(1200L,linked.duration)
        assertEquals(ReviewState.TO_REVIEW,linked.reviewState)
        assertEquals(listOf(1200.0,1800.0),linked.conflicts["duration"])
    }
}
