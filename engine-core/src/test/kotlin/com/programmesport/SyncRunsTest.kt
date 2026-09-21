package com.programmesport

import org.junit.Assert.*
import org.junit.Test

class SyncRunsTest {

    private val now = 1_700_000_000_000L

    private fun run(outcome: SyncRunOutcome, minutesAgo: Long = 3, items: Int = 0, detail: String = "") =
        SyncRun("health_connect", now - minutesAgo * 60_000, outcome.name, detail, items)

    @Test fun `never synchronised says so, rather than showing a false success`() {
        // Le défaut : l'écran affichait « Prêt à synchroniser » même une minute après une
        // synchronisation réussie, parce que l'information n'était pas conservée.
        assertEquals("Jamais synchronisé depuis cet appareil.", SyncRuns.sentence(null, now))
    }

    @Test fun `a refusal is not announced as a success`() {
        val sentence = SyncRuns.sentence(run(SyncRunOutcome.REFUSED, detail = "autorisation Health Connect retirée"), now)
        assertTrue(sentence.contains("Dernière tentative"))
        assertTrue(sentence.contains("autorisation Health Connect retirée"))
        assertFalse(sentence.contains("Synchronisé"))
    }

    @Test fun `nothing new is distinct from nothing done`() {
        assertEquals("Vérifié il y a 3 minute(s) · rien de nouveau",
            SyncRuns.sentence(run(SyncRunOutcome.NOTHING_NEW), now))
    }

    @Test fun `pending changes are announced as awaiting review, not as recorded`() {
        val sentence = SyncRuns.sentence(run(SyncRunOutcome.NEEDS_REVIEW, items = 7), now)
        assertTrue(sentence.contains("7 changement(s) à relire avant enregistrement"))
    }

    @Test fun `a failure says the local journal is untouched`() {
        assertTrue(SyncRuns.sentence(run(SyncRunOutcome.FAILED), now).contains("le journal local n'est pas affecté"))
    }

    @Test fun `elapsed time is relative, because that is the question being asked`() {
        assertEquals("à l'instant", SyncRuns.elapsed(now, now))
        assertEquals("il y a 5 minute(s)", SyncRuns.elapsed(now - 5 * 60_000, now))
        assertEquals("il y a 3 heure(s)", SyncRuns.elapsed(now - 3 * 3_600_000, now))
        assertEquals("hier", SyncRuns.elapsed(now - 30 * 3_600_000, now))
        assertEquals("il y a 4 jour(s)", SyncRuns.elapsed(now - 4 * 24 * 3_600_000L, now))
    }

    @Test fun `a clock that went backwards does not produce a negative duration`() {
        assertEquals("à l'instant", SyncRuns.elapsed(now + 60_000, now))
    }

    @Test fun `the latest run of a source is the one shown`() {
        val runs = listOf(
            SyncRun("health_connect", now - 10_000, SyncRunOutcome.FAILED.name),
            SyncRun("health_connect", now - 1_000, SyncRunOutcome.COMPLETED.name),
            SyncRun("files", now, SyncRunOutcome.COMPLETED.name),
        )
        assertEquals(now - 1_000, SyncRuns.latest(runs, "health_connect")!!.at)
        assertNull(SyncRuns.latest(runs, "strava"))
    }

    @Test fun `an unknown outcome degrades to a failure rather than to a success`() {
        assertEquals(SyncRunOutcome.FAILED, SyncRun("x", now, "INVENTÉ").outcome)
    }

    /**
     * Le cœur du défaut corrigé : une actualisation qui ne lit rien ne peut pas produire
     * « terminée ». L'écran précédent l'affichait dès que le bouton avait été pressé.
     */
    @Test fun `refreshing never on its own claims that data was imported`() {
        val outcomes = listOf(
            SyncRuns.outcomeOf(available = true, granted = true, pendingChanges = 0),
            SyncRuns.outcomeOf(available = true, granted = true, pendingChanges = 7),
            SyncRuns.outcomeOf(available = true, granted = false, pendingChanges = 0),
            SyncRuns.outcomeOf(available = false, granted = false, pendingChanges = 0),
            SyncRuns.outcomeOf(available = true, granted = true, pendingChanges = 3, failed = true),
        )
        assertFalse(outcomes.contains(SyncRunOutcome.COMPLETED))
        assertEquals(
            listOf(
                SyncRunOutcome.NOTHING_NEW,
                SyncRunOutcome.NEEDS_REVIEW,
                SyncRunOutcome.REFUSED,
                SyncRunOutcome.UNAVAILABLE,
                SyncRunOutcome.FAILED,
            ),
            outcomes,
        )
    }

    /**
     * Une source absente n'est pas une source qui refuse : envoyer quelqu'un chercher une
     * autorisation qui n'existe pas est une impasse, pas une aide.
     */
    @Test fun `an absent source is not described as a refusal`() {
        val sentence = SyncRuns.sentence(run(SyncRunOutcome.UNAVAILABLE), now)
        assertTrue(sentence, sentence.contains("indisponible"))
        assertFalse(sentence, sentence.contains("autorisation"))
    }
}
