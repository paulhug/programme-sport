package com.programmesport.experience.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TraceDeletionReceptionTest {
    @Test fun anUnlinkedOutingWarnsAboutDistanceDurationAndTraceAndOffersJournalFirst() {
        val s = TraceDeletion.of(JournalLink2027.NOT_IN_JOURNAL)
        assertEquals("Supprimer la sortie", s.buttonFr)
        assertTrue(s.bodyFr.contains("distance, durée et trace GPS"))
        assertTrue(s.bodyFr.contains("pas dans votre journal"))
        assertEquals("Ajouter d'abord au journal sportif", s.addFirstFr)
        assertEquals("Annuler", s.cancelFr)
    }
    @Test fun aLinkedActivityStaysInTheJournalWhenItsTraceIsDeleted() {
        val s = TraceDeletion.of(JournalLink2027.IN_JOURNAL)
        assertEquals("Supprimer la trace GPS", s.buttonFr)
        assertTrue(s.bodyFr.contains("Votre activité reste au journal"))
        assertTrue(s.bodyFr.contains("Trace GPS absente de cet appareil"))
        assertEquals(null, s.addFirstFr)
    }
    @Test fun anAlreadyRemovedActivityIsNeverSilentlyAddedBackOrPromisedPermanentDeletion() {
        val s = TraceDeletion.of(JournalLink2027.REMOVED)
        assertTrue(s.bodyFr.contains("n'est plus dans votre journal"))
        assertEquals(null, s.addFirstFr)
        JournalLink2027.entries.forEach {
            val scene = TraceDeletion.of(it)
            assertFalse(scene.bodyFr.contains("définitivement"))
            assertFalse(scene.confirmFr.isBlank())
        }
    }
}
