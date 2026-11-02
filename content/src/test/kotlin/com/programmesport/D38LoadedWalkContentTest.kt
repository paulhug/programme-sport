package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class D38LoadedWalkContentTest {
    @Test fun personalProtocolPinsVersionAndDoesNotClaimALevelOrPrescribeADose() {
        val p = ContentPack.load().tests.single { it.id == "loaded_walk_personal_v1" }
        assertEquals("d38-personal-loaded-walk-v1", p.version)
        assertEquals("loaded_walk_seconds", p.metric); assertEquals("s", p.unit)
        assertNull(p.guided); assertFalse(p.audioRequired)
        assertTrue(p.instruction.startsWith("Toujours le même itinéraire, dans le même sens, avec le même poids. Note ton temps et ton effort (0 à 10). On compare seulement avec tes fois précédentes."))
        for (s in listOf("Chaleur forte", "dos", "hanche", "genou", "pied")) assertTrue(s, p.instruction.contains(s))
        assertEquals(5, p.instruction.lines().drop(2).size)
        assertTrue(p.instruction.none { it == '{' || it == '}' })
    }
}
