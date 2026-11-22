package com.programmesport.cerveau

import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.Pack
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoachingGovernorTest {
    private val pack = CoachingTestPack.pack
    private fun propose(activities: List<com.programmesport.Activity>, vararg candidates: SessionCandidate, pains: List<com.programmesport.Pain> = emptyList(), now: Long = NOW) =
        CoachingBrain.propose(pack, CoachingJournal(activities, pains), ATLAS, candidates.toList(), now, UTC)
    private fun CoachingProposal.of(step: String) = decisions.single { it.stepId == step }

    /** Jambes tous les 3 jours depuis 12 semaines, dernière séance il y a 4 jours : région disponible, charge habituelle. */
    private val steady = regular("squat", 5, weeks = 12, everyDays = 3, lastDaysAgo = 4)

    @Test fun `region disponible et charge habituelle - la progression est possible et rien ne change`() {
        val p = propose(steady, SessionCandidate(plan("p", step("s1", "squat", 5))))
        val d = p.of("s1")
        assertEquals(Verdict.PROGRESSION_ADMISE, d.verdict)
        assertEquals(d.original, d.adjusted)
        assertEquals(CoachingRule.NONE, d.rule)
        assertTrue(d.sources.isNotEmpty())
        assertFalse(p.stopped)
    }

    @Test fun `journal vide - la seance est gardee sous le plancher sans progression et le dit`() {
        val p = propose(emptyList(), SessionCandidate(plan("p", step("s1", "squat", 3), step("s2", "bench", 8))))
        val squat = p.of("s1")
        assertEquals(Verdict.MAINTENUE, squat.verdict)
        assertEquals(CoachingRule.DATA_SPARSE, squat.rule)
        assertTrue(squat.primary.journalEmpty)
        assertTrue(squat.sources.isEmpty())
        // 8 séries × 0,83 = 6,7 UA sur la poitrine : au-dessus du plancher de 4 UA.
        val bench = p.of("s2")
        assertEquals(Verdict.VOLUME_REDUIT, bench.verdict)
        assertEquals(4, bench.adjusted!!.sets)
        assertTrue(bench.reasons.any { it.rule == CoachingRule.RAMP_WEEKLY && it.journalEmpty })
    }

    @Test fun `region chargee hier - intensite plafonnee, puis simple maintien deux jours apres`() {
        val yesterday = steady.map { it.copy(at = it.at + 4 * DAY - 20 * HOUR, sets = it.sets.map { s -> s.copy(at = s.at + 4 * DAY - 20 * HOUR) }) }
        val hard = plan("p", step("s1", "squat", 4, hard = true, rir = 1))
        val today = propose(yesterday, SessionCandidate(hard)).of("s1")
        assertEquals(Verdict.INTENSITE_PLAFONNEE, today.verdict)
        assertEquals(CoachingRule.FATIGUE_LOCAL, today.rule)
        assertFalse(today.adjusted!!.hard)
        assertEquals(3, today.adjusted!!.rir)
        assertEquals(4, today.adjusted!!.sets)
        val later = propose(yesterday, SessionCandidate(hard, dayOffset = 2)).of("s1")
        assertEquals(Verdict.MAINTENUE, later.verdict)
        assertTrue(later.adjusted!!.hard)
        val muchLater = propose(yesterday, SessionCandidate(hard, dayOffset = 4)).of("s1")
        assertEquals(Verdict.PROGRESSION_ADMISE, muchLater.verdict)
    }

    @Test fun `une seance candidate la veille charge la region du lendemain`() {
        val p = propose(steady, SessionCandidate(plan("a", step("a1", "squat", 5))), SessionCandidate(plan("b", step("b1", "squat", 2, hard = true)), dayOffset = 1))
        assertEquals(Verdict.PROGRESSION_ADMISE, p.of("a1").verdict)
        assertEquals(CoachingRule.FATIGUE_LOCAL, p.of("b1").rule)
        assertFalse(p.of("b1").adjusted!!.hard)
    }

    @Test fun `rampe - pas plus de dix pour cent au-dessus de la meilleure des trois semaines`() {
        // 2 séances de 5 séries par semaine à RPE 8 : 8,33 UA par semaine sur l'avant de cuisse.
        val journal = regular("squat", 5, weeks = 12, everyDays = 7, lastDaysAgo = 8) + regular("squat", 5, weeks = 12, everyDays = 7, lastDaysAgo = 11, prefix = "b")
        val p = propose(journal, SessionCandidate(plan("a", step("a1", "squat", 8))), SessionCandidate(plan("b", step("b1", "squat", 8)), dayOffset = 3))
        val ramp = p.ramps.single { it.region == "thigh_front" }
        assertEquals(10 * RegionalLoadModel.PHI_DEFAULT, ramp.bestOfThree, 1e-9)
        assertEquals(1.10 * ramp.bestOfThree, ramp.cap, 1e-9)
        val total = p.sessions.sumOf { s -> s.plan.steps.sumOf { it.sets } }
        assertEquals(11, total) // 16 demandées ; 11 × 0,83 = 9,17 UA ≤ 9,17 UA
        val reduced = p.decisions.first { it.verdict == Verdict.VOLUME_REDUIT }
        val reason = reduced.reasons.single { it.rule == CoachingRule.RAMP_WEEKLY }
        assertTrue(reason.values.any { it.code == "plafond.7j" && it.amount == ramp.cap })
        assertTrue(reason.sources.isNotEmpty() && reason.sources.all { it.kind == "activity" })
    }

    @Test fun `le pack peut resserrer la borne mais jamais l elargir`() {
        val journal = regular("squat", 5, weeks = 12, everyDays = 7, lastDaysAgo = 8)
        fun cap(jump: Double) = CoachingBrain.propose(pack.copy(policy = pack.policy.copy(maxLoadJump = jump)), CoachingJournal(journal), ATLAS,
            listOf(SessionCandidate(plan("a", step("a1", "squat", 9)))), NOW, UTC).ramps.single { it.region == "thigh_front" }
        assertEquals(cap(0.10).cap, cap(0.50).cap, 1e-9)
        assertTrue(cap(0.05).cap < cap(0.10).cap)
    }

    @Test fun `douleur - la regle existante retire l etape et la region douloureuse perd l intensite`() {
        val knee = pain("d1", "genou", NOW - DAY, rules = setOf("no_impact"))
        val p = propose(steady, SessionCandidate(plan("p", step("s1", "squat", 4, hard = true, rir = 1), step("s2", "jump_fixture", 3), step("s3", "bench", 4, hard = true))), pains = listOf(knee))
        assertEquals(Verdict.RETIREE, p.of("s2").verdict)
        assertEquals(CoachingRule.PAIN_RULE, p.of("s2").rule)
        assertNull(p.of("s2").adjusted)
        val squat = p.of("s1")
        assertTrue(squat.reasons.any { it.rule == CoachingRule.PAIN_REGION && it.sources.single().let { s -> s.kind == "pain" && s.id == "d1" } })
        assertFalse(squat.adjusted!!.hard)
        assertTrue(squat.adjusted!!.rir!! >= 3)
        // La poitrine n'est pas concernée par le genou.
        assertTrue(p.of("s3").reasons.none { it.rule.startsWith("pain") })
        assertEquals(listOf("s1", "s3"), p.sessions.single().plan.steps.map { it.id })
    }

    @Test fun `douleur sans zone reconnue - toutes les regions sont tenues pour douloureuses`() {
        val p = propose(steady, SessionCandidate(plan("p", step("s1", "bench", 3, hard = true))), pains = listOf(pain("d1", "other", NOW - DAY)))
        assertEquals(CoachingRule.PAIN_REGION, p.of("s1").reasons.first().rule)
        assertFalse(p.of("s1").adjusted!!.hard)
    }

    @Test fun `douleur close ou expiree - sans effet`() {
        val closed = listOf(pain("d1", "genou", NOW - 9 * DAY, status = "resolved"), pain("d2", "genou", NOW - 9 * DAY, until = NOW - DAY))
        assertEquals(Verdict.PROGRESSION_ADMISE, propose(steady, SessionCandidate(plan("p", step("s1", "squat", 5))), pains = closed).of("s1").verdict)
    }

    @Test fun `signal d alerte ouvert - aucune etape proposee`() {
        val p = propose(steady, SessionCandidate(plan("p", step("s1", "squat", 5))), pains = listOf(pain("d1", "genou", NOW - DAY, redFlag = true)))
        assertTrue(p.stopped)
        assertTrue(p.sessions.single().plan.steps.isEmpty())
        assertEquals(CoachingRule.PAIN_RED_FLAG, p.of("s1").rule)
    }

    @Test fun `reprise apres quatre semaines - moitie de la semaine habituelle, sans intensite`() {
        val before = regular("squat", 5, weeks = 16, everyDays = 3, lastDaysAgo = 30)
        val p = propose(before, SessionCandidate(plan("p", step("s1", "squat", 10, hard = true, rir = 1))))
        val ramp = p.ramps.single { it.region == "thigh_front" }
        assertNotNull(ramp.pause)
        assertTrue(ramp.pause!!.long)
        assertEquals(30, ramp.pause!!.gapDays)
        assertEquals(0.5, ramp.returnFactor, 1e-9)
        assertEquals(0.0, ramp.bestOfThree, 0.0)
        assertEquals(0.5 * ramp.typicalWeek, ramp.cap, 1e-9)
        val d = p.of("s1")
        assertFalse(d.adjusted!!.hard)
        assertTrue(d.adjusted!!.sets < 10)
        assertTrue(d.reasons.any { it.rule == CoachingRule.RETURN_PAUSE && it.sources.any { s -> s.id == ramp.pause!!.before.activityId } })
        assertTrue(d.reasons.any { it.rule == CoachingRule.RAMP_WEEKLY })
    }

    @Test fun `reprise - chaque seance terminee ajoute un palier, une seance arretee n en ajoute pas`() {
        val before = regular("squat", 5, weeks = 16, everyDays = 3, lastDaysAgo = 24)
        fun factor(vararg after: com.programmesport.Activity) = CoachingBrain.ramp(RegionalLoadModel.ledger(before + after, ATLAS, NOW, UTC), "thigh_front")
        assertEquals(0.7, factor().returnFactor, 1e-9)
        assertEquals(0.8, factor(session("r1", NOW - 6 * DAY, "squat", 3)).returnFactor, 1e-9)
        assertEquals(0.9, factor(session("r1", NOW - 6 * DAY, "squat", 3), session("r2", NOW - 4 * DAY, "squat", 3)).returnFactor, 1e-9)
        assertNull(factor(session("r1", NOW - 6 * DAY, "squat", 3), session("r2", NOW - 4 * DAY, "squat", 3), session("r3", NOW - 2 * DAY, "squat", 3)).pause)
        val stopped = factor(session("r1", NOW - 6 * DAY, "squat", 1, state = ActivityState.PARTIAL, planned = 3))
        assertEquals(0.7, stopped.returnFactor, 1e-9)
        assertEquals(0, stopped.pause!!.confirmations)
    }

    @Test fun `une region travaillee une fois par semaine n est pas en pause`() {
        val weekly = regular("squat", 5, weeks = 12, everyDays = 7, lastDaysAgo = 7)
        assertNull(CoachingBrain.pause(RegionalLoadModel.ledger(weekly, ATLAS, NOW, UTC), "thigh_front"))
    }

    @Test fun `derniere seance arretee - comptee partielle, citee, et on ne monte pas dessus`() {
        val stopped = session("stop", NOW - 4 * DAY, "squat", 2, state = ActivityState.PARTIAL, planned = 5)
        val journal = steady.filter { it.at < NOW - 5 * DAY } + stopped
        val d = propose(journal, SessionCandidate(plan("p", step("s1", "squat", 5)))).of("s1")
        assertEquals(Verdict.MAINTENUE, d.verdict)
        val reason = d.reasons.first { it.rule == CoachingRule.INTERRUPTED_LAST }
        assertEquals("stop", reason.sources.first().id)
        assertEquals(setOf("stop-squat-1", "stop-squat-2"), reason.sources.filter { it.kind == "set" }.map { it.id }.toSet())
        assertEquals(2.0, reason.values.single { it.code == "seance.series_realisees" }.amount!!, 0.0)
        assertEquals(5.0, reason.values.single { it.code == "seance.series_prevues" }.amount!!, 0.0)
        assertEquals(5, d.adjusted!!.sets) // aucun rattrapage : rien n'est ajouté
    }

    @Test fun `objectifs concurrents - le budget de la region se partage selon la priorite`() {
        val journal = regular("squat", 6, weeks = 12, everyDays = 7, lastDaysAgo = 8)
        val p = propose(journal,
            SessionCandidate(plan("force", step("f1", "squat", 6)), dayOffset = 0, goalIds = setOf("g-force"), priority = 1.5),
            SessionCandidate(plan("trail", step("t1", "squat", 6)), dayOffset = 3, goalIds = setOf("g-trail"), priority = 0.5))
        val force = p.of("f1").adjusted!!.sets
        val trail = p.of("t1").adjusted?.sets ?: 0
        assertTrue("force $force, trail $trail", force > trail && trail >= 1)
        assertTrue(p.of("t1").reasons.any { it.rule == CoachingRule.AMBITIONS_SHARE && it.sources.any { s -> s.kind == "goal" && s.id == "g-trail" } })
        val cap = p.ramps.single { it.region == "thigh_front" }.cap
        assertTrue((force + trail) * RegionalLoadModel.PHI_DEFAULT <= cap + 1e-9)
    }

    @Test fun `partage - somme bornee, personne au-dela de sa demande, rien de gaspille`() {
        val d = listOf(AmbitionShare.Demand("a", 1.5, 10.0), AmbitionShare.Demand("b", 0.5, 10.0), AmbitionShare.Demand("c", 1.0, 1.0))
        val got = AmbitionShare.allocate(9.0, d)
        assertEquals(9.0, got.values.sum(), 1e-9)
        assertEquals(1.0, got.getValue("c"), 1e-9)
        assertEquals(6.0, got.getValue("a"), 1e-9)
        assertEquals(2.0, got.getValue("b"), 1e-9)
        assertEquals(got, AmbitionShare.allocate(9.0, d.reversed()))
        assertEquals(21.0, AmbitionShare.allocate(100.0, d).values.sum(), 1e-9)
        assertEquals(0.0, AmbitionShare.allocate(0.0, d).values.sum(), 0.0)
    }

    @Test fun `une etape dont la preparation est retiree part avec elle`() {
        val knee = pain("d1", "genou", NOW - DAY, rules = setOf("no_impact"))
        val warm = step("w", "jump_fixture", 1, block = Block.WARMUP)
        val main = step("m", "bench", 3).copy(dependsOn = setOf("w"))
        val p = propose(steady, SessionCandidate(plan("p", warm, main)), pains = listOf(knee))
        assertEquals(CoachingRule.DEPENDENCY, p.of("m").rule)
        assertTrue(p.sessions.single().plan.steps.isEmpty())
    }

    @Test fun `exercice sans region connue - garde tel quel sans progression`() {
        val d = propose(steady, SessionCandidate(plan("p", step("s1", "inconnu", 4, hard = true)))).of("s1")
        assertEquals(Verdict.MAINTENUE, d.verdict)
        assertEquals(CoachingRule.DATA_UNMAPPED, d.rule)
        assertEquals(d.original, d.adjusted)
    }
}

/** Pack minimal synthétique : seules les fiches lues par `RestrictionGate` comptent. */
object CoachingTestPack {
    private fun exercise(id: String, zones: Set<String>, impact: Boolean = false, type: String = "strength") =
        com.programmesport.Exercise(id, id, id, emptyList(), type, zones, emptyMap(), emptyMap(), emptySet(),
            com.programmesport.Technique("", "", "", "", "", "", ""), impact = impact)

    val pack = Pack("fixture", "1.0.0", 1,
        exercises = listOf(exercise("squat", setOf("hanche", "genou")), exercise("deadlift", setOf("hanche", "dos")), exercise("bench", setOf("epaule")),
            exercise("pull_up", setOf("epaule", "coude")), exercise("plank", setOf("dos")), exercise("run", setOf("genou", "cheville"), impact = true, type = "run"),
            exercise("jump_fixture", setOf("genou", "cheville"), impact = true)),
        templates = emptyList(), qualities = emptyList(), sports = emptyList(), equipment = emptyList(), tests = emptyList(), references = emptyList())
}
