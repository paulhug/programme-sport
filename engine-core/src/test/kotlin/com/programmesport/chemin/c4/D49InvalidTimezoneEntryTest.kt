package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import org.junit.Assert.*
import org.junit.Test

class D49InvalidTimezoneEntryTest {
    @Test fun invalidStoredTimezoneRefusesAtTheRealProjectorInsteadOfThrowingOrUsingUtc() {
        val method=D49MarathonBaseTest::class.java.getDeclaredMethod("facts").apply {isAccessible=true}
        val original=method.invoke(D49MarathonBaseTest()) as PathFacts
        val input=original.journal.input
        val invalid=original.copy(journal=original.journal.copy(input=input.copy(settings=input.settings.copy(timeZoneId="Not/AZone"))))
        val p=CheminProjector.project(AmbitionUnderstanding.understand("Marathon de Paris en 3 h 15 l'an prochain"),invalid)
        assertTrue("An invalid explicit zone must not produce admitted sessions",p.sessions.isEmpty())
        assertTrue("The refusal must expose the unknown civil zone",(p.reasonsFr+p.coverage.flatMap {it.reasonsFr}).any {it.contains("fuseau",true)})
        val measured=p.capacities.states.single {it.selection.capacityId=="energy.aerobic_base"}
        assertEquals(CapacityNature.UNKNOWN,measured.nature)
        assertNull(measured.value)
        assertEquals(original.canonicalRevision,p.canonicalRevision)
        assertFalse(p.writes)
        assertTrue(p.chapters.isEmpty())
        assertEquals("Not/AZone",invalid.journal.input.settings.timeZoneId)
    }
}
