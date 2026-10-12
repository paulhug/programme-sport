package com.programmesport

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

/**
 * Non-regression for the Galaxy report on 0.34 : "si actuellement je suis à 6 min/km, combien de
 * temps me faudrait-il à ton avis pour atteindre cet objectif ?" was not understood after the
 * objective (23 km en 1 h 45) had just been created — `AssistantIntake.parse` has no memory of
 * what was said, and the local model, the only path with conversation context, does not reliably
 * answer on device (see the 0.34 recette report). This resolves "cet objectif" from domain state
 * instead: the most recently touched active running goal.
 */
class FollowUpQueriesTest {
    private val pack = ContentPack.load()
    private val zone = ZoneId.of("Europe/Paris")
    private val now = 1_758_000_000_000L

    private fun goalFor(text: String, at: Long = now): Goal {
        val request = RunningGoalPhrases.parse(text)!!
        return RunningGoals.timedGoal(pack, request, at, "g-${at}")
    }

    @Test fun `the exact recette question is resolved against the goal just created`() {
        val goal = goalFor("je veux un programme pour courir 23 km en 1 h 45")
        val answer = FollowUpQueries.resolve(
            "si actuellement je suis à 6 min/km, combien de temps me faudrait-il à ton avis pour atteindre cet objectif ?",
            pack, listOf(goal),
        )
        requireNotNull(answer)
        assertEquals(goal.id, answer.goalId)
        assertTrue("distance carried over", answer.sentence.contains("23 km"))
        assertTrue("current pace stated", answer.sentence.contains("6:00/km"))
        // 23 km at 6:00/km = 138 min = 2 h 18 min.
        assertTrue("arithmetic projection at the stated pace", answer.sentence.contains("2 h 18 min"))
        assertTrue("compared against the real target", answer.sentence.contains("1 h 45"))
        assertTrue("target pace restated", answer.sentence.contains("4:34/km"))
        assertFalse("never a manufactured probability", answer.sentence.contains("chance"))
        assertFalse("never a training-time forecast", answer.sentence.contains("semaine"))
    }

    @Test fun `the most recently touched running goal wins when several exist`() {
        val older = goalFor("je veux courir 10 km en 50 min", at = now - 10_000)
        val newer = goalFor("je veux courir 5 km en 25 min", at = now)
        val answer = FollowUpQueries.resolve(
            "à 6 min/km, combien de temps pour atteindre cet objectif ?", pack, listOf(older, newer),
        )
        assertEquals(newer.id, answer?.goalId)
    }

    @Test fun `no running goal at all is answered, not silently ignored`() {
        val answer = FollowUpQueries.resolve(
            "à 6 min/km, combien de temps pour atteindre cet objectif ?", pack, emptyList(),
        )
        requireNotNull(answer)
        assertNull(answer.goalId)
        assertTrue(answer.sentence.contains("Je ne vois pas d'objectif"))
    }

    @Test fun `a stated pace already at or faster than the target says so, not a negative gap`() {
        val goal = goalFor("je veux courir 10 km en 60 min") // target pace 6:00/km
        val answer = FollowUpQueries.resolve(
            "à 5 min/km, combien de temps pour atteindre cet objectif ?", pack, listOf(goal),
        )
        requireNotNull(answer)
        assertTrue(answer.sentence.contains("déjà à l'allure cible ou plus rapide"))
        assertFalse("no negative gap wording", answer.sentence.contains("-"))
    }

    @Test fun `unrelated sentences are not misread as this follow-up`() {
        assertNull(FollowUpQueries.resolve("j'ai couru 8 km ce matin", pack, emptyList()))
        assertNull(FollowUpQueries.resolve("combien de temps dure une séance de mobilité ?", pack, emptyList()))
        assertNull(FollowUpQueries.resolve("mon allure est de 6 min/km aujourd'hui", pack, emptyList()))
    }

    @Test fun `an implausible pace outside human range is not accepted`() {
        val goal = goalFor("je veux courir 10 km en 50 min")
        assertNull(FollowUpQueries.resolve("à 0:30/km, combien de temps pour atteindre cet objectif ?", pack, listOf(goal)))
        assertNull(FollowUpQueries.resolve("à 45 min/km, combien de temps pour atteindre cet objectif ?", pack, listOf(goal)))
    }
}
