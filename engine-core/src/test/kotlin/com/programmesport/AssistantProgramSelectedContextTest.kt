package com.programmesport

import java.time.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.coroutines.startCoroutine

class AssistantProgramSelectedContextTest {
    private val pack = ContentPack.load()
    private val now = Instant.parse("2026-11-13T12:00:00Z").toEpochMilli()
    private val zone = ZoneId.of("Europe/Paris")
    private val parent = GoalProgram("parent", "Cap sportif", created = now, modified = now, goalOrder = listOf("child"))
    private fun goal(id: String, program: String? = parent.id) = Goal(id, "Distance régulière $id", "aerobic", "exercise_run_distance", 10000.0, "m",
        1.0, now + 86400000L, GoalStatus.ACTIVE, now, now, programId = program, inheritProgramDeadline = true)
    private fun world(programs: List<GoalProgram> = listOf(parent), goals: List<Goal> = listOf(goal("child")), health: Boolean = false): AssistantWorld {
        val settings = Settings(timeZoneId = zone.id, assistantHealthAccess = health)
        return AssistantWorld(pack, Input(emptyList(), goals, emptyList(), pack.equipment, settings), goals, programs,
            settings = settings, now = now, zone = zone)
    }
    @Test fun programContextRoundTripsWithoutAnotherKindOrAnyExtraSerializedField() {
        val selected = AssistantContextSelection("program", parent.id)
        val encoded = Codec.json.encodeToString(AssistantContextSelection.serializer(), selected)
        assertEquals(selected, Codec.json.decodeFromString(AssistantContextSelection.serializer(), encoded))
        assertFalse(encoded.contains("Cap sportif")); assertFalse(encoded.contains("target"))
    }
    @Test fun exactParentAndItsOwnChildrenAreReadWithoutSelectingAnUnrelatedFirstGoal() {
        val unrelated = goal("unrelated", "other").copy(name = "NEVER FIRST GOAL", target = 99999.0)
        val evidence = AssistantSelectedContext.resolve(AssistantContextSelection("program", parent.id), world(goals = listOf(unrelated, goal("child"))))
        val facts = evidence.facts.joinToString("\n")
        assertTrue(facts.contains("Cap sportif")); assertTrue(facts.contains("Distance régulière child"))
        assertFalse(facts.contains("NEVER FIRST GOAL")); assertFalse(facts.contains("99999"))
        assertFalse(facts.contains("Échéance effective")) // explicit null parent deadline suppresses old child's date
        assertTrue(facts.contains("Aucune échéance héritée"))
        assertEquals(listOf(AssistantActions.OPEN_PROGRAM), evidence.actions.map { it.kind })
        assertEquals(listOf(parent.id), evidence.actions.map { it.target })
    }
    @Test fun pausedParentRemainsPausedAndDeletedParentNeverFallsBackToItsRemainingChild() {
        val paused = parent.copy(status = GoalProgramStatus.PAUSED)
        val selected = AssistantContextSelection("program", parent.id)
        assertTrue(AssistantSelectedContext.resolve(selected, world(programs = listOf(paused))).facts.any { it.contains("pas actif") })
        val missing = world(programs = emptyList())
        assertNotNull(AssistantSelectedContext.missing(selected, missing))
        val evidence = AssistantSelectedContext.resolve(selected, missing)
        assertTrue(evidence.actions.isEmpty()); assertFalse(evidence.facts.joinToString().contains("Distance régulière child"))
    }
    @Test fun bodyInParentDescriptionOrAnyLinkedChildWithholdsTheEntireMetadataWithoutHealthConsent() {
        val privateParent = parent.copy(title = "PRIVATE TITLE", description = "Perdre du gras et atteindre 70 kg")
        val selected = AssistantContextSelection("program", parent.id)
        val local = world(programs = listOf(privateParent))
        val evidence = AssistantSelectedContext.resolve(selected, local)
        val text = evidence.facts.joinToString()
        assertTrue(text.contains(AssistantModelPrivacy.BODY_GOAL_MARKER))
        assertFalse(text.contains("PRIVATE TITLE")); assertFalse(text.contains("70")); assertFalse(text.contains("gras"))
        assertTrue(AssistantModelPrivacy.modelWorld(local).programs.isEmpty())
        val body = goal("body").copy(metric = "weight", exerciseTarget = null, unit = "kg", target = 77.0)
        assertTrue(AssistantModelPrivacy.modelWorld(world(goals = listOf(body))).programs.isEmpty())
        assertNull(AssistantSelectedContext.missing(AssistantContextSelection("goal", body.id), world(goals = listOf(body))))
        val allowed = AssistantSelectedContext.resolve(selected, world(programs = listOf(privateParent), health = true))
        assertTrue(allowed.facts.joinToString().contains("70"))
        assertTrue(allowed.facts.any { it.startsWith(AssistantModelPrivacy.BODY_GOAL_MARKER) })
    }
    @Test fun aMissingChosenAmbitionCannotRetargetTheOnlyOtherAmbitionButAnExplicitNewOneStillWorks() {
        val phrase = "Mon programme : développé couché 140 kg ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
        val other = goal("other", null).copy(name = phrase, metric = "free", quality = null, target = null, unit = "")
        val current = world(goals = listOf(other))
        val request = AssistantAmbitionCreation.read(phrase, current, AssistantContextSelection("goal", "deleted"))!!
        assertFalse(request.allowed); assertTrue(request.existing.isEmpty())
        assertTrue(AssistantAmbitionCreation.plan(request).actions.isEmpty())
        val newRequest = AssistantAmbitionCreation.read("Je veux un nouveau programme : " + phrase.substringAfter(": "), current,
            AssistantContextSelection("goal", "deleted"))!!
        assertTrue(newRequest.existing.isEmpty())
    }
    @Test fun parentProgramIsNeverReinterpretedAsASingleChildAmbition() {
        val phrase = "Mon programme : développé couché 140 kg ; 25 tractions ; 100 pompes en 3 min ; améliorer mon grip ; perdre du gras ; améliorer mon cardio"
        val child = goal("child").copy(name = phrase, metric = "free", quality = null, target = null, unit = "")
        val request = AssistantAmbitionCreation.read(phrase, world(goals = listOf(child)), AssistantContextSelection("program", parent.id))!!
        assertFalse(request.allowed); assertTrue(request.existing.isEmpty())
        assertTrue(AssistantAmbitionCreation.plan(request).actions.isEmpty())
    }
    @Test fun actualRunnerRefusesMissingGoalOrProgramBeforeAnyBackendOrArbiterCanRetarget() {
        var completed: Result<Unit>? = null
        suspend {
            val current = world(goals = listOf(goal("remaining-other")))
            var backendCalls = 0; var arbiterCalls = 0
            val capture = object : LocalChatBackend {
                override val modelId = "synthetic-unused"
                override val supportsTools = true
                override suspend fun chat(conversation: ChatConversation, message: String, onChunk: (String) -> Unit): ChatReply {
                    backendCalls++; return ChatReply("A forbidden alternative object")
                }
            }
            for (kind in listOf("goal", "program")) {
                val outcome = AssistantTurnRunner.run("Explique mon programme et prépare la prochaine séance.", current,
                    emptyList(), "missing-context", "Synthetic instructions", capture, true,
                    selectedContext = AssistantContextSelection(kind, "deleted"), arbiter = { _, _ -> arbiterCalls++; null })
                assertTrue(outcome.plan.actions.isEmpty()); assertTrue(outcome.plan.facts.isEmpty())
                assertFalse(outcome.answer.contains("remaining-other"))
                assertEquals(AssistantEngine.DETERMINISTIC, outcome.report.engine)
            }
            assertEquals(0, backendCalls); assertEquals(0, arbiterCalls)
        }.startCoroutine(object : kotlin.coroutines.Continuation<Unit> {
            override val context = kotlin.coroutines.EmptyCoroutineContext
            override fun resumeWith(result: Result<Unit>) { completed = result }
        })
        checkNotNull(completed).getOrThrow()
    }

}
