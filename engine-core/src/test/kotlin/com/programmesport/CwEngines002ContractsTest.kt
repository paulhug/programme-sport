package com.programmesport

import com.programmesport.CwEngines002Scenarios.NOW
import com.programmesport.CwEngines002Scenarios.DAY
import com.programmesport.CwEngines002Scenarios.pack
import com.programmesport.SportReasons.Action
import com.programmesport.SportReasons.Code
import com.programmesport.StepPrescriptions.CarriedBasis
import com.programmesport.StepPrescriptions.Effort
import com.programmesport.StepPrescriptions.LoadBasis
import com.programmesport.StepPrescriptions.PaceBasis
import com.programmesport.StepPrescriptions.Role
import com.programmesport.experience.training.ChainedPhase
import com.programmesport.experience.training.ChainedPlan
import com.programmesport.experience.training.ChainedTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** CW-ENGINES-002 — contrats ciblés : causes et faits, prescriptions, HYROX, cohérence sportive (D). */
class CwEngines002ContractsTest {
    private val S = CwEngines002Scenarios
    private fun ctx(id: String) = S.contexts.first { it.id == id }
    private fun req(id: String) = S.requests.first { it.id == id }.request
    private fun propose(c: String, r: String) = ctx(c).let { SessionOnDemand.proposeExplained(pack, it.input, NOW, req(r), it.tests) }

    // — A. refus et ajustements : causes distinctes, faits réels —

    @Test
    fun `invalid duration and contradictory equipment are distinct causes`() {
        val d = propose("history", "invalid-5").refusals.single()
        assertEquals(Code.INVALID_DURATION, d.code)
        assertEquals(5, d.facts.requestedMinutes); assertEquals(10, d.facts.minMinutes); assertEquals(180, d.facts.maxMinutes)
        val c = propose("history", "bw-and-gym").refusals.single()
        assertEquals(Code.CONTRADICTORY_EQUIPMENT_REQUEST, c.code)
        assertEquals(45, c.facts.requestedMinutes)
    }

    @Test
    fun `live and declined are distinct codes`() {
        assertEquals(Code.SESSION_ALREADY_ACTIVE, propose("live", "strength-45").refusals.single().code)
        assertEquals(Action.RESUME_OR_STOP_SESSION, propose("live", "strength-45").refusals.single().alternative?.action)
        assertEquals(Code.PROPOSAL_DECLINED_TODAY, propose("declined", "strength-45").refusals.single().code)
    }

    @Test
    fun `a missing run reference and an unusable one share the sentence but not the fact`() {
        val input = ctx("history-cooper-none").input
        val kind = RunSessionsOnDemand.Kind.TEMPO
        val absent = RunSessionsOnDemand.explain(pack, input, emptyList(), NOW, kind, 45)
        val staleTest = S.leger(40)
        val stale = RunSessionsOnDemand.explain(pack, input, listOf(staleTest), NOW, kind, 45)
        val broken = S.leger(3).copy(respected = false)
        val unusable = RunSessionsOnDemand.explain(pack, input, listOf(broken), NOW, kind, 45)
        val usable = RunSessionsOnDemand.explain(pack, input, listOf(S.leger(3)), NOW, kind, 45)

        assertNull(absent.report.plan); assertNull(stale.report.plan); assertNull(unusable.report.plan)
        assertEquals(absent.report.blockers, stale.report.blockers)
        assertEquals(absent.report.blockers, unusable.report.blockers)
        assertNotNull(usable.report.plan)
        assertTrue(usable.refusals.none { it.code == Code.RUN_REFERENCE_MISSING })

        val missing = absent.refusals.first { it.code == Code.RUN_REFERENCE_MISSING }
        val staleReason = stale.refusals.first { it.code == Code.RUN_REFERENCE_MISSING }
        val brokenReason = unusable.refusals.first { it.code == Code.RUN_REFERENCE_MISSING }
        assertEquals(missing.legacyText, staleReason.legacyText)
        assertEquals(Action.TAKE_RUN_TEST, missing.alternative?.action)
        assertEquals(Action.TAKE_RUN_TEST, staleReason.alternative?.action)
        assertNull("aucun Luc Léger ni Cooper : la référence reste nulle", missing.facts.reference)
        assertEquals(SportReasons.ReferenceKind.LEGER_TEST, staleReason.facts.reference?.kind)
        assertEquals(staleTest.id, staleReason.facts.reference?.id)
        assertEquals(staleTest.at, staleReason.facts.reference?.at)
        assertNull("aucune vitesse inventée pour un test inutilisable", staleReason.facts.vmaMetersPerSecond)
        assertEquals(broken.id, brokenReason.facts.reference?.id)
        assertEquals(broken.at, brokenReason.facts.reference?.at)
        assertEquals(SportReasons.ReferenceKind.LEGER_TEST, brokenReason.facts.reference?.kind)
        assertNull(brokenReason.facts.vmaMetersPerSecond)
        assertEquals(staleTest.id, stale.refusals.first { it.code == Code.GUIDANCE_TAKE_RUN_TEST }.facts.reference?.id)

        val onDemand = SessionOnDemand.proposeExplained(pack, input, NOW, req("run-TEMPO-30"), listOf(staleTest))
        val carried = onDemand.refusals.first { it.code == Code.RUN_REFERENCE_MISSING }
        assertEquals(staleTest.id, carried.facts.reference?.id)
        assertEquals(
            stale.report.blockers + listOf("La course facile reste disponible : elle est toujours proposable prudemment, sans référence."),
            onDemand.proposal.blockers,
        )
    }

