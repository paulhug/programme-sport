package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class D38LoadedWalkContentTest {
    @Test fun personalProtocolPinsVersionAndDoesNotClaimALevelOrPrescribeADose() {
        val p = ContentPack.load().tests.single { it.id == "loaded_walk_personal_v1" }
        assertEquals("d38-personal-loaded-walk-v1", p.version)
        assertEquals("loaded_walk_seconds", p.metric); assertEquals("s", p.unit)
        assertNull(p.guided); assertFalse(p.audioRequired)
        for (s in listOf("même itinéraire", "même charge", "ressenti", "ni niveau ni percentile", "aucune dose", "chaleur forte", "dos", "hanche", "genou", "pied")) assertTrue(s, p.instruction.contains(s))
        assertTrue(p.warmup.contains("aucune sortie ni aucun volume"))
    }
}
