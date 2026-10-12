package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The first test is the sentence the 0.37 recette used to describe the division of labour
 * between the two engines. Before this module it produced a single pain report (`hanche`): the
 * left shoulder was silently dropped, and the request to train anyway was not represented at
 * all — so the engine would have adapted around the hip while happily programming the shoulder.
 */
class PainPhrasesTest {

    @Test fun `the recette sentence yields both zones and the request to train anyway`() {
        val statement = PainPhrases.parse(
            "J'ai mal à la hanche et à l'épaule gauche mais j'aimerais quand même m'entraîner aujourd'hui."
        )
        assertEquals(
            listOf(PainMention("hanche", "unknown"), PainMention("epaule", "gauche")),
            statement.mentions,
        )
        assertTrue(statement.wantsToTrainAnyway)
        assertTrue(statement.sameDay)
    }

    @Test fun `an enumeration separated by commas is read in full`() {
        val statement = PainPhrases.parse("Douleur au genou droit, à la cheville et au mollet.")
        assertEquals(listOf("genou", "cheville", "mollet"), statement.mentions.map { it.zone })
        assertEquals("droit", statement.mentions.first().side)
    }

    @Test fun `words after "mais" are not read as more painful zones`() {
        val statement = PainPhrases.parse("J'ai mal au dos mais je veux travailler les épaules.")
        assertEquals(listOf("dos"), statement.mentions.map { it.zone })
    }

    @Test fun `a denial is still not a pain report`() {
        assertTrue(PainPhrases.parse("Je n'ai plus mal au genou.").mentions.isEmpty())
        assertTrue(PainPhrases.parse("Aucune douleur à l'épaule.").mentions.isEmpty())
    }

    @Test fun `a recalled past injury is not a current constraint`() {
        assertTrue(PainPhrases.parse("Mon ancienne douleur au genou est oubliée.").mentions.isEmpty())
    }

    @Test fun `intensity given once applies to the statement`() {
        val statement = PainPhrases.parse("Douleur à l'épaule droite 7/10.")
        assertEquals(7, statement.mentions.single().intensity)
    }

    @Test fun `synonyms and plurals reach the canonical zone`() {
        assertEquals(listOf("nuque"), PainPhrases.parse("J'ai mal au cou.").mentions.map { it.zone })
        assertEquals(listOf("dos"), PainPhrases.parse("Douleur aux lombaires.").mentions.map { it.zone })
        assertEquals(listOf("genou"), PainPhrases.parse("Mal aux genoux.").mentions.map { it.zone })
    }

    @Test fun `a zone is never invented from an unrelated noun`() {
        val statement = PainPhrases.parse("J'ai mal à la motivation et à l'organisation.")
        assertTrue(statement.mentions.isEmpty())
    }

    @Test fun `wanting to train without any reported pain is not an adaptation request`() {
        val statement = PainPhrases.parse("J'aimerais m'entraîner aujourd'hui.")
        assertTrue(statement.mentions.isEmpty())
        assertFalse(statement.wantsToTrainAnyway)
    }

    @Test fun `reporting pain without asking for a session is not an adaptation request`() {
        val statement = PainPhrases.parse("J'ai mal à la cheville droite.")
        assertEquals(listOf("cheville"), statement.mentions.map { it.zone })
        assertFalse(statement.wantsToTrainAnyway)
    }

    @Test fun `the same zone and side is never reported twice`() {
        val statement = PainPhrases.parse("Douleur au genou droit et au genou droit.")
        assertEquals(1, statement.mentions.size)
    }

    @Test fun `left and right of the same zone stay distinct constraints`() {
        val statement = PainPhrases.parse("Douleur au genou droit et au genou gauche.")
        assertEquals(listOf("droit", "gauche"), statement.mentions.map { it.side })
    }

    // `zoneOf` est le vocabulaire que le moteur deterministe impose aussi aux appels d'outil du
    // modele : une zone hors de BodyLocation est ecrite mais ne se retrouve jamais, puisque la
    // silhouette, les zones adjacentes et les libelles sont tous indexes sur ces cles.

    @Test fun `accents and plurals resolve to the canonical zone`() {
        assertEquals("epaule", PainPhrases.zoneOf("épaule"))
        assertEquals("epaule", PainPhrases.zoneOf("Épaules"))
        assertEquals("cheville", PainPhrases.zoneOf("pieds"))
    }

    @Test fun `an article or a short phrase does not prevent resolution`() {
        assertEquals("genou", PainPhrases.zoneOf("le genou"))
        assertEquals("dos", PainPhrases.zoneOf("bas du dos"))
    }

    @Test fun `every canonical zone resolves to itself`() {
        BodyLocation.zones.keys.forEach { assertEquals(it, PainPhrases.zoneOf(it)) }
    }

    @Test fun `a word that names no zone is refused rather than invented`() {
        assertNull(PainPhrases.zoneOf("unknown"))
        assertNull(PainPhrases.zoneOf("moral"))
        assertNull(PainPhrases.zoneOf(""))
    }
}
