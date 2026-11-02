package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class FieldGuidesTest {
    @Test fun questionsFindTheRightGuide() {
        assertEquals("eau", FieldGuides.search("comment filtrer l'eau d'un torrent ?").first().id)
        assertEquals("feu", FieldGuides.search("allumer un feu au bivouac").first().id)
        assertEquals("orientation", FieldGuides.search("je suis perdu, comment me repérer").first().id)
        assertEquals("orage", FieldGuides.search("Orage en montagne").first().id)
        assertEquals("tiques", FieldGuides.search("j'ai une tique").first().id)
        assertTrue(FieldGuides.search("xyz").isEmpty())
    }

    @Test fun everyGuideIsSourcedAndPointsToEmergencies() {
        assertTrue(FieldGuides.all.size >= 10)
        assertEquals(FieldGuides.all.size, FieldGuides.all.map { it.id }.distinct().size)
        FieldGuides.all.forEach { g ->
            assertTrue(g.id, g.sourcesFr.isNotBlank() && g.sections.isNotEmpty() && g.sections.all { it.points.isNotEmpty() })
            assertTrue(g.id, FieldGuides.textFr(g).contains("112"))
        }
    }

    @Test fun safetyFactsStayExact() {
        val water = FieldGuides.textFr(FieldGuides.byId("eau")!!)
        assertTrue(water.contains("1 minute") && water.contains("3 minutes au-dessus de 2 000 m"))
        assertTrue(water.contains("pas les virus"))
        assertTrue(FieldGuides.textFr(FieldGuides.byId("feu")!!).contains("Dans le doute, pas de feu"))
    }

    @Test fun commonWordsCallNoGuide() {
        assertTrue(FieldGuides.search("Quelle est la capitale de l'Irlande ?").isEmpty())
        assertNull(FieldGuides.forOfflineQuestion("Quelle est la capitale de l'Irlande ?"))
        assertEquals("eau", FieldGuides.forOfflineQuestion("Comment rendre l'eau d'un torrent buvable ?")?.id)
        assertEquals("orage", FieldGuides.forOfflineQuestion("Il y a de l'orage, que faire ?")?.id)
    }
}

