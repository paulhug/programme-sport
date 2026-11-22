package com.programmesport.adaptive

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Real repository transactions and Android clipboard, synthetic delayed model callbacks. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantBoundaryConvergenceTest {
    private fun test(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try { block(Repository(db)) } finally { db.close() }
    }
    private fun turn(id: String, thread: String) = AssistantTurn(id, thread, 1000, "Question volontaire", "Réponse ordinaire", "fixture")

    @Test fun provenManualTransportStaysUsableButHealthAndUnknownRawOriginsStayDenied() = test { repo ->
        val now=1793102400000L
        repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
        val manual=Activity("SYNTHETIC-manual", "run", now-1000, "UTC", duration=1200, distanceM=3000.0,
            sources=listOf(Source(Origin.MANUAL,"SYNTHETIC voluntary",at=now-1000)))
        repo.saveActivity(manual)
        repo.saveActivity(manual.copy(id="SYNTHETIC-health",at=now-86400000,
            sources=listOf(Source(Origin.MEASURED,"SYNTHETIC voluntary",at=now-86400000,dataDomain=SourceDataDomain.HEALTH))))
        val unknown=manual.copy(id="SYNTHETIC-unknown",rawObservationIds=setOf("unproven-raw-origin"))
        repo.put("activity",unknown.id,Codec.json.encodeToString(unknown))
        val before=repo.current();val snapshot=Snapshot(before,true)
        assertTrue(snapshot.activities.single {it.id==manual.id}.rawObservationIds.isNotEmpty())
        val domain=assistantWorld(snapshot,ContentPack.load(),now)
        val world=AssistantModelPrivacy.world(domain)
        assertEquals(listOf(manual.id),world.activities.map {it.id})
        assertEquals(domain.input.copy(settings=domain.input.settings.copy(assistantHealthAccess=world.settings.assistantHealthAccess)), world.input)
        assertEquals(snapshot.activities,world.input.activities)
        assertEquals(listOf(manual.id),AssistantModelPrivacy.readerWorld(world).input.activities.map {it.id})
        assertEquals(before,repo.current())
        val stored=snapshot.activities.single {it.id==manual.id}
        repo.saveActivity(stored.copy(at=now-172800000,duration=1500,corrected=true))
        val corrected=Snapshot(repo.current(),true)
        val reread=AssistantModelPrivacy.world(assistantWorld(corrected,ContentPack.load(),now))
        assertEquals(listOf(manual.id),reread.activities.map {it.id})
        assertEquals(now-172800000,reread.activities.single().at)
        assertEquals(1500L,reread.activities.single().duration)
        assertEquals(stored.rawObservationIds,corrected.activities.single {it.id==manual.id}.rawObservationIds)
    }

    @Test fun twoLateCallbacksAndRetryCannotReviveAnyOfTheThreeErasureScopes() = test { repo ->
        for (erase in listOf<suspend () -> Unit>({ repo.deleteConversation("old") }, { repo.deleteCategory("conversations") }, { repo.reset() })) {
            val old = repo.beginAssistantCommit("old")
            erase()
            val newer = repo.beginAssistantCommit("new")
            repeat(3) { callback ->
                try { repo.commitAssistantTurn(old, turn("late-$callback", "old")); fail("Old generation must be refused") }
                catch (_: CancellationException) { }
            }
            repo.commitAssistantTurn(newer, turn("fresh", "new"))
            assertTrue(repo.conversation("old").isEmpty())
            assertEquals(listOf("fresh"), repo.conversation("new").map { it.id })
            repo.closeAssistantCommit(old)
            repo.deleteConversation("new")
        }
    }

    @Test fun aSuccessfulCallbackIsConsumedAndErasingAnotherThreadDoesNotCancelThisSend() = test { repo ->
        val live = repo.beginAssistantCommit("live")
        repo.deleteConversation("other")
        assertTrue(repo.assistantCommitCurrent(live))
        repo.commitAssistantTurn(live, turn("one", "live"))
        try { repo.commitAssistantTurn(live, turn("duplicate", "live")); fail("One send must write only once") }
        catch (_: CancellationException) { }
        assertEquals(listOf("one"), repo.conversation("live").map { it.id })
    }

    @Test fun disabledHealthExcludesImportedActivitiesFieldProvenanceReplayAndPrewarmButKeepsVoluntaryText() = test { repo ->
        val now = System.currentTimeMillis()
        val imported = Source(Origin.IMPORTED, "renamed-provider", "raw", now)
        val manual = Source(Origin.MANUAL, "same-provider-name", null, now)
        val health = Activity("health", "run", now, "UTC", duration = 7777, distanceM = 12345.0, sources = listOf(imported))
        val merged = health.copy(id = "merged", sources = listOf(manual), fieldSources = mapOf("duration" to imported))
        val own = Activity("own", "run", now, "UTC", duration = 1111, distanceM = 4321.0, sources = listOf(manual))
        val fileSource = imported.copy(recordId = "tcx:synthetic:0", dataDomain = SourceDataDomain.USER_FILE)
        val file = own.copy(id = "file", sources = listOf(fileSource), rawObservationIds = setOf(fileSource.recordId!!))
        val legacySource = fileSource.copy(recordId = "tcx:synthetic:1", dataDomain = null)
        val legacyFile = file.copy(id = "legacy-file", sources = listOf(legacySource), rawObservationIds = setOf(legacySource.recordId!!))
        for (canonical in listOf(file, legacyFile)) {
            val rawId = canonical.rawObservationIds.single()
            val raw = RawActivityObservation(rawId, canonical.copy(rawObservationIds = emptySet()), receivedAt = now)
            repo.put("raw_activity", raw.id, Codec.json.encodeToString(raw), at = now, source = "tcx", sourceId = raw.id)
        }
        for (a in listOf(health, merged, own, file, legacyFile)) repo.put("activity", a.id, Codec.json.encodeToString(a))
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = false)))
        val old = turn("health-turn", "thread").copy(userText = "Texte volontaire conservé", answer = "7777 valeur Santé",
            engineFacts = listOf("12345 valeur Santé"), healthContextUsed = true)
        repo.put("assistant_turn", old.id, Codec.json.encodeToString(old))
        val ordinary = turn("ordinary", "thread").copy(at = 2000, answer = "Réponse historique ordinaire", healthContextUsed = false)
        repo.put("assistant_turn", ordinary.id, Codec.json.encodeToString(ordinary))
        val state = Snapshot(repo.current(), true)
        val domain = assistantWorld(state, ContentPack.load(), now)
        val world = AssistantModelPrivacy.world(domain)
        assertEquals(setOf("own", "file", "legacy-file"), world.activities.map { it.id }.toSet())
        assertEquals(domain.input.copy(settings=domain.input.settings.copy(assistantHealthAccess=world.settings.assistantHealthAccess)), world.input)
        assertEquals(state.activities, world.input.activities)
        assertEquals(setOf("own", "file", "legacy-file"), AssistantModelPrivacy.readerWorld(world).input.activities.map { it.id }.toSet())
        val warmed = assistantConversation(repo, state, ContentPack.load(), "thread", now)
        val replay = warmed.replay.toString()
        assertTrue(replay.contains("Texte volontaire conservé")); assertTrue(replay.contains("Réponse historique ordinaire"))
        assertFalse(replay.contains("7777")); assertFalse(replay.contains("12345"))
        var sent: ChatConversation? = null; var message = ""
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic-capture"
            override suspend fun chat(conversation: ChatConversation, text: String, onChunk: (String) -> Unit): ChatReply {
                sent = conversation; message = text; return ChatReply("Je peux expliquer une recette de cuisine.")
            }
        }
        interpretAssistant(repo, state, ContentPack.load(), backend, "Explique une recette de cuisine", "thread",
            resumeNote = "Nous sommes une nouvelle journée ; les messages précédents décrivent le passé.")
        val envelope = sent.toString() + message
        assertFalse(envelope.contains("7777")); assertFalse(envelope.contains("12345"))
        assertTrue(message.contains("recette de cuisine")); assertTrue(message.contains("Reprise temporelle"))
        assertTrue(repo.conversation("thread").last().actions.isEmpty())
        repo.put("settings", "preferences", Codec.json.encodeToString(Settings(assistantHealthAccess = true)))
        val enabled = AssistantModelPrivacy.world(assistantWorld(Snapshot(repo.current(), true), ContentPack.load(), now))
        assertEquals(5, enabled.activities.size)
        for (allowed in listOf(false, true)) {
            message = ""
            val outcome = AssistantTurnRunner.run("Texte volontaire 424242", enabled.copy(settings = enabled.settings.copy(assistantHealthAccess = allowed)),
                emptyList(), "typed-health-$allowed", ContentPack.assistantChatInstructions(), backend, true,
                healthAnswer = AssistantHealthAnswer("Résultat 989898", listOf("Mesure locale 989898")))
            assertFalse("No health value without access", (message + outcome.answer).contains("989898") && !allowed)
            if (allowed) assertTrue(message.contains("989898"))
            // Without access the app may answer locally; when the model is called, the voluntary text is kept.
            if (message.isNotEmpty()) assertTrue(message.contains("Texte volontaire 424242"))
            else assertFalse(allowed)
        }
    }

    @Test fun voluntaryAnswerAndDiagnosticCopiesCarryTheSystemSensitiveMarker() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        for (label in listOf("Réponse", "Diagnostic")) {
            SensitiveClipboard.copy(context, label, "SYNTHETIC-private-copy")
            assertTrue(clipboard.primaryClipDescription!!.extras!!.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))
            assertEquals("SYNTHETIC-private-copy", clipboard.primaryClip!!.getItemAt(0).text.toString())
        }
    }
}
