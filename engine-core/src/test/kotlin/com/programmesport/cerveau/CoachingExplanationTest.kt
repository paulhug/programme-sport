package com.programmesport.cerveau

import com.programmesport.CoachTrajectory
import com.programmesport.Input
import com.programmesport.ProgrammingPriority
import com.programmesport.Settings
import com.programmesport.TrajectorySession
import com.programmesport.cerveau.CoachingFixtures.ATLAS
import com.programmesport.cerveau.CoachingFixtures.DAY
import com.programmesport.cerveau.CoachingFixtures.HOUR
import com.programmesport.cerveau.CoachingFixtures.NOW
import com.programmesport.cerveau.CoachingFixtures.UTC
import com.programmesport.cerveau.CoachingFixtures.pain
import com.programmesport.cerveau.CoachingFixtures.plan
import com.programmesport.cerveau.CoachingFixtures.regular
import com.programmesport.cerveau.CoachingFixtures.session
import com.programmesport.cerveau.CoachingFixtures.step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lot 4 — chaque décision cite les entrées exactes du journal qu'elle a utilisées. */
class CoachingExplanationTest {
    private val pack = CoachingTestPack.pack
    private fun propose(activities: List<com.programmesport.Activity>, vararg c: SessionCandidate, pains: List<com.programmesport.Pain> = emptyList()) =
        CoachingBrain.propose(pack, CoachingJournal(activities, pains), ATLAS, c.toList(), NOW, UTC)

    @Test fun `la fatigue locale cite exactement les seances des sept derniers jours de la region`() {
        val old = regular("squat", 5, weeks = 10, everyDays = 4, lastDaysAgo = 9)
        val recent = listOf(session("hier", NOW - 20 * HOUR, "squat", 6), session("lundi", NOW - 5 * DAY, "squat", 5))
        val other = session("pecs", NOW - 10 * HOUR, "bench", 6)
        val d = propose(old + recent + other, SessionCandidate(plan("p", step("s1", "squat", 4, hard = true)))).decisions.single()
        val reason = d.reasons.first { it.rule == CoachingRule.FATIGUE_LOCAL }
        assertEquals(listOf("lundi", "hier"), reason.sources.map { it.id })
        assertTrue(reason.sources.all { it.kind == "activity" && it.at != null })
        assertEquals("hier", reason.values.single { it.code == "fatigue.locale" }.eventId)
        assertTrue(reason.values.all { it.nature == com.programmesport.EpistemicNature.ESTIMATION })
        assertEquals("D'après 2 séances du 10 juin au 14 juin.", CoachingExplanation.citedFr(reason.sources, UTC))
    }

    @Test fun `la rampe cite les seances qui fondent le plafond et pas les autres regions`() {
        val legs = regular("squat", 5, weeks = 12, everyDays = 7, lastDaysAgo = 8)
        val chest = regular("bench", 5, weeks = 12, everyDays = 7, lastDaysAgo = 8, prefix = "c")
        val d = propose(legs + chest, SessionCandidate(plan("p", step("s1", "squat", 12)))).decisions.single()
        val reason = d.reasons.first { it.rule == CoachingRule.RAMP_WEEKLY && it.region == "thigh_front" }
        assertTrue(reason.sources.isNotEmpty())
        assertTrue(reason.sources.all { it.id.startsWith("a-squat-") })
        // Seulement les 21 derniers jours : ce sont eux qui fondent « la meilleure semaine récente ».
        assertTrue(reason.sources.all { it.at!! >= NOW - 22 * DAY })
        assertEquals(setOf("plafond.7j", "meilleure_semaine.3", "semaine_habituelle", "reprise.coefficient", "realise.7j"), reason.values.map { it.code }.toSet())
    }

    @Test fun `les lignes montrees disent la raison puis ce qu elle cite, la plus restrictive d abord`() {
        val journal = regular("squat", 5, weeks = 12, everyDays = 3, lastDaysAgo = 4)
        val hurt = propose(journal, SessionCandidate(plan("p", step("s1", "squat", 4, hard = true))), pains = listOf(pain("d1", "genou", NOW - DAY))).decisions.single()
        val lines = CoachingExplanation.linesFr(hurt, UTC)
        assertEquals("Douleur déclarée : knee. Pas d'intensité ni de progression ici.", lines[0])
        assertEquals("D'après 1 douleur déclarée.", lines[1])
        val empty = propose(emptyList(), SessionCandidate(plan("p", step("s1", "squat", 2)))).decisions.single()
        assertEquals(listOf("Journal vide pour avant de cuisse : séance gardée, sans progression.", "Rien dans ton journal sur ce point."), CoachingExplanation.linesFr(empty, UTC).take(2))
        assertNull(CoachingExplanation.citedFr(emptyList(), UTC))
    }

