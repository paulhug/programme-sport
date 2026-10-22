package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class LocalSpeechArbiterTest {
    @Test fun navigationPreemptsTrainingAndStaleCompletionCannotReleaseItsTurn() {
        val a=LocalSpeechArbiter()
        val training=a.offer("training",LocalSpeechArbiter.TRAINING,"Huit répétitions",100)!!
        val turn=a.offer("outdoor",LocalSpeechArbiter.OUTDOOR,"Tournez à droite",200)!!
        assertFalse(a.finish(training))
        assertFalse(a.stop("training"))
        assertNull(a.offer("training",LocalSpeechArbiter.TRAINING,"Six répétitions",300))
        assertEquals(turn,a.current)
        assertTrue(a.finish(turn))
        assertNull(a.current)
        assertNotNull(a.offer("training",LocalSpeechArbiter.TRAINING,"Nouvelle étape",400))
    }
    @Test fun lossOfFocusOrPauseDiscardsSpeechAndNeverReplaysOnResume() {
        val a=LocalSpeechArbiter()
        val old=a.offer("training",10,"Ancienne dose",100)!!
        assertFalse(a.fresh(old,5101))
        a.interrupt()
        assertFalse(a.fresh(old,200))
        assertNull(a.current)
        val next=a.offer("training",10,"Dose corrigée",300)!!
        assertFalse(a.finish(old))
        assertTrue(a.fresh(next,400))
        assertTrue(a.stop("training"))
        assertFalse(a.fresh(next,400))
    }
    @Test fun latestCueReplacesOnlyAnEqualOrLowerPriorityTurnWithoutABacklog() {
        val a=LocalSpeechArbiter()
        val old=a.offer("outdoor",20,"Ancien virage",100)!!
        val critical=a.offer("outdoor",30,"Écart au parcours",200)!!
        assertNull(a.offer("training",10,"Repos",300))
        assertEquals(critical,a.current)
        a.stop("outdoor")
        assertNull(a.current)
        assertFalse(a.fresh(old,400)) // No older cue resurfaces after the critical one ends.
    }
    @Test fun competingTrainingClientsDoNotCutEachOtherOffAtEqualPriority() {
        val a=LocalSpeechArbiter()
        val active=a.offer("session",10,"Allure de la séance",100)!!
        assertNull(a.offer("opponent",10,"Passage mesuré",200))
        assertEquals(active,a.current)
        a.finish(active)
        assertNotNull(a.offer("opponent",10,"Nouveau passage",300))
    }
}