    @Test
    fun `budget too short carries budget, required minutes and the actionable alternative`() {
        val all = S.contexts.flatMap { c -> S.requests.map { r -> SessionOnDemand.proposeExplained(pack, c.input, NOW, r.request, c.tests) } }
        val short = all.flatMap { it.refusals }.filter { it.code == Code.BUDGET_TOO_SHORT }
        assertTrue(short.isNotEmpty())
        short.forEach {
            assertNotNull(it.facts.budgetMinutes); assertNotNull(it.facts.requiredMinutes)
            assertTrue(it.facts.requiredMinutes!! > it.facts.budgetMinutes!!)
            assertEquals(Action.REQUEST_AT_LEAST_MINUTES, it.alternative?.action)
            assertEquals(it.facts.requiredMinutes, it.alternative?.minutes)
            assertTrue(it.legacyText.contains("${it.facts.requiredMinutes} minutes"))
        }
    }

    @Test
    fun `load taken from a reference names the exposure, unknown load stays unknown`() {
        val x = propose("history", "strength-45")
        val fromRef = x.notices.filter { it.code == Code.LOAD_FROM_REFERENCE }
        assertTrue(fromRef.isNotEmpty())
        fromRef.forEach { r ->
            assertEquals(SportReasons.ReferenceKind.EXERCISE_EXPOSURE, r.facts.reference?.kind)
            assertNotNull(r.facts.reference?.id); assertNotNull(r.facts.load)
            val p = x.prescriptions.first { it.stepId == r.facts.stepId }
            assertEquals(LoadBasis.REFERENCE_EXPOSURE, p.load.basis)
        }
        val gym = propose("empty", "strength-gym-45")
        gym.notices.filter { it.code == Code.LOAD_UNKNOWN_EQUIPMENT }.forEach { r ->
            val p = gym.prescriptions.first { it.stepId == r.facts.stepId }
            assertEquals(LoadBasis.UNKNOWN_TO_CHOOSE, p.load.basis)
            assertNull("jamais 0 kg : la charge inconnue n'a pas de valeur", p.load.load.kg)
        }
    }

    @Test
    fun `run pain restriction is a pain cause attributed to the step`() {
        val x = RunSessionsOnDemand.explain(pack, ctx("knee-pain").input, ctx("knee-pain").tests, NOW, RunSessionsOnDemand.Kind.EASY, 30)
        assertNull(x.report.plan)
        assertTrue(x.refusals.all { it.code == Code.PAIN_ZONE_BLOCKS_DISCIPLINE })
        assertTrue(x.refusals.all { it.facts.painIds == listOf("pk") && it.facts.stepId != null })
    }

    // — B. prescriptions par étape —

    @Test
    fun `run kinds expose zone and pace basis, Leger is a measurement`() {
        val c = ctx("history")
        val x = RunSessionsOnDemand.explain(pack, c.input, c.tests, NOW, RunSessionsOnDemand.Kind.THRESHOLD, 60)
        assertNotNull(x.report.plan)
        val work = x.prescriptions.filter { it.role == Role.WORK }
        assertTrue(work.isNotEmpty())
        work.filter { it.pace != null }.forEach { assertEquals(PaceBasis.LEGER_TEST, it.pace!!.basis); assertNotNull(it.pace!!.basisAt) }
        assertTrue(x.notices.any { it.code == Code.RUN_ZONES_FROM_LEGER })
        val warm = x.prescriptions.filter { it.role == Role.WARMUP && it.pace != null }
        warm.forEach { assertEquals(PaceBasis.DECLARED_EASY_PACE, it.pace!!.basis) }
    }

