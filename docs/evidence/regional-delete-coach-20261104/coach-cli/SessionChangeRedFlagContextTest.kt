package com.programmesport.adaptive

import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test

/** Same canonical pain, only its alert flag changes; the displayed proposal must become stale. */
class SessionChangeRedFlagContextTest {
    @Test fun anExistingPainBecomingAnAlertInvalidatesTheDisplayedSessionContext() {
        val now = 1_800_000_000_000L
        val pain = Pain("SYNTHETIC-alert", "main", "central", 1, now - 60_000,
            "SYNTHETIC", emptySet(), until = now + 86_400_000)
        val facts = OnDemandLocalFacts(pain = listOf(pain), settings = Settings(easyPace = 390))
        val flagged = facts.copy(pain = listOf(pain.copy(redFlag = true)))
        val pack = ContentPack.load()
        val before = SessionChange.consult(pack, facts, now, SessionKind.RUN, 30, false,
            runKind = RunSessionsOnDemand.Kind.EASY)
        val after = SessionChange.consult(pack, flagged, now, SessionKind.RUN, 30, false,
            runKind = RunSessionsOnDemand.Kind.EASY)
        assertTrue(before.blockers.joinToString(), before.canAccept)
        assertFalse("The unchanged engine must refuse an alert", after.canAccept)
        assertTrue(after.blockers.any { it.contains("signe d'alerte") })
        assertNotEquals("The shown preview must be invalidated when the existing pain becomes an alert",
            sessionContextFingerprint(facts, false), sessionContextFingerprint(flagged, false))
    }
}
