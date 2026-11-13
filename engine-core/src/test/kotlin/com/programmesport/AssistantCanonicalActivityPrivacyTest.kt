package com.programmesport

import kotlin.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Capture actual payload/read boundaries while keeping the original safety input unchanged. */
class AssistantCanonicalActivityPrivacyTest {
    private val now = AssistantTestProfile.NOW
    private val rawId = "manual:public-run"
    private val public = Activity("public-run", "run", now - 1000, "Europe/Paris", duration = 2222, distanceM = 4444.0,
        sources = listOf(Source(Origin.MANUAL, "Manual sport", at = now - 1000)), rawObservationIds = setOf(rawId))
    private val health = public.copy(id = "health-run", sport = "SYNTHETIC_SECRET_SPORT", distanceM = 9876.0,
        sources = listOf(Source(Origin.IMPORTED, "Renamed public label", at = now, dataDomain = SourceDataDomain.HEALTH)), rawObservationIds = emptySet())
    private val unresolved = public.copy(id = "unknown-run", sport = "SYNTHETIC_UNKNOWN_SPORT",
        sources = listOf(Source(Origin.IMPORTED, "Voluntary file label", at = now, dataDomain = SourceDataDomain.USER_FILE)),
        rawObservationIds = setOf("missing-proof"))
    private val activities = listOf(public, health, unresolved)
    private fun entry(a: Activity) = Entry("head-${a.id}", a.id, "activity", a.at, now, a.zone, Codec.json.encodeToString(a))
    private val entries = activities.map(::entry) + Entry("raw-head", rawId, "raw_activity", now, now, public.zone,
        Codec.json.encodeToString(RawActivityObservation(rawId, public.copy(rawObservationIds = emptySet()),
            application = "Programme Sport", receivedAt = now)), source = "manual", sourceId = rawId)
    private fun world(allowed: Boolean = false): AssistantWorld {
        val base = AssistantTestProfile.world(settings = Settings(assistantHealthAccess = allowed), goals = emptyList(), pain = emptyList(), tests = emptyList())
        return base.copy(activities = activities, observations = emptyList(), input = base.input.copy(activities = activities),
            activityProvenance = CanonicalActivityProvenance.fromCurrent(entries))
    }
    private fun immediate(block: suspend () -> Unit) {
        var result: Result<Unit>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        requireNotNull(result).getOrThrow()
    }

    @Test fun canonicalProjectionNeverReplacesTheOriginalDomainInputAndRemainsIdempotent() {
        val original = world()
        val visible = AssistantModelPrivacy.world(original)
        val model = AssistantModelPrivacy.modelWorld(visible)
        // Only the denial flag is copied into nested settings (7e6e6ac9c); clinical input stays identical.
        assertEquals(original.input, visible.input.copy(settings = original.input.settings)); assertEquals(original.input, model.input.copy(settings = original.input.settings))
        assertSame(original.input.activities, visible.input.activities)
        assertSame(activities, original.input.activities)
        assertEquals(activities, model.input.activities)
        assertEquals(listOf(public.id), model.activities.map { it.id })
        assertTrue(model.activities.single().rawObservationIds.isEmpty())
        assertEquals(setOf(rawId), original.activities.first().rawObservationIds)
        assertEquals(model.activities, AssistantModelPrivacy.modelWorld(model).activities)
        assertSame(original.activityProvenance, original.sources.activityProvenance)
        assertEquals(model.activities, AssistantModelPrivacy.sources(original.sources).activities)
        val reader = AssistantModelPrivacy.readerWorld(original)
        assertEquals(model.activities, reader.input.activities)
        assertNotSame(original.input, reader.input)
        assertEquals(activities, original.input.activities)
        assertFalse(AssistantModelPrivacy.toolAllowed("preparer_seance", original))
        val cloudDenied = world(true).copy(settings = Settings(assistantHealthAccess = false))
        val cloudReader = AssistantModelPrivacy.readerWorld(cloudDenied)
        assertFalse(cloudReader.input.settings.assistantHealthAccess)
        assertTrue(cloudDenied.input.settings.assistantHealthAccess)
    }