    @Test fun `les phrases tutoient, restent courtes et ne parlent pas le jargon du modele`() {
        val journal = regular("squat", 5, weeks = 12, everyDays = 7, lastDaysAgo = 8) + session("stop", NOW - 2 * DAY, "deadlift", 1, state = com.programmesport.ActivityState.PARTIAL, planned = 4) +
            regular("bench", 4, weeks = 14, everyDays = 3, lastDaysAgo = 35, prefix = "b") + (0..5).map { session("burst-$it", NOW - it * DAY - HOUR, "pull_up", 9) } +
            regular("pull_up", 3, weeks = 10, everyDays = 7, lastDaysAgo = 9, prefix = "u")
        val p = propose(journal,
            SessionCandidate(plan("a", step("a1", "squat", 12, hard = true), step("a2", "deadlift", 4), step("a3", "bench", 8, hard = true), step("a4", "pull_up", 3), step("a5", "inconnu", 2)), goalIds = setOf("g1"), priority = 1.5),
            SessionCandidate(plan("b", step("b1", "squat", 9), step("b2", "plank", 3)), dayOffset = 1, goalIds = setOf("g2")),
            pains = listOf(pain("d1", "epaule", NOW - DAY), pain("d2", "other", NOW - 60 * DAY, status = "resolved")))
        val rules = p.decisions.flatMap { d -> d.reasons.map { it.rule } }.toSet()
        assertTrue("règles couvertes : $rules", rules.containsAll(setOf(CoachingRule.PAIN_REGION, CoachingRule.RETURN_PAUSE, CoachingRule.FATIGUE_LOCAL,
            CoachingRule.INTERRUPTED_LAST, CoachingRule.RAMP_WEEKLY, CoachingRule.DATA_UNMAPPED, CoachingRule.LOAD_SPIKE)))
        p.decisions.flatMap { it.reasons }.forEach { r ->
            val text = r.whyFr
            assertTrue(text, text.length <= 150 && text.endsWith("."))
            assertFalse(text, Regex("\\b(vous|votre|vos)\\b", RegexOption.IGNORE_CASE).containsMatchIn(text))
            assertFalse(text, Regex("\\b(UA|ACWR|EWMA|ratio|tau|RPE|RIR)\\b").containsMatchIn(text))
        }
    }

    @Test fun `la trajectoire du Coach passe par le gouverneur sans etre modifiee`() {
        val journal = regular("squat", 5, weeks = 12, everyDays = 3, lastDaysAgo = 1)
        val heavy = TrajectorySession(plan("jambes", step("s1", "squat", 5, hard = true)), ProgrammingPriority.HIGH, "difficile", "stable", 40, emptyList(), setOf("legs"), emptyList())
        val light = TrajectorySession(plan("haut", step("s2", "bench", 3)), ProgrammingPriority.LOW, "facile", "stable", 20, emptyList(), setOf("push"), emptyList())
        val trajectory = CoachTrajectory(listOf(heavy, light), emptyList(), emptyMap(), emptyMap(), emptyList(), emptyList())
        val input = Input(journal, emptyList(), emptyList(), emptyList(), Settings())
        val reviewed = CoachingBridge.review(pack, input, ATLAS, trajectory, NOW, UTC)
        assertEquals(setOf("jambes", "haut"), reviewed.keys)
        assertEquals(1.5, reviewed.getValue("jambes").candidate.priority, 0.0)
        assertFalse(reviewed.getValue("jambes").plan.steps.single().hard) // jambes travaillées hier
        assertEquals(heavy.plan, trajectory.sessions.first().plan) // la trajectoire d'origine est intacte
        assertEquals(light.plan.steps.map { it.id }, reviewed.getValue("haut").plan.steps.map { it.id })
    }
}
