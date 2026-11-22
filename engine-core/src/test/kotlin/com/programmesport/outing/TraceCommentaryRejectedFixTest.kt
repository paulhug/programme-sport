package com.programmesport.outing

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Audit bêta : un point GPS écarté isolé (précision faible, doublon) n'est pas une coupure.
 * L'enregistreur compte le déplacement jusqu'au point retenu suivant ; le commentaire de trace
 * relu par l'assistant doit annoncer la même distance. Trajectoire synthétique.
 */
class TraceCommentaryRejectedFixTest {
    private val start = Instant.parse("2027-06-21T10:00:00Z")
    private val metresPerDegreeLat = 111_195.0

    @Test fun `commentary keeps the recorder distance when isolated fixes are rejected`() {
        val recorder = ActivityRecorder("synthetic-rejected", OutdoorKind.RUN)
        recorder.start(start)
        // 3 m/s pendant 20 minutes, un point toutes les 2 s ; un point sur dix arrive avec 80 m d'incertitude.
        for (i in 0..600) recorder.accept(45.0 + 6.0 * i / metresPerDegreeLat, 6.0, start.plusSeconds(i * 2L),
            if (i % 10 == 5) 80.0 else 5.0, 100.0)
        val summary = recorder.stop(start.plusSeconds(1200))
        assertEquals(3600.0, summary.distanceM, 5.0)
        assertEquals(60, summary.samples.count { it.use == SampleUse.LOW_ACCURACY })
        val facts = requireNotNull(TraceCommentary.facts(summary.samples, emptyList(), null))
        assertEquals(summary.distanceM, facts.distanceM, 0.5)
        assertEquals(summary.movingMs, facts.movingMs)
        assertEquals("Un point écarté n'est ni une pause ni un trou GPS", 0, facts.cuts)
    }
}