    @Test fun explicitHealthAccessPreservesExactCanonicalProvenanceAndLegacyFallbackRemainsAvailable() {
        val allowed = world(true)
        val projected = AssistantModelPrivacy.modelWorld(allowed)
        activities.zip(projected.activities).forEach { (before, after) -> assertSame(before, after) }
        assertSame(allowed.input, projected.input)
        assertEquals(setOf(rawId), projected.activities.first().rawObservationIds)
        val legacy = allowed.copy(activityProvenance = null)
        assertSame(legacy, AssistantModelPrivacy.world(legacy))
        assertSame(legacy.sources.let { AssistantModelPrivacy.sources(it) }.settings, legacy.settings)
        assertTrue(AssistantModelPrivacy.containsHealth(public)) // Coarse API is deliberately not globally weakened.
    }

    @Test fun trustedReadersReceiveOnlyTheExactPublicProjectionAndUnknownFileNeverInvokesThem() {
        var seen: AssistantWorld? = null
        var calls = 0
        val original = world().copy(objectReader = AssistantObjectReader { _, input ->
            calls++; seen = input
            ObjectReading("Canonical public reading", "activity", emptyList(), listOf("Public source fact"), emptyList(), emptyList(), emptyList())
        })
        val result = AssistantSelectedContext.resolve(AssistantContextSelection("activity", public.id), original)
        assertTrue(result.facts.contains("Public source fact"))
        assertEquals(listOf(public.id), seen!!.activities.map { it.id })
        assertEquals(seen!!.activities, seen!!.input.activities)
        assertEquals(activities, original.input.activities)
        assertFalse(AssistantModelPrivacy.containsHealth(unresolved)) // A USER_FILE label alone used to bypass the coarse filter.
        val denied = AssistantSelectedContext.resolve(AssistantContextSelection("activity", unresolved.id), original)
        assertTrue(denied.facts.any { it.startsWith("Santé —") }); assertEquals(1, calls)
        val stale = original.copy(activities = listOf(public.copy(distanceM = 9999.0)))
        val refused = AssistantSelectedContext.resolve(AssistantContextSelection("activity", public.id), stale)
        assertTrue(refused.facts.any { "source de cette activité a changé" in it }); assertEquals(1, calls)
        CapabilityCatalog.execute(CapabilityRequest.ReadObject(AssistantContextSelection("exercise", "bench")),
            CapabilityContext(original, CapabilityCaller.COPILOT, "Explique ce mouvement"))
        assertEquals(2, calls)
        assertEquals(listOf(public.id), seen!!.input.activities.map { it.id })
    }

    @Test fun actualRunnerPayloadAndDirectProfileWithholdPrivateSourcesButKeepTheProvedManualSport() = immediate {
        val original = world()
        val recordedPayloads = entries.map { it.payload }
        var payload = ""
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic"
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                payload = conversation.preface + message + conversation.library.values.joinToString()
                return ChatReply("Les faits disponibles décrivent cette activité et leurs limites.")
            }
        }
        val result = AssistantTurnRunner.run("Explique cette activité", original, emptyList(), "thread", "Synthetic instructions",
            backend, true, selectedContext = AssistantContextSelection("activity", public.id))
        assertTrue(payload.contains("4444"))
        assertFalse(payload.contains("SYNTHETIC_SECRET")); assertFalse(payload.contains("SYNTHETIC_UNKNOWN"))
        assertTrue(result.plan.facts.any { "4444" in it })
        val profile = AthleteContext.compose("Explique mes sorties et mon endurance", original.sources, 6000, now)
        assertFalse(profile.contains("SYNTHETIC_SECRET")); assertFalse(profile.contains("SYNTHETIC_UNKNOWN"))
        assertEquals(activities, original.input.activities)
        assertEquals(public, Codec.json.decodeFromString<Activity>(entries.first().payload))
        assertEquals(recordedPayloads, entries.map { it.payload })
    }
}
