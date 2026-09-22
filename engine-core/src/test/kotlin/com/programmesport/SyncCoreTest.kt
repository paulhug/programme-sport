package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The invariants here are the project's, not the queue's: provenance is never lost, a conflict
 * never destroys anything, and nothing unknown quietly becomes known. Each is pinned as a test
 * so a second connector cannot weaken them by accident — which is the whole reason this core
 * exists rather than a second copy of the Health Connect logic.
 */
class SyncCoreTest {

    private val now = 1_700_000_000_000L

    private fun op(
        sourceId: String = "s1",
        digest: String = "d1",
        connectorId: String = "health_connect",
        kind: String = "activity",
    ) = SyncOperation(
        id = SyncOperation.keyOf(connectorId, kind, sourceId),
        connectorId = connectorId,
        kind = kind,
        sourceId = sourceId,
        payloadDigest = digest,
        recordedAt = now,
    )

    // --- Idempotence ---

    @Test fun `enqueuing the same record twice does not duplicate it`() {
        var queue = SyncQueue()
        queue = SyncQueues.enqueue(queue, op(), now)
        queue = SyncQueues.enqueue(queue, op(), now + 1000)
        assertEquals(1, queue.operations.size)
    }

    @Test fun `the idempotency key is stable across connector, kind and source`() {
        assertEquals(
            SyncOperation.keyOf("strava", "activity", "42"),
            SyncOperation.keyOf("strava", "activity", "42"),
        )
        assertTrue(
            SyncOperation.keyOf("strava", "activity", "42") !=
                SyncOperation.keyOf("health_connect", "activity", "42")
        )
    }

    // --- Conflits : jamais résolus en silence ---

    @Test fun `changed content under an applied identity is a conflict, not an overwrite`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(digest = "d1"), now)
        queue = SyncQueues.applied(queue, op().id)
        queue = SyncQueues.enqueue(queue, op(digest = "d2"), now + 1000)
        val operation = queue.operations.single()
        assertEquals(SyncOutcome.CONFLICT, operation.outcome)
        // Both sides survive: neither digest is dropped.
        assertEquals("d2", operation.payloadDigest)
        assertEquals("d1", operation.conflictingDigest)
    }

    @Test fun `changed content on a still-pending record is simply the newer content`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(digest = "d1"), now)
        queue = SyncQueues.enqueue(queue, op(digest = "d2"), now + 1000)
        assertEquals(SyncOutcome.PENDING, queue.operations.single().outcome)
        assertEquals("d2", queue.operations.single().payloadDigest)
    }

    @Test fun `arbitration must keep one of the two versions actually in conflict`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(digest = "d1"), now)
        queue = SyncQueues.applied(queue, op().id)
        queue = SyncQueues.enqueue(queue, op(digest = "d2"), now + 1000)
        val settled = queue
        assertThrows(IllegalArgumentException::class.java) {
            SyncQueues.resolveConflict(settled, op().id, "d3")
        }
        val resolved = SyncQueues.resolveConflict(settled, op().id, "d1")
        assertEquals(SyncOutcome.APPLIED, resolved.operations.single().outcome)
        assertNull(resolved.operations.single().conflictingDigest)
    }

    @Test fun `only a conflict can be arbitrated`() {
        val queue = SyncQueues.enqueue(SyncQueue(), op(), now)
        assertThrows(IllegalArgumentException::class.java) {
            SyncQueues.resolveConflict(queue, op().id, "d1")
        }
    }

    // --- Reprise ---

    @Test fun `a failure schedules an exponentially later attempt`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(), now)
        queue = SyncQueues.failed(queue, op().id, "réseau", now)
        assertEquals(now + SyncBackoff.FIRST_DELAY_MS, queue.operations.single().nextAttemptAt)
        queue = SyncQueues.failed(queue, op().id, "réseau", now)
        assertEquals(now + SyncBackoff.FIRST_DELAY_MS * 2, queue.operations.single().nextAttemptAt)
    }

    @Test fun `the delay is capped rather than growing without bound`() {
        assertEquals(SyncBackoff.MAX_DELAY_MS, SyncBackoff.delayFor(40))
    }

    @Test fun `a failing record is abandoned but never removed`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(), now)
        repeat(SyncBackoff.MAX_ATTEMPTS) { queue = SyncQueues.failed(queue, op().id, "réseau", now) }
        assertEquals(1, queue.operations.size)
        assertEquals(SyncOutcome.ABANDONED, queue.operations.single().outcome)
        assertEquals("réseau", queue.operations.single().lastError)
    }

    @Test fun `a source offering an abandoned record again makes it eligible once more`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(), now)
        repeat(SyncBackoff.MAX_ATTEMPTS) { queue = SyncQueues.failed(queue, op().id, "réseau", now) }
        queue = SyncQueues.enqueue(queue, op(), now + 1000)
        assertEquals(SyncOutcome.PENDING, queue.operations.single().outcome)
        assertEquals(0, queue.operations.single().attempts)
    }

    // --- Ordonnancement ---

    @Test fun `only operations whose retry time has passed are due`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(), now)
        queue = SyncQueues.failed(queue, op().id, "réseau", now)
        assertTrue(SyncQueues.due(queue, now).isEmpty())
        assertEquals(1, SyncQueues.due(queue, now + SyncBackoff.FIRST_DELAY_MS).size)
    }

    @Test fun `a backlog drains oldest first`() {
        var queue = SyncQueue()
        queue = SyncQueues.enqueue(queue, op(sourceId = "late"), now + 5_000)
        queue = SyncQueues.enqueue(queue, op(sourceId = "early"), now)
        assertEquals(listOf("early", "late"), SyncQueues.due(queue, now + 10_000).map { it.sourceId })
    }

    @Test fun `due can be narrowed to one connector`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(connectorId = "health_connect"), now)
        queue = SyncQueues.enqueue(queue, op(connectorId = "strava"), now)
        assertEquals(1, SyncQueues.due(queue, now, connectorId = "strava").size)
    }

    // --- Lisibilité ---

    @Test fun `the summary leads with what needs a person, not with counters`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(digest = "d1"), now)
        queue = SyncQueues.applied(queue, op().id)
        queue = SyncQueues.enqueue(queue, op(digest = "d2"), now + 1000)
        val summary = SyncQueues.summary(queue, "health_connect")
        assertEquals(1, summary.conflicts)
        assertTrue(summary.sentence.contains("arbitrer"))
        assertTrue(summary.sentence.contains("aucune n'a été écrasée"))
    }

    @Test fun `an empty queue says so plainly`() {
        assertTrue(SyncQueues.summary(SyncQueue(), "strava").sentence.contains("Rien à synchroniser"))
    }

    @Test fun `a summary only counts its own connector`() {
        var queue = SyncQueues.enqueue(SyncQueue(), op(connectorId = "health_connect"), now)
        queue = SyncQueues.enqueue(queue, op(connectorId = "strava"), now)
        assertEquals(1, SyncQueues.summary(queue, "strava").pending)
    }

    // --- Nettoyage ---

    @Test fun `pruning forgets settled history but never a conflict or an abandonment`() {
        var queue = SyncQueue()
        queue = SyncQueues.enqueue(queue, op(sourceId = "done"), now)
        queue = SyncQueues.applied(queue, SyncOperation.keyOf("health_connect", "activity", "done"))
        queue = SyncQueues.enqueue(queue, op(sourceId = "lost"), now)
        repeat(SyncBackoff.MAX_ATTEMPTS) {
            queue = SyncQueues.failed(queue, SyncOperation.keyOf("health_connect", "activity", "lost"), "réseau", now)
        }
        val pruned = SyncQueues.prune(queue, now + 90L * 86_400_000)
        assertEquals(listOf("lost"), pruned.operations.map { it.sourceId })
    }
}

