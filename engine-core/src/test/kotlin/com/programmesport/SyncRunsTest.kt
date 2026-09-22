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

    // ------------------------------------------------------------------------------------
    // Le crash P0 de la bêta 0.38, et sa cause racine
    // ------------------------------------------------------------------------------------

    private fun entry(run: SyncRun) = Entry(
        id = "event-${run.connectorId}",
        entity = run.connectorId,
        kind = "sync_run",
        at = run.at,
        recorded = run.at,
        zone = "UTC",
        payload = Codec.json.encodeToString(SyncRun.serializer(), run),
        supersedes = null,
        deleted = false,
    )

    @Test fun `a sync report is a journal kind, otherwise writing one kills the application`() {
        // Le défaut réel, reproduit tel quel. « sync_run » n'était pas dans Journal.kinds :
        // Repository.append refusait l'entrée par require(Journal.validate(...).isEmpty()),
        // l'IllegalArgumentException remontait jusqu'en haut du scope.launch du Centre de
        // synchronisation, et Android fermait l'application. Un appui sur « Vérifier
        // maintenant » suffisait, quel que soit l'état de Health Connect.
        assertTrue("sync_run doit être un kind du journal", "sync_run" in Journal.kinds)
        assertEquals(emptyList<String>(), Journal.validate(listOf(entry(run(SyncRunOutcome.NOTHING_NEW)))))
    }

    @Test fun `every outcome of a real check can be written to the journal`() {
        // Les six issues sont produites par du code réel selon l'état de la source ; si une
        // seule d'entre elles était rejetée, le crash reviendrait dans ce cas-là seulement.
        SyncRunOutcome.entries.forEach { outcome ->
            val written = entry(run(outcome, items = if (outcome == SyncRunOutcome.NEEDS_REVIEW) 4 else 0,
                detail = "détail lisible"))
            assertEquals("issue $outcome refusée par le journal", emptyList<String>(), Journal.validate(listOf(written)))
        }
    }

    @Test fun `the connector id is the entity, so one source keeps one report`() {
        val mismatched = entry(run(SyncRunOutcome.NOTHING_NEW)).copy(entity = "autre_source")
        assertTrue(Journal.validate(listOf(mismatched)).isNotEmpty())
    }

    @Test fun `an unknown outcome name is refused rather than read as a failure`() {
        // SyncRun.outcome rend FAILED pour un nom inconnu : pratique à l'affichage, mais une
        // entrée qui affirme « échec » sans qu'un échec ait eu lieu est une affirmation non
        // mesurée. Elle n'entre pas au journal.
        val forged = run(SyncRunOutcome.NOTHING_NEW).copy(outcomeName = "SUCCÈS_TOTAL")
        assertTrue(Journal.validate(listOf(entry(forged))).isNotEmpty())
    }

    @Test fun `a negative item count is refused`() {
        assertTrue(Journal.validate(listOf(entry(run(SyncRunOutcome.NEEDS_REVIEW).copy(itemsSeen = -1)))).isNotEmpty())
    }

    @Test fun `a report cannot carry an unbounded technical message`() {
        assertTrue(Journal.validate(listOf(entry(run(SyncRunOutcome.FAILED).copy(detail = "x".repeat(401))))).isNotEmpty())
    }

    @Test fun `a repeated check replaces the previous report instead of piling up`() {
        // La clé est l'identifiant du connecteur : le journal ne grossit pas d'une entrée par
        // appui. Vérifié ici sur la forme des entrées, et sur appareil par le parcours UI.
        val first = entry(run(SyncRunOutcome.REFUSED, minutesAgo = 10))
        val second = entry(run(SyncRunOutcome.NOTHING_NEW, minutesAgo = 1))
            .copy(id = "event-2", recorded = first.recorded + 1, supersedes = first.id)
        assertEquals(emptyList<String>(), Journal.validate(listOf(first, second)))
        assertEquals(listOf(second), Journal.visible(listOf(first, second)))
    }
}
