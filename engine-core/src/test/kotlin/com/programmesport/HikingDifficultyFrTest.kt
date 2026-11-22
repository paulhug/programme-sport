package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class HikingDifficultyFrTest {
    @Test fun `hiking trail is easy`() {
        assertEquals("Facile (sentier)", HikingDifficultyFr.fromSacScale("hiking"))
    }

    @Test fun `alpine hiking requires experience`() {
        assertEquals("Alpin (expérience requise)", HikingDifficultyFr.fromSacScale("alpine_hiking"))
        assertEquals("Montagne (pied sûr)", HikingDifficultyFr.fromSacScale("mountain_hiking"))
        assertEquals("Montagne exigeante", HikingDifficultyFr.fromSacScale("demanding_mountain_hiking"))
        assertEquals("Alpin exigeant", HikingDifficultyFr.fromSacScale("demanding_alpine_hiking"))
        assertEquals("Alpin difficile", HikingDifficultyFr.fromSacScale("difficult_alpine_hiking"))
    }

    @Test fun `unknown or null scale returns null`() {
        assertNull(HikingDifficultyFr.fromSacScale("scrambling"))
        assertNull(HikingDifficultyFr.fromSacScale(null))
    }
}