/**
 * The registry's contract is honesty: a source that cannot be used says what is missing and who
 * can supply it. "Non configuré" was true and useless.
 */
class ConnectorRegistryTest {

    @Test fun `every unavailable connector names its exact blocker`() {
        ConnectorRegistry.all.filterNot { it.available }.forEach { connector ->
            assertTrue("${connector.id} doit nommer son blocage", connector.blocker.isNotBlank())
        }
    }

    @Test fun `an available connector claims no blocker`() {
        ConnectorRegistry.all.filter { it.available }.forEach { connector ->
            assertTrue("${connector.id} ne doit pas annoncer de blocage", connector.blocker.isBlank())
        }
    }

    @Test fun `a blocker outside this device is never presented as merely unfinished`() {
        val samsung = ConnectorRegistry.byId("samsung")!!
        assertEquals(ConnectorReadiness.NEEDS_THIRD_PARTY, samsung.readiness)
        assertTrue(samsung.blocker.contains("Samsung"))
        // Le blocage doit dire ce qui dépend de Samsung et ce qui n'en dépend pas : l'ancien
        // texte faisait tout dépendre d'un programme partenaire, ce qui n'est pas le cas.
        assertTrue(samsung.blocker.contains("partenariat"))
        assertTrue(samsung.blocker.contains("développeur"))
    }

    @Test fun `a connector set aside by decision is not presented as waiting for something`() {
        // Décision de produit du cycle 0.39 : plus d'intégration Strava. Ce n'est pas un
        // blocage, et le présenter comme tel laisserait croire qu'un geste suffirait.
        val strava = ConnectorRegistry.byId("strava")!!
        assertEquals(ConnectorReadiness.RETIRED, strava.readiness)
        assertTrue(strava.blocker.contains("Retiré de la feuille de route"))
        assertTrue("la décision doit dire ce qui reste possible", strava.blocker.contains("TCX"))
        assertEquals(listOf("strava"), ConnectorRegistry.retired().map { it.id })
    }

    @Test fun `usable, blocked and retired partition the registry without overlap`() {
        val usable = ConnectorRegistry.usable().map { it.id }.toSet()
        val blocked = ConnectorRegistry.blockedExternally().map { it.id }.toSet()
        val retired = ConnectorRegistry.retired().map { it.id }.toSet()
        assertTrue(usable.intersect(blocked).isEmpty())
        assertTrue(usable.intersect(retired).isEmpty())
        assertTrue(blocked.intersect(retired).isEmpty())
        assertEquals(ConnectorRegistry.all.map { it.id }.toSet(), usable + blocked + retired)
    }

    @Test fun `no connector announces a file format the application cannot read`() {
        // FIT n'a jamais eu d'analyseur : l'annoncer envoyait chercher une fonction absente.
        ConnectorRegistry.all.forEach {
            assertFalse("${it.id} annonce le FIT", (it.title + it.capability).contains("FIT"))
        }
    }

    @Test fun `identifiers are unique`() {
        assertEquals(ConnectorRegistry.all.size, ConnectorRegistry.all.map { it.id }.distinct().size)
    }
}
