package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class AssistantLinksTest {
    @Test fun onlyLinksFromTheTurnSourcesArePublished() {
        val sources = "Boucles de la Citadelle — https://parcdelacitadelle.lille.fr/courir"
        val text = "Voir https://parcdelacitadelle.lille.fr/courir. Et aussi https://invente.example/boucle, ou (https://autre.test/x)."
        assertEquals("Voir https://parcdelacitadelle.lille.fr/courir. Et aussi ${AssistantLinks.REMOVED}, ou (${AssistantLinks.REMOVED}).",
            AssistantLinks.scrub(text, sources))
        assertEquals("Sans lien.", AssistantLinks.scrub("Sans lien.", ""))
    }
}
