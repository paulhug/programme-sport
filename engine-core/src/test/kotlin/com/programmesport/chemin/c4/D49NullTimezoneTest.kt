package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import org.junit.Assert.*
import org.junit.Test

/** Same dated three-run/10km facts as D49; only the optional stored preference changes. */
class D49NullTimezoneTest {
    private fun facts():PathFacts {
        val method=D49MarathonBaseTest::class.java.getDeclaredMethod("facts").apply {isAccessible=true}
        return method.invoke(D49MarathonBaseTest()) as PathFacts
    }
    private fun zone(f:PathFacts,id:String?)=f.copy(journal=f.journal.copy(input=f.journal.input.copy(settings=f.journal.input.settings.copy(timeZoneId=id))))
    // Audit C : sans fuseau déclaré, le Chemin suit le fuseau de l'appareil (Settings.civilZone).
    @Test fun absentTimezoneRetainsExactlyTheDevicePlansSourcesAndEnvelopes() {
        val f=facts()
        val ambition=AmbitionUnderstanding.understand("Marathon de Paris en 3 h 15 l'an prochain")
        val explicit=CheminProjector.project(ambition,zone(f,java.time.ZoneId.systemDefault().id))
        val absent=CheminProjector.project(ambition,zone(f,null))
        assertTrue(explicit.sessions.any {it.plan.id.startsWith("custom-running-easy-")})
        assertEquals(explicit.sessions,absent.sessions)
        assertNull(zone(f,null).journal.input.settings.timeZoneId)
    }
    @Test fun invalidExplicitTimezoneStillRefusesAdmission() {
        val f=facts()
        val p=CheminProjector.project(AmbitionUnderstanding.understand("Courir un marathon"),f)
        val candidate=p.sessions.first {it.plan.id.startsWith("custom-running-easy-")}
        assertTrue(D49MarathonAdmission.blockers(candidate.plan,zone(f,"Not/AZone"),java.time.LocalDate.parse(candidate.envelope!!.civilDay)).isNotEmpty())
    }
}
