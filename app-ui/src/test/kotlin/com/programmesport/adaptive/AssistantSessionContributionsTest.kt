package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.chemin.c6.AmbitionProtocols
import kotlinx.coroutines.*
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** SQLite + actual contribution reader; the model and delayed transport are synthetic. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class AssistantSessionContributionsTest {
    private val pack = ContentPack.load()
    private val now = System.currentTimeMillis()
    private val zone = ZoneId.of("Europe/Paris")
    private val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg)"
    private val publicId = "ambition-123e4567-e89b-12d3-a456-426614174020"
    private val privateId = "ambition-123e4567-e89b-12d3-a456-426614174021"
    private fun goal(id: String, text: String) = Goal(id, text, null, "free", null, "", 1.0, null,
        GoalStatus.ACTIVE, now - 1000, now - 1000, ambitionConfiguration = AmbitionProtocols.configure(text, pack, emptyList()))
    private fun settings(allowed: Boolean) = Settings(timeZoneId = zone.id, assistantHealthAccess = allowed, localAssistantEnabled = true)
    private fun database(block: suspend (Repository) -> Unit) = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), LocalDatabase::class.java).build()
        try {
            val repo = Repository(db, Clock.fixed(Instant.ofEpochMilli(now), zone))
            repo.put("settings", "preferences", Codec.json.encodeToString(settings(false)))
            repo.put("goal", publicId, Codec.json.encodeToString(goal(publicId, phrase)))
            block(repo)
        } finally { db.close() }
    }
    private fun finished(): Session {
        val base = pack.templates.first { it.id == "foundation" }
        val step = Step("bench-step", "bench", Block.MAIN, 1, reps = 5,
            load = Load(LoadKind.BAR_TOTAL, 60.0, "bar20", 20.0), rest = 60,
            instruction = "Série synthétique propre.", purpose = "Repère de charge saisi.")
        var session = SessionReducer.start("chosen-session", base.copy(id = "synthetic-contribution", calibration = false,
            steps = base.steps.filter { it.block == Block.WARMUP } + step + base.steps.filter { it.block == Block.COOLDOWN }), now - 600000)
        var tick = 0
        fun act(kind: ActionKind, result: SetResult? = null) {
            tick++
            session = SessionReducer.apply(session, Action("act-$tick", session.id, kind, now - 600000 + tick * 1000,
                tick * 1000L, "synthetic-boot", result))
        }
        while (session.current != null) {
            val current = session.plan.steps.single { it.id == session.current }
            act(ActionKind.VALIDATE, SetResult("set-$tick", current.id, current.exercise, current.block,
                session.actual.count { it.step == current.id } + 1, now - 600000 + tick * 1000,
                current.load, reps = current.reps, seconds = current.seconds, rir = 4, rpe = 6.0,
                techniqueOk = true, perSide = current.perSide))
            act(ActionKind.READY)
        }
        act(ActionKind.FINISH)
        return session
    }
    private suspend fun save(repo: Repository): Pair<Session, Activity> {
        val session = finished()
        val activity = SessionReducer.activity(session, zone.id)
        repo.put("session", session.id, Codec.json.encodeToString(session))
        // Guided completion publishes this exact reducer activity without import/raw fusion.
        repo.put("activity", activity.id, Codec.json.encodeToString(activity))
        return session to activity
    }
    private suspend fun read(repo: Repository, id: String, kind: String = "activity") =
        AssistantSessionContributions.read(repo, pack, id, AssistantContextSelection(kind, id), repo.beginAssistantCommit("reader"), false)

    @Test fun actualSessionContextFeedsCanonicalModelFactsToBackendAndSavedTurnWithoutDomainWrites() = database { repo ->
        val (session, activity) = save(repo)
        val expected = repo.sessionAmbitionContributions(activity.id, pack) { false }.modelFacts(false)
        assertTrue(expected.any { it.contains("Repère admis") })
        val before = repo.current().filterNot { it.kind == "assistant_turn" }
        var seen = ""
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic-contribution-reader"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                seen = conversation.preface + "\n" + message
                return ChatReply("Les faits du bilan sont disponibles avec leurs limites.")
            }
        }
        val reply = interpretAssistant(repo, Snapshot(repo.current(), true), pack, backend,
            "Explique les contributions de cette séance aux repères de mes ambitions.", "model-thread",
            selectedContext = AssistantContextSelection("session", session.id))
        expected.forEach { assertTrue(it, seen.contains(it)); assertTrue(it, reply.turn.engineFacts.joinToString("\n").contains(it)) }
        assertEquals(before, repo.current().filterNot { it.kind == "assistant_turn" })
        assertEquals(reply.turn, repo.conversation("model-thread").single())
        assertFalse(reply.turn.confirmed)
        assertEquals(false, reply.turn.healthContextUsed)
    }

    @Test fun correctionUsesTheTrueActivityPredecessorAndNeverCallsItSportingProgress() = database { repo ->
        val (_, activity) = save(repo)
        val corrected = activity.copy(corrected = true, sets = activity.sets.map {
            if (it.exercise == "bench") it.copy(load = Load(LoadKind.BAR_TOTAL, 70.0, "bar20", 20.0)) else it
        })
        repo.saveActivity(corrected, pack)
        val actual = repo.sessionAmbitionContributions(activity.id, pack) { false }
        assertEquals(activity, actual.beforeActivity)
        assertEquals(corrected, actual.afterActivity)
        assertTrue(actual.ambitions.flatMap { it.rows }.flatMap { it.changes }.any {
            it.kind == com.programmesport.programme.SessionAmbitionContributions.ChangeKind.CORRECTED
        })
        val before = repo.current()
        val prepared = read(repo, activity.id)
        assertEquals(actual.modelFacts(false), prepared.facts)
        assertTrue(prepared.facts.any { it.contains("changement de données n’est pas un progrès sportif") })
        assertEquals(before, repo.current())
    }

    @Test fun independentlyCorrectedActivityCannotBeMergedIntoAnOldSessionRecap() = database { repo ->
        val (session, activity) = save(repo)
        repo.saveActivity(activity.copy(corrected = true, sets = activity.sets.map {
            if (it.exercise == "bench") it.copy(reps = 4) else it
        }), pack)
        try { read(repo, session.id, "session"); fail("Contradictory session and activity must be refused") }
        catch (_: IllegalArgumentException) { }
        val activityFacts = read(repo, activity.id)
        assertTrue(activityFacts.facts.any { it.contains("4 répétitions") })
        assertTrue(repo.conversation("reader").isEmpty())
    }

    @Test fun sportActivityKeepsPublicFactsButWithholdsAnEntireMixedBodyAmbitionUntilAuthorized() = database { repo ->
        val (_, activity) = save(repo)
        val mixed = goal(privateId, "$phrase ; perdre du gras")
        repo.put("goal", mixed.id, Codec.json.encodeToString(mixed))
        val local = repo.sessionAmbitionContributions(activity.id, pack) { false }
        assertTrue(local.ambitions.single { it.id == mixed.id }.healthSensitive)
        val denied = read(repo, activity.id)
        assertEquals(local.modelFacts(false), denied.facts)
        assertFalse(denied.facts.any { it.contains(AssistantModelPrivacy.BODY_GOAL_MARKER) || it.contains("gras") })
        assertTrue(denied.facts.any { it.contains("Repère admis") })
        repo.put("settings", "preferences", Codec.json.encodeToString(settings(true)))
        val allowed = read(repo, activity.id)
        assertTrue(allowed.healthAllowed)
        assertTrue(allowed.facts.any { it.startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER) })
    }

    @Test fun revokedThenRegrantedConsentDuringAwaitCannotPublishAnOldProjection() = database { repo ->
        val (_, activity) = save(repo)
        repo.put("settings", "preferences", Codec.json.encodeToString(settings(true)))
        val lease = repo.beginAssistantCommit("reader")
        var rejected = false
        try {
            AssistantSessionContributions.read(repo, pack, activity.id, AssistantContextSelection("activity", activity.id), lease, false) { id, allowed ->
                val projection = repo.sessionAmbitionContributions(id, pack, allowed)
                repo.put("settings", "preferences", Codec.json.encodeToString(settings(false)))
                repo.put("settings", "preferences", Codec.json.encodeToString(settings(true)))
                projection
            }
        } catch (_: IllegalArgumentException) { rejected = true }
        assertTrue(rejected)
        assertTrue(repo.conversation("reader").isEmpty())
    }

    @Test fun privateActivityIsDeniedBeforeLoaderAndAnInvalidatedLeaseCannotPublishAfterAwait() = database { repo ->
        val (_, activity) = save(repo)
        val privateActivity = activity.copy(sources = listOf(Source(Origin.IMPORTED, "Synthetic source", activity.id, now,
            dataDomain = SourceDataDomain.HEALTH)))
        repo.saveActivity(privateActivity, pack)
        var calls = 0
        try {
            AssistantSessionContributions.read(repo, pack, activity.id, AssistantContextSelection("activity", activity.id),
                repo.beginAssistantCommit("reader"), false) { _, _ -> calls++; error("Must not load") }
            fail("Private source must be refused before loader")
        } catch (_: IllegalArgumentException) { }
        assertEquals(0, calls)
        repo.put("settings", "preferences", Codec.json.encodeToString(settings(true)))
        try {
            AssistantSessionContributions.read(repo, pack, activity.id, AssistantContextSelection("activity", activity.id),
                repo.beginAssistantCommit("reader"), false) { id, allowed ->
                val projection = repo.sessionAmbitionContributions(id, pack, allowed)
                repo.deleteConversation("reader")
                projection
            }
            fail("Old lease must be cancelled")
        } catch (_: CancellationException) { }
        assertTrue(repo.conversation("reader").isEmpty())
    }

    @Test fun realReadToolRejectsAnInventedIdAndUsesExactExplicitSource() = database { repo ->
        val (_, activity) = save(repo)
        val tool = AssistantSessionContributionsTool(repo, pack, "Explique les contributions de ce bilan.",
            AssistantContextSelection("activity", activity.id), repo.beginAssistantCommit("tool-thread"), false)
        val before = repo.current()
        val invented = tool.run(buildJsonObject { put("activity_id", "invented-activity") })
        assertTrue(invented.text.contains("aucun identifiant"))
        assertTrue(tool.run(buildJsonObject { put("activity_id", 42) }).text.contains("chaîne exacte"))
        val expected = repo.sessionAmbitionContributions(activity.id, pack) { false }.modelFacts(false)
        val valid = tool.run(buildJsonObject { put("activity_id", activity.id) })
        expected.forEach { assertTrue(valid.text, valid.text.contains(it)) }
        assertEquals(before, repo.current())
    }

    @Test fun manualTransportAddedByTheRealJournalSaveDoesNotBlockPublicContributionsOrLoseRawEvidence() = database { repo ->
        val session = finished()
        repo.saveActivity(SessionReducer.activity(session, zone.id), pack)
        val before = repo.current()
        val canonical = Snapshot(before, true).activities.single()
        assertTrue(canonical.rawObservationIds.isNotEmpty())
        val projection = read(repo, canonical.id)
        assertTrue(projection.facts.any { it.contains("Repère admis") })
        assertFalse(projection.healthAllowed)
        assertEquals(canonical.rawObservationIds, projection.snapshot.activities.single().rawObservationIds)
        assertEquals(before, repo.current())
    }
}
