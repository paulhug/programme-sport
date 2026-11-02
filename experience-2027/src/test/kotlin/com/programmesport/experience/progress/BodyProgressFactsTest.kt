package com.programmesport.experience.progress

import com.programmesport.Observation
import com.programmesport.Origin
import com.programmesport.Source
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Évolution corporelle (PROGRESS-2027 §8) : le journal et l'archive Santé se lisent ensemble sans
 * fusion. Rapprochement uniquement à grandeur et unité égales ; natures dites ; sources conservées.
 */
class BodyProgressFactsTest {
    private fun observation(id: String, metric: String, value: Double, unit: String, at: Long,
                            origin: Origin, source: String = "Balance") =
        Observation(id, metric, value, unit, at, "UTC", Source(origin, source, at = at))

    @Test fun journalAndHealthJoinOnSameQuantityAndUnitOnly() {
        val journal = listOf(
            observation("j1", "weight", 82.0, "kg", 100, Origin.MANUAL),
            observation("j2", "fat_pct", 18.0, "%", 100, Origin.MEASURED, "BIA balance"),
        )
        val health = listOfNotNull(
            BodyProgressFacts.fromHealth("h1", 200, "weight", "kg", 81.4, "Montre · Health Connect", null),
            // Même métrique mais une autre unité : pas de rapprochement silencieux.
            BodyProgressFacts.fromHealth("h2", 210, "weight", "lb", 179.0, "Import", null),
            // Le taux de masse grasse Santé rejoint le taux du journal.
            BodyProgressFacts.fromHealth("h3", 220, "body_fat", "%", 17.5, "Montre · Health Connect", true),
            // L'eau en litres reste sa propre grandeur, jamais convertie en kilos.
            BodyProgressFacts.fromHealth("h4", 230, "body_water_volume", "L", 42.0, "Montre · Health Connect", null),
        )
        val all = journal.mapNotNull(BodyProgressFacts::fromJournal) + health
        val keys = BodyProgressFacts.available(all).map { it.key }
        assertTrue("weight" in keys && "fat_pct" in keys && "body_water_volume" in keys)
        assertTrue("lb" !in all.filter { it.key == "weight" }.map { it.unit })
        val weight = all.filter { it.key == "weight" }
        assertEquals(listOf("j1", "h1"), weight.map { it.id })
        // Natures distinctes, dites : saisie personnelle, import Santé, import Santé révisé.
        assertEquals("saisie personnelle", weight.first { it.id == "j1" }.natureFr)
        assertEquals("import Santé", weight.first { it.id == "h1" }.natureFr)
        assertEquals("import Santé · révisé par la source",
            all.first { it.id == "h3" }.natureFr)
        // Le pourcentage de gras Santé rejoint la clé du journal, sans fusion des valeurs.
        assertEquals(listOf("j2", "h3"), all.filter { it.key == "fat_pct" }.map { it.id })
        assertNull(BodyProgressFacts.fromHealth("h0", 0, "heart_rate", "bpm", 60.0, "x", null))
    }

    @Test fun estimatedAndCalculatedNaturesAreMarked() {
        val journal = listOf(
            observation("e1", "fat", 14.2, "kg", 10, Origin.ESTIMATED, "BIA balance"),
            observation("c1", "muscle_pct", 41.0, "%", 20, Origin.CALCULATED, "Application"),
            observation("m1", "waist", 84.0, "cm", 30, Origin.MEASURED, "Mètre"),
        )
        val all = journal.mapNotNull(BodyProgressFacts::fromJournal)
        assertTrue(all.first { it.id == "e1" }.estimated)
        assertTrue(all.first { it.id == "c1" }.calculated)
        assertEquals("estimation", all.first { it.id == "e1" }.natureFr)
        assertEquals("calcul", all.first { it.id == "c1" }.natureFr)
        assertEquals("mesure d’appareil", all.first { it.id == "m1" }.natureFr)
        // Une grandeur absente des données n'est pas proposée.
        assertTrue(BodyProgressFacts.available(all).none { it.key == "weight" })
    }
}
