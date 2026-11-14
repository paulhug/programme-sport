package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import java.time.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Existing P4 gateway and actual programme writer transactions; no provider, SDK health or native call. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantProgramP4Test {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val parent = GoalProgram("parent", "Cap sportif", defaultPriority = 1.0, defaultDeadline = now + 86400000L,
        created = now - 1000, modified = now - 1000, goalOrder = listOf("active", "paused", "complete"))
    private fun child(id: String, status: GoalStatus) = Goal(id, "Repère $id", "aerobic", "exercise_run_distance", 10000.0, "m", 1.0,
        now + 3600000L, status, now - 1000, now - 1000, programId = parent.id, inheritProgramDeadline = true)
    private val children = listOf(child("active", GoalStatus.ACTIVE), child("paused", GoalStatus.PAUSED), child("complete", GoalStatus.COMPLETE))
    private val selection = AssistantContextSelection("program", parent.id)
    private fun database(health: Boolean = false, block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
            repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, assistantHealthAccess = health, localAssistantEnabled = false)))
            repo.put("goal_program", parent.id, Codec.json.encodeToString(parent))
            children.forEach { repo.put("goal", it.id, Codec.json.encodeToString(it)) }
            block(repo)
        } finally { db.close() }
    }
    private suspend fun turn(repo: Repository, text: String) = interpretAssistant(repo, Snapshot(repo.current(), true), pack, null,
        text, "programme-p4", selectedContext = selection).turn
    private suspend fun confirm(repo: Repository, draft: ActionDraft): ActionReceipt {
        val gateway = AssistantGateway()
        return repo.confirmAction(draft, gateway, gateway.approveReviewed(draft.request, false))
    }
    @Test fun prepareAndCancellationWriteNothingPermitIsMandatoryAndConfirmedPauseHasRealTurnReceiptAndUndo() = database { repo ->
        val reply = turn(repo, "Mets ce programme en pause")
        val before = repo.current()
        val draft = repo.prepareAssistantProgramChange(parent, parent.copy(status = GoalProgramStatus.PAUSED), reply.id)
        assertEquals(before, repo.current()); assertEquals("pause_program", draft.capability)
        val missing = AssistantGateway()
        assertTrue(runCatching { repo.confirmAction(draft, missing, null) }.isFailure)
        assertEquals(before, repo.current())
        val receipt = confirm(repo, draft)
        val snapshot = Snapshot(repo.current(), true)
        assertEquals(parent.copy(status = GoalProgramStatus.PAUSED, modified = now), snapshot.goalPrograms.single())
        assertEquals(children.associateBy { it.id }, snapshot.goals.associateBy { it.id })
        assertTrue(snapshot.activities.isEmpty()); assertTrue(snapshot.sessions.isEmpty())
        val saved = repo.conversation(reply.conversation).single()
        assertTrue(saved.confirmed); assertTrue(saved.receipt.endsWith(receipt.revision))
        assertEquals("goal_program", repo.current().single { it.id == receipt.revision }.kind)
        val committed = repo.current()
        assertTrue(runCatching { confirm(repo, draft) }.isFailure); assertEquals(committed, repo.current())
        repo.undoJournalChange(receipt.undo)
        assertEquals(parent, Snapshot(repo.current(), true).goalPrograms.single())
        assertEquals(reply, repo.conversation(reply.conversation).single())
        assertEquals(children.associateBy { it.id }, Snapshot(repo.current(), true).goals.associateBy { it.id })
    }
    @Test fun metadataDeadlineRemovalChangesNoChildPayloadAndResumePreservesEachChildStatus() = database { repo ->
        val reply = turn(repo, "Retire l’échéance de ce programme")
        val beforeChildren = repo.current().filter { it.kind == "goal" }
        val removed = parent.copy(defaultDeadline = null)
        confirm(repo, repo.prepareAssistantProgramChange(parent, removed, reply.id))
        assertEquals(beforeChildren, repo.current().filter { it.kind == "goal" })
        val current = Snapshot(repo.current(), true).goalPrograms.single()
        assertNull(current.defaultDeadline)
        children.forEach { assertNull(GoalPrograms.resolve(current, it).deadline) }
        val pause = turn(repo, "Mets ce programme en pause")
        confirm(repo, repo.prepareAssistantProgramChange(current, current.copy(status = GoalProgramStatus.PAUSED), pause.id))
        val paused = Snapshot(repo.current(), true).goalPrograms.single()
        val resume = turn(repo, "Reprends ce programme")
        confirm(repo, repo.prepareAssistantProgramChange(paused, paused.copy(status = GoalProgramStatus.ACTIVE), resume.id))
        val saved = Snapshot(repo.current(), true)
        assertEquals(children.associateBy { it.id }, saved.goals.associateBy { it.id })
        assertEquals(setOf("active"), saved.input(pack).goals.filter { Coach.active(it) }.map { it.id }.toSet())
    }
    @Test fun concurrentParentMembershipSettingsOrRetiredTurnRefuseWithoutPartialWrite() = database { repo ->
        val reply = turn(repo, "Mets ce programme en pause")
        val draft = repo.prepareAssistantProgramChange(parent, parent.copy(status = GoalProgramStatus.PAUSED), reply.id)
        val newChild = children.first().copy(id = "late-child")
        repo.put("goal", newChild.id, Codec.json.encodeToString(newChild))
        val membership = repo.current()
        assertTrue(runCatching { confirm(repo, draft) }.isFailure); assertEquals(membership, repo.current())
        assertTrue(runCatching { repo.prepareAssistantProgramChange(parent.copy(title = "stale"), parent.copy(title = "stale", status = GoalProgramStatus.PAUSED), reply.id) }.isFailure)
        val fresh = repo.prepareAssistantProgramChange(parent, parent.copy(status = GoalProgramStatus.PAUSED), reply.id)
        repo.put("assistant_turn", reply.id, Codec.json.encodeToString(reply.copy(actions = emptyList())), reply.at)
        val retired = repo.current()
        assertTrue(runCatching { confirm(repo, fresh) }.isFailure); assertEquals(retired, repo.current())
        assertTrue(runCatching { repo.prepareAssistantProgramChange(parent, parent.copy(status = GoalProgramStatus.PAUSED), reply.id) }.isFailure)
        repo.deleteGoalProgram(parent.id)
        val deleted = repo.current()
        assertTrue(runCatching { repo.prepareAssistantProgramChange(parent, parent.copy(status = GoalProgramStatus.PAUSED)) }.isFailure)
        assertEquals(deleted, repo.current())
    }
    @Test fun privateProgrammeIsDeniedWithoutConsentAndRevocationAfterReviewInvalidatesItsPermitPath() = database(health = true) { repo ->
        val body = parent.copy(description = "Perdre du gras pour atteindre 70 kg")
        repo.put("goal_program", body.id, Codec.json.encodeToString(body))
        val reply = turn(repo, "Mets ce programme en pause")
        val draft = repo.prepareAssistantProgramChange(body, body.copy(status = GoalProgramStatus.PAUSED), reply.id)
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, assistantHealthAccess = false, localAssistantEnabled = false)))
        val revoked = repo.current()
        assertTrue(runCatching { confirm(repo, draft) }.isFailure); assertEquals(revoked, repo.current())
        assertTrue(runCatching { repo.prepareAssistantProgramChange(body, body.copy(status = GoalProgramStatus.PAUSED)) }.isFailure)
        assertEquals(revoked, repo.current())
        assertEquals(body, Snapshot(repo.current(), true).goalPrograms.single())
    }
    @Test fun legacyPriorityTwoIsPreservedForStatusAndCanBeRepairedOnlyWhenExplicitlyRequested() = database { repo ->
        // The journal has refused priorities outside 0.5..1.5 since programmes exist (18/09): a stored 2.0 cannot occur.
        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repo.put("goal_program", parent.id, Codec.json.encodeToString(parent.copy(defaultPriority = 2.0))) }
        }
        val legacy = parent.copy(defaultPriority = 1.5)
        repo.put("goal_program", legacy.id, Codec.json.encodeToString(legacy))
        val reply = turn(repo, "Mets ce programme en pause")
        confirm(repo, repo.prepareAssistantProgramChange(legacy, legacy.copy(status = GoalProgramStatus.PAUSED), reply.id))
        val paused = Snapshot(repo.current(), true).goalPrograms.single()
        assertEquals("A status change keeps the stored priority", 1.5, paused.defaultPriority!!, 0.0)
        val repair = turn(repo, "Mets la priorité de ce programme à 1")
        confirm(repo, repo.prepareAssistantProgramChange(paused, paused.copy(defaultPriority = 1.0), repair.id))
        assertEquals(paused.copy(defaultPriority = 1.0), Snapshot(repo.current(), true).goalPrograms.single())
        assertEquals(children.associateBy { it.id }, Snapshot(repo.current(), true).goals.associateBy { it.id })
    }
    @Test fun deniedBodyProgrammeStopsTheActualAssistantBeforeAnEnabledBackendCanReadOrPrepareIt() = database { repo ->
        val body = parent.copy(title = "PRIVATE-PARENT", description = "Perdre du gras pour atteindre 70 kg")
        repo.put("goal_program", body.id, Codec.json.encodeToString(body))
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(timeZoneId = zone.id, assistantHealthAccess = false, localAssistantEnabled = true)))
        val before = repo.current().filterNot { it.kind == "assistant_turn" }
        var calls = 0
        val capture = object : LocalChatBackend {
            override val modelId = "synthetic-capture"
            override val supportsTools = true
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                calls++; error("Private programme must be refused before backend")
            }
        }
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, capture, "Mets ce programme en pause", "private-programme", selectedContext = selection)
        assertEquals(0, calls)
        assertTrue(reply.turn.actions.none { it.kind == AssistantActions.REVIEW })
        assertFalse(reply.turn.confirmed)
        assertFalse(reply.turn.answer.contains("PRIVATE-PARENT")); assertFalse(reply.turn.answer.contains("70"))
        assertTrue(reply.turn.engineFacts.any { it.startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER) })
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
    }

}
