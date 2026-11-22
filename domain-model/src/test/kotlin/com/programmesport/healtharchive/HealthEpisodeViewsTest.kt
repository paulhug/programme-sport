package com.programmesport.healtharchive

import org.junit.Assert.*
import org.junit.Test

class HealthEpisodeViewsTest {
    private fun view(id:String,vararg sources:String)=HealthEpisodeIdentity(id,sources.toList(),emptyList(),emptyList(),emptyList())
    private fun read(vararg values:HealthEpisodeIdentity)=HealthEpisodeViews.singleViews(values.toList(),{it.eventId},{it})
    @Test fun windowSubsetWithAnotherDerivedIdIsCountedOnce() {
        val complete=view("merged","samsung","garmin")
        val result=read(view("garmin-only","garmin"),complete)
        assertEquals(listOf(complete),result.values);assertFalse(result.ambiguous)
    }
    @Test fun adjacentOrSameDatedSessionsWithDifferentSourcesAreRetained() {
        val values=listOf(view("first","a"),view("second","b"))
        assertEquals(values,read(*values.toTypedArray()).values)
    }
    @Test fun PartialOverlapIsNotAnIdentityProof() {
        val result=read(view("left","a","b"),view("right","b","c"))
        assertEquals(2,result.values.size);assertTrue(result.ambiguous)
    }
    @Test fun unresolvedOrPersonallyDistinctViewsCannotBeSilentlyCollapsed() {
        val decision=EventIdentityDecision("a","b",EventIdentityKind.DISTINCT,0,emptyList(),emptyList())
        val corrected=view("complete","a","b").copy(distinct=listOf(decision))
        assertTrue(read(corrected,view("partial","a")).ambiguous)
        val unresolved=corrected.copy(distinct=emptyList(),unresolved=listOf(decision.copy(kind=EventIdentityKind.AMBIGUOUS)))
        assertEquals(2,read(unresolved,view("partial","a")).values.size)
    }
    @Test fun richestSameSourceViewWinsWithoutReorderingOtherSessions() {
        val result=HealthEpisodeViews.singleViews(listOf(view("a","a"),view("other","z"),view("a","a")),{it.eventId},{it},{if(it.eventId=="a")1 else 0})
        assertEquals(listOf("a","other"),result.values.map{it.eventId});assertFalse(result.ambiguous)
    }
}
