package com.programmesport.experience.outdoor

import com.programmesport.outing.*
import org.junit.Assert.*
import org.junit.Test

class TraceBackupWordsTest {
    @Test fun restoredTraceDoesNotInventAJournalEntryOrResurrectARemovedActivity() {
        val trace=OutdoorTraceRestoreResult("synthetic",true,RestoredTraceAssociation.NONE)
        assertTrue(TraceBackupWords.restored(trace).contains("Elle n'est pas ajoutée au journal"))
        assertTrue(TraceBackupWords.restored(trace.copy(association=RestoredTraceAssociation.LINKED,activityId="a")).contains("de nouveau reliée"))
        assertTrue(TraceBackupWords.restored(trace.copy(association=RestoredTraceAssociation.REMOVED,activityId="a")).contains("elle n'y revient pas"))
        RestoredTraceAssociation.entries.forEach {
            assertEquals("Cette trace est déjà sur cet appareil : rien n'a été ajouté.",
                TraceBackupWords.restored(trace.copy(inserted=false,association=it)))
        }
    }

    @Test fun errorsDescribeTheActualRefusalWithoutAnInternalExceptionOrLocation() {
        val messages=OutdoorTraceProblem.entries.map {TraceBackupWords.failure(it,false)}
        assertEquals(5,messages.distinct().size)
        assertTrue(messages[OutdoorTraceProblem.FORMAT.ordinal].contains("n'est pas une sauvegarde"))
        assertTrue(messages[OutdoorTraceProblem.AUTHENTICATION_OR_DAMAGE.ordinal].contains("Mot de passe incorrect ou fichier endommagé"))
        assertTrue(messages[OutdoorTraceProblem.IDENTITY_CONFLICT.ordinal].contains("rien n'a été remplacé"))
        assertTrue(messages[OutdoorTraceProblem.UNVERIFIABLE_LINK.ordinal].contains("restauration refusée"))
        assertTrue(TraceBackupWords.failure(OutdoorTraceProblem.TOO_LARGE,true).contains("rien n'a été écrit"))
        assertTrue(TraceBackupWords.failure(null,false).contains("Opération non confirmée"))
    }

    @Test fun changedSourceRequiresANewReviewAndDoesNotReachTheWriter() {
        var written=false
        val error=runCatching {
            requireSameOutdoorPublication("reviewed-fingerprint","changed-fingerprint")
            written=true
        }.exceptionOrNull()
        assertTrue(error is OutdoorPublicationChanged)
        assertFalse(written)
        assertTrue(TraceBackupWords.CHANGED.contains("Rouvrez"))
        requireSameOutdoorPublication("same","same")
    }
}
