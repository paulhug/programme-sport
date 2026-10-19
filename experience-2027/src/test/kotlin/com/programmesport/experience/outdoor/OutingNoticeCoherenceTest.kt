package com.programmesport.experience.outdoor

import com.programmesport.OutdoorLocationStatus
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * L-CL-29 — une sortie en cours se dit de la même façon partout : la notification (#126, `OutingNotification.Kind`), la
 * barre de reprise, l'avis de la carte et la page. Faits SYNTHÉTIQUES.
 */
class OutingNoticeCoherenceTest {
    private val zone = ZoneId.of("Europe/Paris")
    private val now = Instant.parse("2026-10-18T09:30:00Z").toEpochMilli()
    private val lastAt = Instant.parse("2026-10-18T08:42:00Z").toEpochMilli()
    private fun rec(phase: OutdoorRecordingPhase2027, notice: OutingNoticeKind2027? = null, silenceS: Long? = 2) =
        OutingRecordingInput2027(phase, 2_400.0, 18 * 60_000L, lastAt, OutdoorLocationStatus.ACTIVE, silenceS, notice)

    @Test fun sixtySecondsExactlyIsNotLostAnywhereAndSixtyOneIs() {
        // Même seuil que le guidage (> 60 000 ms) et la notification (LOST_AFTER_MS) : 60 s pile ne suffisent pas.
        assertNull(OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, silenceS = 60), now, zone)!!.signalFr)
        assertEquals("Sortie en cours · 2,4 km · 18 min", OutingRecording.badge(rec(OutdoorRecordingPhase2027.RECORDING, silenceS = 60), now, zone)!!.lineFr)
        assertEquals("Signal GPS perdu · dernière position il y a 1 min", OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, silenceS = 61), now, zone)!!.signalFr)
        assertEquals("Sortie en cours · 2,4 km · signal GPS perdu", OutingRecording.badge(rec(OutdoorRecordingPhase2027.RECORDING, silenceS = 61), now, zone)!!.lineFr)
    }

    @Test fun theNotificationCardIsTheSingleSourceForSignalAndAccuracy() {
        // La carte dit « signal perdu » alors que l'horloge de l'écran n'en est qu'à 59 s : l'écran suit la carte.
        val lost = rec(OutdoorRecordingPhase2027.RECORDING, OutingNoticeKind2027.SIGNAL_LOST, silenceS = 59)
        assertEquals(OutdoorGuidanceSession.signalLostFr(59), OutingRecording.line(lost, now, zone)!!.signalFr)
        assertEquals("La trace aura un trou : rien n'est mesuré tant qu'il ne revient pas.", OutingRecording.line(lost, now, zone)!!.detailFr)
        assertEquals("Sortie en cours · 2,4 km · signal GPS perdu", OutingRecording.badge(lost, now, zone)!!.noticeFr)
        assertTrue("ton « à vérifier », comme la ligne de la page", OutingRecording.badge(lost, now, zone)!!.attention)
        assertFalse(OutingRecording.badge(rec(OutdoorRecordingPhase2027.RECORDING), now, zone)!!.attention)
        val low = rec(OutdoorRecordingPhase2027.RECORDING, OutingNoticeKind2027.LOW_ACCURACY)
        assertEquals("Précision insuffisante : ces positions ne sont pas ajoutées à la trace.", OutingRecording.line(low, now, zone)!!.signalFr)
        assertEquals("Sortie en cours · 2,4 km · précision GPS insuffisante", OutingRecording.badge(low, now, zone)!!.lineFr)
        // Une carte « en cours » n'invente pas de perte, même après 90 s d'horloge locale.
        assertNull(OutingRecording.line(rec(OutdoorRecordingPhase2027.RECORDING, OutingNoticeKind2027.RECORDING, silenceS = 90), now, zone)!!.signalFr)
    }

    @Test fun anInterruptionSaysItsCauseAndItsWayOut() {
        val perm = rec(OutdoorRecordingPhase2027.INTERRUPTED, OutingNoticeKind2027.PERMISSION_REVOKED)
        val line = OutingRecording.line(perm, now, zone)!!
        assertEquals("Enregistrement interrompu · Autorisation de localisation retirée · dernière mesure à 10:42", line.textFr)
        assertEquals("Réglages de localisation", line.actionFr)
        assertTrue(line.detailFr!!.contains("reprenez ou terminez"))
        assertEquals("Sortie interrompue · autorisation retirée · dernière mesure à 10:42 · reprendre ou terminer", OutingRecording.badge(perm, now, zone)!!.lineFr)
        val service = rec(OutdoorRecordingPhase2027.INTERRUPTED, OutingNoticeKind2027.SERVICE_INTERRUPTED)
        assertEquals(OutingRecording.INTERRUPTED_DETAIL_FR, OutingRecording.line(service, now, zone)!!.detailFr)
        assertEquals("Sortie interrompue · dernière mesure à 10:42 · reprendre ou terminer", OutingRecording.badge(service, now, zone)!!.lineFr)
        // Reprendre et Terminer restent dans la page, jamais dans la notification ; une seule barre de commandes.
        assertEquals(listOf(OutingCommand2027.RESUME, OutingCommand2027.FINISH), OutingRecording.commands(OutdoorRecordingPhase2027.INTERRUPTED).map { it.command })
    }

    @Test fun pauseReadsTheSameAndTalkBackHearsOneSentence() {
        val paused = OutingRecording.badge(rec(OutdoorRecordingPhase2027.PAUSED, OutingNoticeKind2027.PAUSED), now, zone)!!
        assertEquals("Sortie en pause · touchez pour reprendre", paused.lineFr)
        assertEquals("Sortie en pause, touchez pour reprendre. Ouvre la page de la sortie.", paused.accessibilityFr)
        val lost = OutingRecording.badge(rec(OutdoorRecordingPhase2027.RECORDING, OutingNoticeKind2027.SIGNAL_LOST), now, zone)!!
        assertFalse(".." in lost.accessibilityFr)
        assertEquals("Sortie en cours, 2,4 km, signal GPS perdu. Ouvre la page de la sortie.", lost.accessibilityFr)
    }
}
