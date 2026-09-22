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

    // ------------------------------------------------------------------------------------
    // L'historique : « une synchro compréhensible », demandé par la recette
    // ------------------------------------------------------------------------------------

    @Test fun `a first report has no history, and says so by being empty`() {
        val first = SyncRuns.record(null, run(SyncRunOutcome.NOTHING_NEW))
        assertTrue(first.history.isEmpty())
        assertEquals(1, SyncRuns.timeline(first, now).size)
    }

    @Test fun `a new attempt pushes the previous one down instead of erasing it`() {
        // Le défaut : une source ne gardait que sa dernière tentative. Une intégration qui
        // échoue une fois sur deux était donc indiscernable d'une intégration qui marche —
        // le symptôme disparaissait à la tentative suivante.
        val first = SyncRuns.record(null, run(SyncRunOutcome.REFUSED, minutesAgo = 30))
        val second = SyncRuns.record(first, run(SyncRunOutcome.NOTHING_NEW, minutesAgo = 5))
        assertEquals(SyncRunOutcome.NOTHING_NEW, second.outcome)
        assertEquals(1, second.history.size)
        assertEquals(SyncRunOutcome.REFUSED, second.history.first().outcome)
    }

    @Test fun `the history is bounded, so the journal cannot grow through it`() {
        var current = SyncRuns.record(null, run(SyncRunOutcome.FAILED, minutesAgo = 500))
        repeat(60) { index ->
            current = SyncRuns.record(current, run(SyncRunOutcome.NOTHING_NEW, minutesAgo = (400 - index).toLong()))
        }
        assertEquals(SyncRuns.MAX_HISTORY, current.history.size)
        assertEquals(emptyList<String>(), Journal.validate(listOf(entry(current))))
    }

    @Test fun `a history longer than the bound is refused by the journal`() {
        val forged = run(SyncRunOutcome.NOTHING_NEW).copy(
            history = (1..SyncRuns.MAX_HISTORY + 1).map {
                SyncRunEvent(now - it * 60_000L, SyncRunOutcome.FAILED.name)
            }
        )
        assertTrue(Journal.validate(listOf(entry(forged))).isNotEmpty())
    }

    @Test fun `a forged outcome inside the history is refused too`() {
        val forged = run(SyncRunOutcome.NOTHING_NEW).copy(
            history = listOf(SyncRunEvent(now - 60_000L, "SUCCÈS_TOTAL"))
        )
        assertTrue(Journal.validate(listOf(entry(forged))).isNotEmpty())
    }

    @Test fun `the history of another source is never inherited`() {
        // La clé d'une entrée est l'identifiant du connecteur ; mélanger deux historiques
        // ferait lire les échecs d'une source sous le nom d'une autre.
        val other = SyncRuns.record(null, SyncRun("samsung", now - 60_000L, SyncRunOutcome.FAILED.name))
        assertThrows(IllegalArgumentException::class.java) {
            SyncRuns.record(other, run(SyncRunOutcome.NOTHING_NEW))
        }
    }

    @Test fun `the timeline reads current first, then the previous attempts`() {
        val first = SyncRuns.record(null, run(SyncRunOutcome.UNAVAILABLE, minutesAgo = 120))
        val second = SyncRuns.record(first, run(SyncRunOutcome.REFUSED, minutesAgo = 60, detail = "autorisation retirée"))
        val third = SyncRuns.record(second, run(SyncRunOutcome.NEEDS_REVIEW, minutesAgo = 1, items = 3))
        val lines = SyncRuns.timeline(third, now)
        assertEquals(3, lines.size)
        assertTrue(lines[0].contains("changements à vérifier"))
        assertTrue(lines[0].contains("3 élément(s)"))
        assertTrue(lines[1].contains("autorisation requise"))
        assertTrue(lines[1].contains("autorisation retirée"))
        assertTrue(lines[2].contains("source indisponible"))
    }

    @Test fun `the timeline aggregates nothing`() {
        // Une moyenne de tentatives ne veut rien dire, et « 3 échecs sur 5 » invite à
        // conclure là où il faut regarder.
        val first = SyncRuns.record(null, run(SyncRunOutcome.FAILED, minutesAgo = 10))
        val second = SyncRuns.record(first, run(SyncRunOutcome.FAILED, minutesAgo = 5))
        SyncRuns.timeline(second, now).forEach {
            assertFalse(it.contains("sur"))
            assertFalse(it.contains("%"))
        }
    }

    @Test fun `no timeline without a report`() {
        assertEquals(emptyList<String>(), SyncRuns.timeline(null, now))
    }
}
