package com.programmesport.chemin.c4

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c6.AmbitionAdoption
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

/**
 * Audit bêta, suspicion C : sans fuseau déclaré, le Chemin raisonne dans le fuseau de l'appareil,
 * comme Aujourd'hui, le widget et l'assistant — jamais en UTC implicite.
 */
class AmbitionUndeclaredZoneTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L

    @Test fun anUndeclaredZoneFollowsTheDevice() {
        val previous = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
        try {
            val settings = Settings()
            assertEquals(null, settings.timeZoneId)
            assertEquals("America/Los_Angeles", settings.civilZone().id)
            val heads = listOf(Entry("SYNTHETIC-settings", "preferences", "settings", now - 1000, now - 1000, "UTC",
                Codec.json.encodeToString(settings)))
            val ambition = AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation.")
            val project = CheminProjector.project(ambition, AmbitionAdoption.facts(pack, heads, now))
            assertEquals("America/Los_Angeles", project.capacities.zoneId)
        } finally { TimeZone.setDefault(previous) }
    }
}
