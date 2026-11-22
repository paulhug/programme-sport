package com.programmesport.adaptive

import com.programmesport.*
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class AssistantProgramReferenceQueueTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val parent = GoalProgram("exact-id", "Cap hiver", created = now - 1000, modified = now - 1000)
    private fun world(parents: List<GoalProgram> = listOf(parent)) = AssistantWorld(pack,
        Input(emptyList(), emptyList(), emptyList(), pack.equipment, Settings(timeZoneId = zone.id)), emptyList(), parents,
        settings = Settings(timeZoneId = zone.id), now = now, zone = zone)
    private fun sequence(text: String, parents: List<GoalProgram> = listOf(parent)) =
        AssistantIntentOrchestrator.resolve(text, world(parents))!!.intent as AssistantExecutableIntent.Sequence
    @Test fun aNamedRenameThenADemonstrativeWithoutInitialContextKeepsTheExactIdAndRequiresItsSourceReceipt() {
        val steps = sequence("Renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause").steps
        assertEquals(listOf(parent.id, parent.id), steps.map { it.entity })
        assertNull(steps[0].selector); assertNull(steps[0].programSourceStep)
        assertEquals(AssistantContextSelection("program", parent.id), steps[1].selector)
        assertEquals(0, steps[1].programSourceStep)
        assertEquals("mets ce programme en pause", steps[1].text)
        assertEquals("Mets ce programme en pause.", steps[1].requestText)
    }
    @Test fun oldAndNewNamesAreBoundOnlyWithinTheSameQueueAndUnprovenAliasesRemainUnavailable() {
        for (name in listOf("Cap hiver", "Cap printemps")) {
            val steps = sequence("Renomme le programme Cap hiver «Cap printemps» puis mets le programme $name en pause").steps
            assertEquals(parent.id, steps[1].selector?.id); assertEquals(0, steps[1].programSourceStep)
            assertEquals("Mets ce programme en pause.", steps[1].requestText)
        }
        val selected = AssistantContextSelection("program", parent.id)
        assertNull(AssistantProgramRequests.resolve("Mets le programme Inconnu en pause", world(), selected)?.intent)
        assertNull(AssistantProgramRequests.resolve("Mets le programme principal en pause", world(), selected)?.intent)
        assertNull(AssistantProgramRequests.resolve("Mets le programme Cap printemps en pause", world(), selected)?.intent)
    }
    @Test fun conflictingNamesClarifyWhileTheExplicitDemonstrativeStillKeepsTheProvenProgramme() {
        val other = parent.copy(id = "other", title = "Cap printemps")
        val collision = AssistantIntentOrchestrator.resolve("Renomme le programme Cap hiver «Cap printemps» puis mets le programme Cap printemps en pause", world(listOf(parent, other)))!!
        assertNull(collision.intent); assertTrue(collision.explanation.contains("référence"))
        val steps = sequence("Renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause", listOf(parent, other)).steps
        assertEquals(listOf(parent.id, parent.id), steps.map { it.entity })
    }
    @Test fun quotedSeparatorsStayInTheNameAndPronounsNormalizeOnlyTheSourceNotTheValue() {
        val steps = sequence("Renomme le programme «Cap hiver» «Cap ; puis printemps» puis mets-le en pause").steps
        assertEquals(2, steps.size)
        assertEquals("Mets ce programme en pause.", steps[1].requestText)
        val next = sequence("Renomme le programme Cap hiver «Cap printemps» puis modifie sa description à «Texte ; puis reste exact»").steps
        assertEquals("Modifie la description de ce programme à «Texte ; puis reste exact».", next[1].requestText)
    }
    private fun sourceRows(): Pair<AssistantTurn, List<Entry>> {
        val turn = AssistantTurn("source", "thread", now, "Demande composée", "Revues séparées", "moteur",
            actions = listOf(AssistantAction(AssistantActions.REVIEW, "Vérifier", "binding")))
        return turn to listOf(Entry("source-head", turn.id, "assistant_turn", now, now, zone.id, Codec.json.encodeToString(turn)),
            Entry("own-programme-head", parent.id, "goal_program", now, now, zone.id, Codec.json.encodeToString(parent.copy(title = "Cap printemps", modified = now))))
    }
    @Test fun noReferenceCanPrepareBeforeTheExactOwnRevisionAndSelectorAreBothReconciled() {
        val steps = sequence("Renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause").steps
        val (source, rows) = sourceRows()
        val q = AssistantActionQueue("thread", source.id, AssistantActionSequences.fingerprint(source), null, 1, 0, 0, 0, null, null,
            steps, AssistantActionSequences.heads(rows), index = 1)
        val fresh = AssistantProgramRequests.resolve(q.request(steps[1]), world(listOf(parent.copy(title = "Cap printemps", modified = now))), q.selector(steps[1]))
        assertFalse(q.referenceCurrent(steps[1])); assertFalse(q.acceptsPreparation(steps[1], fresh, rows))
        val own = q.copy(receipts = listOf("own-programme-head"), ownedRevisions = mapOf("goal_program:${parent.id}" to "own-programme-head"))
        assertTrue(own.referenceCurrent(steps[1])); assertTrue(own.acceptsPreparation(steps[1], fresh, rows))
        assertFalse(own.copy(receipts = listOf("foreign-head")).acceptsPreparation(steps[1], fresh, rows))
        assertFalse(own.copy(steps = listOf(steps[0], steps[1].copy(selector = AssistantContextSelection("program", "other")))).referenceCurrent(steps[1].copy(selector = AssistantContextSelection("program", "other"))))
        assertFalse(own.stop("Annulé").acceptsPreparation(steps[1], fresh, rows))
    }
    @Test fun futureProgrammeReferenceIsDeferredUntilItsOwnStepAndCannotReferenceItself() {
        val steps = sequence("Renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause puis reprends ce programme").steps
        assertEquals(listOf(null, 0, 1), steps.map { it.programSourceStep })
        val (source, rows) = sourceRows()
        val q = AssistantActionQueue("thread", source.id, AssistantActionSequences.fingerprint(source), null, 1, 0, 0, 0, null, null,
            steps, AssistantActionSequences.heads(rows), index = 1, receipts = listOf("own-programme-head"), ownedRevisions = mapOf("goal_program:${parent.id}" to "own-programme-head"))
        assertTrue(q.referencePending(2)); assertFalse(q.referencePending(1))
        assertFalse(q.copy(steps = listOf(steps[0], steps[1], steps[2].copy(programSourceStep = 2))).referencePending(2))
        assertFalse(q.referenceCurrent(steps[2]))
    }
    @Test fun exactOwnTurnAcknowledgementRemainsBoundAcrossWritingEvenWhenTheGlobalAckIsCleared() {
        val steps = sequence("Renomme le programme Cap hiver «Cap printemps» puis mets ce programme en pause").steps
        val (source, rows) = sourceRows()
        val identity = Any()
        val waiting = AssistantActionQueue("thread", source.id, AssistantActionSequences.fingerprint(source), null, 1, 0, 0, 0, null, null,
            steps, AssistantActionSequences.heads(rows), index = 1, sending = true, beforeTurnIds = setOf(source.id),
            receipts = listOf("own-programme-head"), ownedRevisions = mapOf("goal_program:${parent.id}" to "own-programme-head"), requestIdentity = identity)
        val step = steps[1]
        val child = AssistantTurn("own-child", "thread", now, waiting.request(step), "À vérifier", "moteur",
            actions = listOf(AssistantAction(AssistantActions.REVIEW, "Vérifier", "binding")), selectedContext = waiting.selector(step))
        val published = rows + Entry("child-head", child.id, "assistant_turn", now, now, zone.id, Codec.json.encodeToString(child))
        assertTrue(waiting.canonicalTurns(published).isEmpty())
        val bound = waiting.bindCommittedTurn(identity, child.id)
        assertEquals(child.id, bound.childTurnId)
        assertEquals(listOf(child), bound.canonicalTurns(published))
        assertNotNull(waiting.bindCommittedTurn(identity, source.id).stopped)
        assertNotNull(waiting.bindCommittedTurn(Any(), child.id).stopped)
        val confirmed = child.copy(confirmed = true, receipt = "Programme mis en pause · révision pause-own-head")
        val committed = rows.filterNot { it.kind == "goal_program" } + listOf(
            Entry("pause-own-head", parent.id, "goal_program", now, now, zone.id, Codec.json.encodeToString(parent.copy(title = "Cap printemps", status = GoalProgramStatus.PAUSED, modified = now))),
            Entry("child-confirmed", child.id, "assistant_turn", now, now, zone.id, Codec.json.encodeToString(confirmed)))
        val beforeAcknowledgement = bound.reconcile(committed, bound.canonicalTurns(committed), null, null, null, null, true, false)
        assertEquals(bound, beforeAcknowledgement)
        val done = bound.reconcile(committed, bound.canonicalTurns(committed), null, null, null, null, false, false)
        assertTrue(done.done); assertNull(done.stopped); assertNull(done.requestIdentity)
        assertEquals(listOf("own-programme-head", "pause-own-head"), done.receipts)
    }

}
