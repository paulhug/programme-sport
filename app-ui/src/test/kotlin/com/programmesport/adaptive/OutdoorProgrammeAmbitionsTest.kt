package com.programmesport.adaptive

import com.programmesport.*
import com.programmesport.outing.OutdoorKind
import com.programmesport.programme.ProgramProgress
import com.programmesport.programme.ProgramSheet
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class OutdoorProgrammeAmbitionsTest {
    private fun goal(suffix: String, name: String, status: GoalStatus = GoalStatus.ACTIVE) = Goal(
        "ambition-00000000-0000-0000-0000-${suffix.padStart(12, '0')}", name, null, "free", null, "", 1.0,
        null, status, 0, 0)

    @Test fun onlyAnActiveCanonicalRunningAmbitionIsOfferedForARun() {
        val running = goal("1", "Courir un 10 km en 45 min")
        val paused = goal("2", "Courir un marathon", GoalStatus.PAUSED)
        val strength = goal("3", "Faire 20 tractions")
        val walking = goal("4", "Marcher chaque jour")
        val historical = running.copy(id = "old-free-goal")
        assertEquals(listOf(running), OutdoorProgrammeAmbitions.compatible(listOf(running, paused, strength, walking, historical), OutdoorKind.RUN))
        assertTrue(OutdoorProgrammeAmbitions.compatible(listOf(running), OutdoorKind.BIKE).isEmpty())
    }

    @Test fun measuredWeightCannotUseTheSportsNarrationConsent() {
        fun bind(kind: ProgramSheet.Kind) = ProgramProgressBinding.read(listOf(
            ProgramProgress.Reading(ProgramSheet.Goal(kind, "Repère"), emptyList(), "Tendance", "Estimation", emptyList())), ZoneId.of("UTC")).single()
        val deniedHealth = NarrationPolicy(online = true, health = false)
        assertFalse(deniedHealth.allows(bind(ProgramSheet.Kind.BODY_WEIGHT).narrationScene))
        assertTrue(deniedHealth.allows(bind(ProgramSheet.Kind.LIFT).narrationScene))
        assertTrue(NarrationPolicy(online = true, health = true).allows(bind(ProgramSheet.Kind.BODY_WEIGHT).narrationScene))
    }
}