    @Test
    fun `ruck carried load is typed apart from exercise load, unknown stays unknown`() {
        val known = MultisportOnDemand.explain(pack, ctx("history").input, NOW, SessionKind.RUCK, 50)
        val k = known.prescriptions.mapNotNull { it.carried }.first()
        assertEquals(CarriedBasis.FROM_REFERENCE, k.basis); assertEquals(8.0, k.kg!!, 0.0); assertEquals("ruck50", k.referenceId)
        val unknown = MultisportOnDemand.explain(pack, ctx("ruck-unknown-load").input, NOW, SessionKind.RUCK, 50)
        val u = unknown.prescriptions.mapNotNull { it.carried }.first()
        assertEquals(CarriedBasis.UNKNOWN, u.basis); assertNull(u.kg)
        assertTrue(unknown.notices.any { it.code == Code.CARRIED_LOAD_UNKNOWN })
    }

    @Test
    fun `bodyweight is explicit and a numbered load always says kg`() {
        val x = propose("history", "strength-45")
        assertNotNull(x.proposal.plan)
        x.prescriptions.forEach { p ->
            if (p.load.load.kind == LoadKind.BODYWEIGHT) { assertEquals(StepPrescriptions.LoadConvention.BODYWEIGHT, p.load.convention); assertNull(p.load.unit) }
            if (p.load.load.kg != null && p.load.load.kind !in setOf(LoadKind.BODYWEIGHT, LoadKind.BAND)) assertEquals("kg", p.load.unit)
        }
    }

    // — C. HYROX —

    private fun toExperience(chain: HyroxChain.Chain) = ChainedPlan(
        chain.phases.map { ChainedPhase(it.id, it.order, it.sportKey, "${it.kind} ${it.indexInKind}", it.stepIds) },
        chain.transitions.map { ChainedTransition(it.fromId, it.toId, it.plannedSeconds, it.basis) },
    )

    @Test
    fun `every hyrox plan of the matrix adapts to a valid Experience ChainedPlan`() {
        var adapted = 0
        for (c in S.contexts) {
            val h = HyroxPrograms.explain(pack, c.input, NOW)
            val chain = HyroxChain.of(h)
            if (h.report.plan == null) { assertNull(chain); continue }
            chain!!
            val plan = toExperience(chain) // lève si un invariant D1 est violé
            assertEquals("aucune étape ajoutée ni retirée, même ordre", h.report.plan!!.steps.map { it.id }, plan.ordered.flatMap { it.stepIds })
            assertTrue("aucune durée de transition inventée", chain.transitions.all { it.plannedSeconds == null })
            chain.phases.filter { it.kind == HyroxChain.PhaseKind.RUN }.forEach { assertEquals(PaceBasis.DECLARED_EASY_PACE, it.pace?.basis) }
            assertEquals(HyroxChain.PhaseKind.WARMUP, plan.ordered.first().let { p -> chain.phases.first { it.id == p.id }.kind })
            assertEquals(HyroxChain.PhaseKind.COOLDOWN, plan.ordered.last().let { p -> chain.phases.first { it.id == p.id }.kind })
            adapted++
        }
        assertTrue("au moins une séance hybride adaptée", adapted > 0)
        // Même plan par la voie à la demande : même adaptateur, aucune seconde composition.
        val od = propose("hyrox-goal", "hyrox-45").proposal.plan?.plan
        if (od != null) assertNotNull(toExperience(HyroxChain.of(od)))
    }

