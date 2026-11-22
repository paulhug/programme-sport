package com.programmesport

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import org.junit.Assert.*
import org.junit.Test

/** D-25 (IA-3) : l'arbitre retire un aiguillage d'action faux, jamais une vraie demande, jamais la santé. */
class IntentArbiterTest {
    private val profile = AssistantTestProfile
    private val question = IntentVerdict(IntentVerdict.Kind.QUESTION, needsWeb = false)
    private val action = IntentVerdict(IntentVerdict.Kind.ACTION, needsWeb = false)

    private fun <T> runSuspend(block: suspend () -> T): T {
        var result: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { result = it })
        return result!!.getOrThrow()
    }
    private fun run(text: String, verdict: IntentVerdict?) = runSuspend {
        AssistantTurnRunner.run(text, profile.world(), emptyList(), "c", "Tu es l'assistant.", backend = null, modelEnabled = false,
            arbiter = { _, _ -> verdict })
    }

    @Test fun aQuestionIsNeverTurnedIntoThePlanOfTheGoal() {
        // Garde-fou du test lui-même : au moins une de ces phrases est bien aiguillée vers une action par les mots-clés.
        val phrases = listOf("Comment je peux préparer mon corps à mieux courir en général ?", "Un plan d'entraînement, ça marche comment en théorie ?",
            "Comment améliorer ma foulée ?", "Le plan pour progresser en course, c'est quoi le principe ?")
        assertTrue(phrases.map { AssistantTurnPlanner.plan(it, profile.world()).topic }.toString(),
            phrases.any { AssistantTurnPlanner.plan(it, profile.world()).topic in setOf(AssistantTopic.PLAN_REQUEST, AssistantTopic.TODAY_ADVICE, AssistantTopic.GOAL_FOLLOW_UP) })
        phrases.forEach { phrase ->
            val before = AssistantTurnPlanner.plan(phrase, profile.world())
            val after = run(phrase, question).plan
            if (before.topic in setOf(AssistantTopic.PLAN_REQUEST, AssistantTopic.TODAY_ADVICE, AssistantTopic.GOAL_FOLLOW_UP))
                assertEquals(phrase, AssistantTopic.KNOWLEDGE, after.topic)
            assertTrue(phrase, after.actions.none { it.kind == AssistantActions.OPEN_GOAL })
        }
    }

    @Test fun aRealRequestStaysARequest() {
        val asked = run("Fais-moi un programme de 90 min de renfo", action).plan
        assertEquals(AssistantTopic.ADAPT_SESSION, asked.topic)
        // Même un verdict « question » erroné ne retire pas une écriture reconnue.
        val recorded = run("J'ai couru 10 km hier en 52 minutes", question).plan
        assertEquals(AssistantTopic.RECORD, recorded.topic)
    }

    @Test fun painAndCalculationsAreNeverArbitrated() {
        val pain = "J'ai mal au genou droit depuis hier, j'adapte ma séance ?"
        assertEquals(AssistantTurnPlanner.plan(pain, profile.world()).topic, run(pain, question).plan.topic)
        assertEquals(AssistantTopic.PACE_CALC, run("Quelle allure pour 10 km en 45 minutes ?", question).plan.topic)
    }

    @Test fun theVerdictIsReadFromTheModelJson() {
        assertEquals(IntentVerdict(IntentVerdict.Kind.QUESTION, true), IntentArbiter.parse("""{"kind":"QUESTION","web":true}"""))
        assertEquals(IntentVerdict.Kind.ACTION, IntentArbiter.parse("Voici : {\"kind\":\"action\",\"web\":false}")!!.kind)
        assertNull(IntentArbiter.parse("je ne sais pas"))
        assertNull(IntentArbiter.parse("""{"kind":"PEUT-ETRE"}"""))
    }

    @Test fun noVerdictChangesNothing() {
        val phrase = "Prépare-moi un plan"
        assertEquals(AssistantTurnPlanner.plan(phrase, profile.world()).topic, run(phrase, null).plan.topic)
    }
}
