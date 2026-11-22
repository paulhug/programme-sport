package com.programmesport

import kotlin.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

/** Actual runner/backend boundary, synthetic journal only; never starts inference or a provider. */
class AssistantPrivateCalculationPublicationTest {
    private val pack = ContentPack.load()
    private val now = 1794561600000L
    private val settings = Settings(assistantHealthAccess = false, easyPace = 390)
    private fun immediate(block: suspend () -> Unit) {
        var result: Result<Unit>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        requireNotNull(result).getOrThrow()
    }
    private class Capture : LocalChatBackend {
        override val modelId = "synthetic-publication-capture"
        var calls = 0
        var payload = ""
        override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
            calls++; payload = conversation.preface + message + conversation.library.values.joinToString()
            return ChatReply("Les informations disponibles ont été relues sans effectuer de changement.")
        }
    }
    private fun world(privateActivity: Boolean = false, pains: Boolean = false, planned: Boolean = false): AssistantWorld {
        val activities = (if (!privateActivity) emptyList() else listOf(Activity("private-realization", "run", now - 86400000,
            "Europe/Paris", duration = 7200, distanceM = 24321.0, rpe = 9.0,
            sources = listOf(Source(Origin.IMPORTED, "SYNTHETIC_PRIVATE_HEALTH_SOURCE", at = now - 86400000, dataDomain = SourceDataDomain.HEALTH))))) +
            if (planned) listOf(Activity("public-plan", "run", now + 3600000, "Europe/Paris", duration = 1200,
                sources = listOf(Source(Origin.MANUAL, "Public plan", at = now)), state = ActivityState.PLANNED)) else emptyList()
        val pain = if (!pains) emptyList() else (1..3).map { index ->
            Pain("synthetic-pain-$index", "genou", "gauche", 2, now - index * 86400000L, "Synthetic private declaration", setOf("zone"))
        }
        val input = Input(activities, emptyList(), pain, pack.equipment.map { it.copy(confirmed = true) }, settings)
        val entries = activities.map { Entry("head-${it.id}", it.id, "activity", it.at, now, it.zone, Codec.json.encodeToString(it)) }
        return AssistantWorld(pack, input, emptyList(), activities = activities, pain = pain, settings = settings, now = now,
            zone = java.time.ZoneId.of("Europe/Paris"), activityProvenance = CanonicalActivityProvenance.fromCurrent(entries))
    }

    @Test fun aPublicPlanningQuestionNeverSendsTheStoredPainRecurrenceCountOrItsWindowToABackend() = immediate {
        val original = world(pains = true)
        val backend = Capture()
        val outcome = AssistantTurnRunner.run("Qu’est-ce que j’ai prévu ?", original, emptyList(), "thread", "Synthetic instructions", backend, true)
        assertEquals("Private recurrence leaked into actual backend payload: ${backend.payload}", 0, backend.calls)
        assertFalse(backend.payload.contains("signalée 3 fois"))
        assertEquals(AssistantEngine.DETERMINISTIC, outcome.report.engine)
        AssistantModelPrivacy.world(original).input.let { kept -> assertEquals(original.input, kept.copy(settings = original.input.settings)); assertSame(original.input.pain, kept.pain) }
        assertTrue(original.input.pain.size == 3)
    }

    @Test fun readingAnExistingPublicPlanStillUsesTheBackendWithoutPrivateProactivePainNotices() = immediate {
        val original = world(pains = true, planned = true)
        val backend = Capture()
        val outcome = AssistantTurnRunner.run("Qu’est-ce que j’ai prévu ?", original, emptyList(), "thread", "Synthetic instructions", backend, true)
        assertEquals(1, backend.calls)
        assertFalse(backend.payload.contains("signalée 3 fois"))
        assertFalse(outcome.plan.facts.any { "signalée 3 fois" in it })
        assertTrue(outcome.plan.facts.any { "Planning des 7 prochains jours" in it })
        assertEquals(3, original.input.pain.size)
    }

    @Test fun truePrivateDoseCalculationsRemainLocalWithExistingActionsAndTheirHistoryIsNotReplayedAfterward() = immediate {
        val original = world(privateActivity = true)
        val backend = Capture()
        var arbiterCalls = 0
        val questions = listOf("Que me conseilles-tu aujourd’hui ?", "Qu’est-ce que j’ai prévu ?", "Prépare-moi une séance de course de 30 minutes", "Fais la revue de ma semaine")
        questions.forEachIndexed { index, text ->
            val outcome = AssistantTurnRunner.run(text, original, emptyList(), "thread-$index", "Synthetic instructions", backend, true,
                arbiter = { _, _ -> arbiterCalls++; null })
            assertEquals(text, 0, backend.calls)
            assertEquals(text, 0, arbiterCalls)
            assertEquals(text, AssistantEngine.DETERMINISTIC, outcome.report.engine)
            assertTrue(text, outcome.plan.facts.any { "Santé — proposition calculée" in it })
            assertTrue(outcome.answer.isNotBlank())
            val turn = AssistantTurn("calculated-$index", "thread-$index", now, text, outcome.answer, "moteur", engineFacts = outcome.plan.facts)
            val replay = AssistantModelPrivacy.history(listOf(turn), false).single()
            assertFalse(replay.answer.contains("24321"))
            assertTrue(replay.answer.contains("Contexte Santé précédent non transmis"))
            if (text.startsWith("Prépare-moi")) assertTrue(outcome.plan.actions.any { it.kind == AssistantActions.OPEN_ON_DEMAND })
            if (text.startsWith("Fais la revue")) assertTrue(outcome.plan.actions.any { it.kind == AssistantActions.ASK && it.target == "Prépare ma semaine proposée" })
        }
        assertEquals(24321.0, original.input.activities.single().distanceM!!, 0.0)
        AssistantModelPrivacy.world(original).input.let { kept -> assertEquals(original.input, kept.copy(settings = original.input.settings)); assertSame(original.input.pain, kept.pain) }
    }

    @Test fun explanationOfAPublicProgrammeKeepsTheBackendButNoPrivateCurrentReferenceOrOldHealthHistory() = immediate {
        val base = world(privateActivity = true)
        val privateWork = base.activities.single().copy(sport = "strength", distanceM = null, sets = listOf(
            SetResult("private-set", "bench-step", "bench", Block.MAIN, 1, now - 86400000,
                Load(LoadKind.BAR_TOTAL, 113.37, "bar20", 20.0), reps = 5, rir = 3, rpe = 7.0, techniqueOk = true)))
        val phrase = "Programme de musculation : développé couché 140 kg (actuellement 60 kg)"
        val goal = Goal("ambition-123e4567-e89b-12d3-a456-426614174020", phrase, null, "free", null, "", 1.0, null,
            GoalStatus.ACTIVE, now - 1000, now - 1000)
        val original = base.copy(activities = listOf(privateWork), goals = listOf(goal), input = base.input.copy(activities = listOf(privateWork), goals = listOf(goal)),
            activityProvenance = CanonicalActivityProvenance.fromCurrent(listOf(Entry("private-head", privateWork.id, "activity", privateWork.at,
                now, privateWork.zone, Codec.json.encodeToString(privateWork)))))
        val sheet = com.programmesport.programme.ProgramSheet.parse(phrase, java.time.Instant.ofEpochMilli(now).atZone(original.zone).toLocalDate(), pack.exercises)
        val privateReferences = com.programmesport.programme.ProgramReferences.read(sheet, original.input, emptyList(), now).filter { it.measured != null }
        assertTrue(privateReferences.isNotEmpty()) // The original domain still knows the reference.
        val old = AssistantTurn("old", "thread", now - 1000, "Question précédente", "SYNTHETIC_OLD_HEALTH 24321", "fixture",
            engineFacts = listOf("Santé — SYNTHETIC_OLD_HEALTH"), selectedContext = AssistantContextSelection("activity", privateWork.id), healthContextUsed = true)
        val backend = Capture()
        AssistantTurnRunner.run("Explique ce programme et ses repères actuels.", original, listOf(old), "thread", "Synthetic instructions", backend, true)
        assertEquals(1, backend.calls)
        privateReferences.forEach { assertFalse(backend.payload, backend.payload.contains(com.programmesport.programme.ProgramReferences.lineFr(it))) }
        assertFalse(backend.payload.contains("SYNTHETIC_PRIVATE_HEALTH_SOURCE")); assertFalse(backend.payload.contains("SYNTHETIC_OLD_HEALTH"))
        assertFalse(backend.payload.contains("113.37")); assertFalse(backend.payload.contains("24321"))
        assertFalse(backend.payload.contains(privateWork.id))
        assertEquals(listOf(privateWork), original.input.activities)
    }

    @Test fun anActualOnlineToolUsesOriginalSafetyContextAndRefusesBeforePublishingPrivateDoseFacts() = immediate {
        val original = world(privateActivity = true)
        var result = ""
        val backend = object : LocalChatBackend {
            override val modelId = "synthetic-tool-capture"
            override val supportsTools = true
            override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                result = requireNotNull(conversation.toolbox).execute("preparer_seance", """{"demande":"Prépare une séance de course de 30 minutes"}""")
                return ChatReply("Ce calcul reste disponible dans l’application.")
            }
        }
        AssistantTurnRunner.run("Explique la différence entre endurance et vitesse.", original, emptyList(), "tools", "Synthetic instructions", backend, true)
        assertTrue(result.contains("contraintes de santé privées"))
        assertFalse(result.contains("24321")); assertFalse(result.contains("SYNTHETIC_PRIVATE_HEALTH_SOURCE"))
        assertEquals(1, original.input.activities.size)
    }
}