    @Test
    fun `hyrox on demand eligibility - rule exposed, not changed`() {
        // Sans objectif : refus typé, alternative « créer l'objectif ».
        val none = HyroxPrograms.explain(pack, ctx("no-goal").input, NOW)
        assertFalse(none.eligibility.eligible)
        assertEquals(Code.HYROX_GOAL_REQUIRED, none.refusals.single().code)
        assertEquals(Action.CREATE_HYROX_GOAL, none.refusals.single().alternative?.action)
        // Objectif course (qualité non transférée par `hyrox`) : refus aussi.
        assertFalse(HyroxPrograms.eligibility(pack, ctx("history").input).eligible)
        // Objectif hybride : éligible et dit « objectif HYROX ».
        val h = HyroxPrograms.eligibility(pack, ctx("hyrox-goal").input)
        assertTrue(h.eligible); assertTrue(h.hybridGoal); assertEquals("gh", h.goalId)
        // Règle EXISTANTE documentée : un objectif aérobie ouvre aussi le format (qualité transférée).
        val a = HyroxPrograms.eligibility(pack, ctx("aerobic-goal").input)
        assertTrue(a.eligible); assertFalse(a.hybridGoal); assertEquals("aerobic", a.goalQuality)
        assertEquals(setOf("hybrid", "aerobic", "legs"), a.qualitiesOpeningFormat)
        // La qualité transférée produit une séance HyroxPrograms, pas seulement un drapeau.
        // 56 min moteur : la demande à la demande de 45 min bute ensuite sur le budget historique,
        // jamais sur un faux « objectif hybrid requis ».
        val aeroPlan = HyroxPrograms.explain(pack, ctx("aerobic-goal").input, NOW)
        assertNotNull(aeroPlan.report.plan)
        assertEquals(56, aeroPlan.report.plan!!.let { Coach.estimateMinutes(it) })
        val legsInput = ctx("hyrox-goal").input.copy(goals = listOf(S.goal("gl", "legs")))
        val legs = HyroxPrograms.explain(pack, legsInput, NOW)
        assertTrue(legs.eligibility.eligible)
        assertEquals("legs", legs.eligibility.goalQuality)
        assertFalse(legs.eligibility.hybridGoal)
        assertNotNull(legs.report.plan)
        assertEquals(56, Coach.estimateMinutes(legs.report.plan!!))
        fun onDemand(input: Input, requestId: String) =
            SessionOnDemand.proposeExplained(pack, input, NOW, req(requestId), emptyList())
        val legs45 = onDemand(legsInput, "hyrox-45")
        val short = legs45.refusals.single { it.code == Code.BUDGET_TOO_SHORT }
        assertEquals(45, short.facts.budgetMinutes)
        assertEquals(47, short.facts.requiredMinutes)
        assertTrue(legs45.refusals.none { it.code == Code.HYROX_GOAL_REQUIRED })
        assertNull(legs45.proposal.plan)
        assertNotNull(onDemand(legsInput, "hyrox-90").proposal.plan)
        val aero45 = onDemand(ctx("aerobic-goal").input, "hyrox-45")
        assertEquals(Code.BUDGET_TOO_SHORT, aero45.refusals.single { it.code == Code.BUDGET_TOO_SHORT }.code)
        assertTrue(aero45.refusals.none { it.code == Code.HYROX_GOAL_REQUIRED })
        assertNotNull(onDemand(ctx("aerobic-goal").input, "hyrox-90").proposal.plan)
        val hybridBuilt = HyroxPrograms.explain(pack, ctx("hyrox-goal").input, NOW)
        assertNotNull(hybridBuilt.report.plan)
        assertEquals(56, Coach.estimateMinutes(hybridBuilt.report.plan!!))
        val hybrid45 = onDemand(ctx("hyrox-goal").input, "hyrox-45")
        assertEquals(Code.BUDGET_TOO_SHORT, hybrid45.refusals.single { it.code == Code.BUDGET_TOO_SHORT }.code)
        assertTrue(hybrid45.refusals.none { it.code == Code.HYROX_GOAL_REQUIRED })
        assertNotNull(onDemand(ctx("hyrox-goal").input, "hyrox-90").proposal.plan)
        // La voie à la demande suit exactement la même éligibilité.
        for (c in S.contexts) {
            val e = HyroxPrograms.eligibility(pack, c.input)
            val p = SessionOnDemand.proposeExplained(pack, c.input, NOW, req("hyrox-45"), c.tests)
            if (!e.eligible) assertTrue(c.id, p.refusals.any { it.code == Code.HYROX_GOAL_REQUIRED } || p.refusals.isNotEmpty() && p.proposal.plan == null)
            if (p.proposal.plan != null) assertTrue(c.id, e.eligible)
        }
    }

    // — Durées : deux formules exposées, aucune substituée —

