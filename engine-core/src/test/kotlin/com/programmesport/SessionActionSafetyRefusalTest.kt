package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SessionActionSafetyRefusalTest {
    @Test fun currentRestrictionsAndAlertsHaveOnlyTypedFixedPublicReasons() {
        val pack = ContentPack.load()
        val exercise = pack.exercises.first { it.type == "run" }
        val step = Step("SYNTHETIC-step", exercise.id, Block.MAIN, 1, seconds = 300,
            rest = 0, instruction = "", purpose = "fixture")
        val session = Session("SYNTHETIC-session", Plan("SYNTHETIC-plan", "SYNTHETIC", "run", listOf(step)), 1000L, step.id)
        val action = Action("SYNTHETIC-action", session.id, ActionKind.VALIDATE, 1000L, 0, "SYNTHETIC")
        val pain = Pain("SYNTHETIC-pain", exercise.zones.first(), "gauche", 3, 1L, "SYNTHETIC", setOf("no_run"))
        val restriction = assertThrows(SessionActionSafety.Refusal::class.java) {
            SessionActionSafety.check(session, action, listOf(pain), pack)
        }
        assertEquals(SessionActionSafety.Reason.ACTIVE_RESTRICTION, restriction.reason)
        assertEquals("Restriction active : passer cette étape ou terminer la séance.", restriction.message)
        val alert = assertThrows(SessionActionSafety.Refusal::class.java) {
            SessionActionSafety.check(session, action.copy(kind = ActionKind.RESUME), listOf(pain.copy(redFlag = true)), pack)
        }
        assertEquals(SessionActionSafety.Reason.ACTIVE_ALERT, alert.reason)
        assertEquals("Effort interrompu : signal d’alerte actif. En urgence : 15 ou 112.", alert.message)
        SessionActionSafety.check(session, action, listOf(pain.copy(status = "resolved")), pack)
        assertEquals(setOf("no_run"), pain.rules)
        assertTrue(session.actual.isEmpty())
    }
}