    @Test
    fun `engine and presented durations are both exposed with their real gap`() {
        val step = Step("s", "squat", Block.MAIN, 3, reps = 10, rest = 60, instruction = "", purpose = "")
        val plan = Plan("p", "p", "strength", listOf(step))
        val c = SessionDurations.compare(plan)
        // Coach : 10 × 4 s × 3 + 60 × 2 = 240 s → 4 min (arrondi supérieur).
        assertEquals(4, c.engineMinutes)
        // Experience : 10 × 3,5 s × 3 + 60 × 2 + 60 (installation MAIN) = 285 s → 5 min.
        assertEquals(285, c.presentedSeconds); assertEquals(5, c.presentedMinutes); assertEquals(1, c.deltaMinutes)
        val run = Step("r", "run", Block.WARMUP, 1, distanceM = 1000.0, rest = 0, instruction = "", purpose = "")
        // Allure par défaut : 600 s/km côté moteur, 360 s/km côté Experience (+30 s d'installation).
        assertEquals(10, SessionDurations.engineMinutes(Plan("q", "q", "run", listOf(run))))
        assertEquals(390, SessionDurations.presentedSeconds(Plan("q", "q", "run", listOf(run))))
    }

    // — D. cohérence sportive —

    @Test
    fun `hike is not a walk volume reference, and says so`() {
        val hike = ctx("hike-only").input.activities.single()
        assertEquals(MultisportOnDemand.VolumeReference.OTHER_SPORT, MultisportOnDemand.volumeReference(hike, "walk"))
        val walk = MultisportOnDemand.explain(pack, ctx("hike-only").input, NOW, SessionKind.WALK, 50)
        assertTrue(walk.notices.any { it.code == Code.VOLUME_PRUDENT_NO_REFERENCE })
        assertFalse(walk.notices.any { it.code == Code.VOLUME_FROM_REFERENCE })
        val walked = S.history.first { it.id == "walk40" }
        assertEquals(MultisportOnDemand.VolumeReference.COUNTED, MultisportOnDemand.volumeReference(walked, "walk"))
    }

    @Test
    fun `long run gate - Android rule, a declared or default continuity is not a demonstrated continuous run`() {
        // Portage : la règle Android (#106) est conservée. Le laboratoire ouvrait la porte sur une
        // continuité DÉCLARÉE ou PAR_DEFAULT (volume écoulé admis) ; Android exige un effort de
        // course continu démontré (durée active mesurée) ou une série MAIN de course confirmée.
        fun gate(id: String) = RunSessionsOnDemand.longRunGate(ctx(id).input, NOW)
        for (id in listOf("manual-continuous", "health-run-par-default", "paused-run-no-active")) {
            val g = gate(id)
            assertFalse(id, g.open); assertNull(id, g.reference); assertNull(id, g.admissibleSeconds)
            assertEquals(2400L, g.requiredSeconds)
            val refusal = RunSessionsOnDemand.explain(pack, ctx(id).input, ctx(id).tests, NOW, RunSessionsOnDemand.Kind.LONG_RUN, 60)
                .refusals.single { it.code == Code.LONG_RUN_NO_BASE }
            assertTrue(refusal.legacyText.startsWith("Sortie longue : aucun effort continu récent de course confirmé"))
            assertEquals(2400L, refusal.facts.requiredSeconds)
        }
        assertEquals(EffortContinuity.CONTINUOUS, ctx("manual-continuous").input.activities.single().effortContinuity)
    }

    @Test
    fun `recovery separates practiced occurrence from counted exposure without changing the decision`() {
        val gaps = ctx("data-gaps").input
        val occ = CoachRecovery.occurrences(pack, gaps, S.runGoal, NOW)
        assertEquals(CoachRecovery.Relevance.PRACTICED_NOT_COUNTED, occ.first { it.activityId == "rung" }.relevance)
        // Décision inchangée : sans exposition comptée, la reprise reste « à construire ».
        assertNull(CoachRecovery.review(pack, gaps, S.runGoal, NOW).lastRelevantAt)
        val ok = CoachRecovery.occurrences(pack, ctx("history").input, S.runGoal, NOW)
        assertEquals(CoachRecovery.Relevance.COUNTED, ok.first { it.activityId == "run45" }.relevance)
        assertEquals(CoachRecovery.Relevance.NOT_RELEVANT, ok.first { it.activityId == "swim25" }.relevance)
        // Cohérence : une activité COMPTÉE la plus récente est exactement celle qui date la reprise.
        for (c in S.contexts) for (g in c.input.goals) {
            val counted = CoachRecovery.occurrences(pack, c.input, g, NOW).filter { it.relevance == CoachRecovery.Relevance.COUNTED }
            assertEquals("${c.id}/${g.id}", counted.lastOrNull()?.at, CoachRecovery.review(pack, c.input, g, NOW).lastRelevantAt)
        }
    }
}
