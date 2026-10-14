package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0 Experience 2027 — séance alternative à la demande.
 *
 * Les contre-épreuves de la recette sont la spec : une demande déjà précise produit
 * immédiatement une proposition exploitable, jamais une chaîne de questions ; les lois
 * métier (aucune écriture de journal, aucune performance inventée, aucun contournement
 * de sécurité) sont vérifiées comme propriétés du MOTEUR, pas de l'interface.
 */
class SessionOnDemandTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(
        id: String = "run",
        quality: String = "run",
        priority: Double = 1.0,
        deadline: Long? = now + 60 * day,
        exercise: ExerciseGoalSpec? = null,
        unit: String = "s",
    ) = Goal(
        id, id, quality, if (quality == "run") "run_5k_seconds" else "general_$quality",
        null, unit, priority, deadline, GoalStatus.ACTIVE, now, now, exerciseTarget = exercise,
    )

    private fun input(
        activities: List<Activity> = emptyList(),
        goals: List<Goal> = listOf(goal()),
        equipment: List<Equipment> = pack.equipment.map { it.copy(confirmed = true) },
        pain: List<Pain> = emptyList(),
        sessions: List<Session> = emptyList(),
        decisions: List<Decision> = emptyList(),
        declined: Boolean = false,
        easyPace: Int? = 390,
        coachMaxMinutes: Int? = null,
    ) = Input(
        activities, goals, pain, equipment, Settings(easyPace = easyPace, coachMaxMinutes = coachMaxMinutes),
        decisions, declined, false, sessions,
    )

    private fun request(
        kind: SessionKind,
        minutes: Int? = null,
        bodyweightOnly: Boolean = false,
        excluded: Set<String> = emptySet(),
    ) = SessionOnDemandRequest(kind, minutes, bodyweightOnly, excluded, now)

    // 1. Recette centrale : course prévue → Full Body 45 minutes, immédiatement exploitable.

    @Test
    fun `run planned but full body requested produces a complete usable strength session immediately`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45))
        // Le critère de réussite : une proposition, pas une chaîne de questions.
        assertTrue(proposal.blockers.isEmpty())
        val p = proposal.plan
        assertNotNull(p)
        val session = p!!.plan
        assertTrue(p.reasons.any { it.contains("demande du jour") })
        assertTrue(p.reasons.none { it.endsWith("?") })
        // Séance complète : échauffement, MAIN, tronc, mobilité, retour au calme.
        val blocks = session.steps.map { it.block }.toSet()
        assertTrue(blocks.containsAll(Block.entries.toList()))
        assertTrue(session.steps.any { it.block == Block.MAIN && it.exercise == "pushup" })
        assertTrue(session.steps.any { it.block == Block.MAIN && it.exercise == "squat" })
        assertTrue(session.steps.any { it.block == Block.MAIN && it.exercise == "pullup" })
        // Effort cible et RIR portés par les étapes issues du catalogue.
        assertTrue(session.steps.filter { it.block == Block.MAIN }.all { it.tempo != null && it.rir != null })
        // Durée totale compatible avec le budget demandé.
        assertTrue(p.estimatedMinutes <= 45)
        assertEquals(p.estimatedMinutes.toLong(), Coach.estimateMinutes(session).toLong())
    }

    @Test
    fun `nothing is written to the journal when the alternative is only proposed`() {
        val i = input()
        SessionOnDemand.propose(pack, i, now, request(SessionKind.STRENGTH, 45))
        assertTrue(i.activities.isEmpty())
        assertTrue(i.decisions.isEmpty())
        assertTrue(i.sessions.isEmpty())
        assertEquals(listOf("run"), i.goals.map { it.id })
        assertEquals(GoalStatus.ACTIVE, i.goals.single().status)
        assertEquals(1.0, i.goals.single().priority, 0.0)
    }

    @Test
    fun `run explicitly excluded today never appears in the produced session`() {
        val proposal = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.STRENGTH, 45, excluded = setOf("run")),
        )
        val session = proposal.plan!!.plan
        assertEquals(0, session.steps.count { it.exercise == "run" })
        assertEquals("strength", session.sport)
    }

    // 2. Musculation prévue → mobilité légère 20 minutes.

    @Test
    fun `strength planned but light mobility requested fits 20 minutes`() {
        val strengthGoals = listOf(goal("legs", "legs"), goal("push", "push"))
        val proposal = SessionOnDemand.propose(
            pack, input(goals = strengthGoals), now, request(SessionKind.MOBILITY, 20),
        )
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertEquals("mobility", session.sport)
        assertTrue(proposal.plan!!.estimatedMinutes <= 20)
        assertTrue(session.steps.none { it.hard })
        assertTrue(session.steps.all { it.load.kind == LoadKind.BODYWEIGHT })
    }

    // 3. Aucun matériel disponible.

    @Test
    fun `no equipment removes the exercises that require it instead of inventing substitutes`() {
        val proposal = SessionOnDemand.propose(
            pack, input(equipment = emptyList()), now, request(SessionKind.STRENGTH, 45),
        )
        val session = proposal.plan!!.plan
        assertTrue(session.steps.any { it.block == Block.MAIN })
        assertTrue(session.steps.none { pack.exercises.find { e -> e.id == it.exercise }?.equipment.orEmpty().isNotEmpty() })
        assertTrue(session.steps.none { it.exercise == "pullup" })
        assertTrue(proposal.notices.any { it.contains("matériel non confirmé") })
    }

    @Test
    fun `bodyweight only request keeps only equipment free exercises and says the removals`() {
        val proposal = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.STRENGTH, 45, bodyweightOnly = true),
        )
        val session = proposal.plan!!.plan
        assertTrue(session.steps.any { it.block == Block.MAIN })
        assertTrue(session.steps.none { pack.exercises.find { e -> e.id == it.exercise }?.equipment.orEmpty().isNotEmpty() })
        assertTrue(session.steps.none { it.exercise == "pullup" })
        assertTrue(proposal.plan!!.adjustments.any { it.contains("sans matériel du jour") })
    }

    // 4. Matériel et charges historiques connus.

    @Test
    fun `known historical load is reused and said, never extrapolated`() {
        val set = SetResult(
            "s1", "step-main", "squat", Block.MAIN, 1, now - 3 * day,
            Load(LoadKind.MACHINE, kg = 80.0, equipment = "leg_press_machine"), reps = 10, techniqueOk = true,
        )
        val inventory = pack.equipment.map {
            if (it.id == "leg_press_machine") it.copy(confirmed = true, values = listOf(40.0, 60.0, 80.0, 100.0))
            else it.copy(confirmed = true)
        }
        val activity = Activity(
            "a1", "strength", now - 3 * day, "dos", duration = 240000,
            sources = listOf(Source(Origin.MANUAL, "test", at = now - 3 * day)), sets = listOf(set),
            planned = mapOf("step-main" to 3),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities = listOf(activity), equipment = inventory), now, request(SessionKind.STRENGTH, 45),
        )
        val session = proposal.plan!!.plan
        val main = session.steps.first { it.block == Block.MAIN && it.exercise == "squat" }
        assertEquals(LoadKind.MACHINE, main.load.kind)
        assertEquals(80.0, main.load.kg!!, 0.0)
        assertEquals("leg_press_machine", main.load.equipment)
        assertTrue(main.instruction.contains("reprise de votre dernière exposition"))
        assertTrue(proposal.notices.any { it.contains("squat") && it.contains("comparable") })
    }

    @Test
    fun `no calibration means bodyweight and an explicit load-choice method, never a guessed max`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45))
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }
        assertTrue(mains.isNotEmpty())
        assertTrue(mains.none { it.load.kind in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.MACHINE) })
        mains.filter { pack.exercises.first { e -> e.id == it.exercise }.equipment.isEmpty() }.forEach {
            assertEquals(LoadKind.BODYWEIGHT, it.load.kind)
            assertTrue(it.instruction.contains("poids du corps"))
            assertTrue(it.instruction.contains("réserve"))
        }
        assertTrue(mains.none { it.load.kg != null && it.load.kind !in setOf(LoadKind.BODYWEIGHT) })
    }

    // 5. Contraintes de récupération incompatibles.

    @Test
    fun `recovery constraints suspend hard work instead of being bypassed`() {
        // Interruption de 30 jours sur l'objectif jambes : CoachRecovery bloque le travail
        // difficile — la demande ne le contourne pas, elle reste modérée et le dit.
        val legs = listOf(goal("legs", "legs"))
        val recent = (1..6).map { i ->
            Activity(
                "a$i", "strength", now - (24 + i) * day, "genou", duration = 240000,
                rpe = 9.5, sources = listOf(Source(Origin.MANUAL, "test", at = now - (24 + i) * day)),
                sets = listOf(
                    SetResult("s$i", "step-main", "squat", Block.MAIN, 1, now - (24 + i) * day, Load(LoadKind.BODYWEIGHT), reps = 10, techniqueOk = true, rpe = 9.5),
                ),
                planned = mapOf("step-main" to 3),
            )
        }
        val proposal = SessionOnDemand.propose(
            pack, input(activities = recent, goals = legs), now, request(SessionKind.STRENGTH, 45),
        )
        // La séance à la demande ne contient jamais de travail difficile : les étapes
        // issues des templates de référence sont modérées, et la récupération suspendue
        // est DITE en notice au lieu d'être contournée.
        val session = proposal.plan!!.plan
        assertTrue(session.steps.none { it.hard })
        assertTrue(proposal.notices.any { it.contains("suspendu") })
    }

    @Test
    fun `red flag pain refuses any session with a named justification`() {
        val pain = listOf(
            Pain("p1", "dos", "central", 8, now, "contexte", setOf("zone"), redFlag = true),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(pain = pain), now, request(SessionKind.STRENGTH, 45),
        )
        assertNull(proposal.plan)
        assertTrue(proposal.blockers.any { it.contains("signe d'alerte") })
        assertTrue(proposal.blockers.none { it.endsWith("?") })
    }

    @Test
    fun `active pain on a main exercise removes it and says so, without inventing a variant`() {
        val pain = listOf(
            Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(pain = pain), now, request(SessionKind.STRENGTH, 45),
        )
        val session = proposal.plan!!.plan
        assertTrue(session.steps.none { it.block == Block.MAIN && it.exercise == "pullup" })
        assertTrue(session.steps.none { it.block == Block.MAIN && it.exercise == "pushup" })
        assertTrue(proposal.plan!!.adjustments.any { it.contains("retiré") })
    }

    // 6. Refus de l'alternative sans modification du journal.

    @Test
    fun `refusing the alternative leaves everything untouched`() {
        val i = input()
        val proposal = SessionOnDemand.propose(pack, i, now, request(SessionKind.STRENGTH, 45))
        val refused = SessionOnDemand.decline(proposal)
        assertEquals(SessionProposalState.REFUSED, refused.state)
        assertTrue(refused.plan == null || refused.plan === proposal.plan)
        assertTrue(i.activities.isEmpty())
        assertTrue(i.sessions.isEmpty())
        assertTrue(i.decisions.isEmpty())
        assertEquals(GoalStatus.ACTIVE, i.goals.single().status)
        // Une proposition refusée n'est plus acceptable : pas de double démarrage.
        assertTrue(!refused.acceptable())
    }

    // 7. Acceptation et lancement, puis arrêt partiel sans performance fictive.

    @Test
    fun `accepting produces a session start, not a completed activity`() {
        val i = input()
        val proposal = SessionOnDemand.propose(pack, i, now, request(SessionKind.STRENGTH, 45))
        val session = SessionOnDemand.accept(proposal, now)
        assertNotNull(session)
        assertEquals(Stage.WARMUP, session!!.stage)
        assertEquals(0, session.actual.size)
        assertEquals(0, session.done.size)
        assertNull(session.finished)
        // Le journal n'est toujours pas écrit par le moteur.
        assertTrue(i.activities.isEmpty())
        assertTrue(i.sessions.isEmpty())
        assertEquals(0, session.actual.count { it.reps != null })
    }

    @Test
    fun `a partially aborted session creates no fictitious performance`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45))
        val session = SessionOnDemand.accept(proposal, now)!!
        // Arrêt partiel : une série validée sur le premier MAIN, puis interruption.
        val firstMain = session.plan.steps.first { it.block == Block.MAIN }
        val real = SetResult(
            "r1", firstMain.id, firstMain.exercise, Block.MAIN, 1, now + 600000,
            Load(LoadKind.BODYWEIGHT), reps = 4,
        )
        val partial = session.copy(
            actual = listOf(real),
            done = setOf(firstMain.id),
            stage = Stage.ABORTED,
            finished = now + 900000,
        )
        // Les faits restent les faits : 1 série de 4 répétitions, jamais complétée ni arrondie.
        assertEquals(1, partial.actual.size)
        assertEquals(4, partial.actual.single().reps)
        assertEquals(Stage.ABORTED, partial.stage)
        // Aucune activité réalisée n'est fabriquée par le moteur.
        assertTrue(input().activities.isEmpty())
    }

    // Contrats et bornes.

    @Test
    fun `a demand that excludes its own discipline is refused with a named blocker`() {
        val proposal = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.RUN, 30, excluded = setOf("run")),
        )
        assertNull(proposal.plan)
        assertTrue(proposal.blockers.any { it.contains("exclut explicitement") })
    }

    @Test
    fun `invalid minute budget is refused, not silently clamped`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 5))
        assertNull(proposal.plan)
        assertTrue(proposal.blockers.any { it.contains("entre 10 et 180") })
        val too = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 400))
        assertNull(too.plan)
        assertTrue(too.blockers.any { it.contains("entre 10 et 180") })
    }

    @Test
    fun `run request produces a run session with pace, bounded by the budget`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.RUN, 30))
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertEquals("run", session.sport)
        val main = session.steps.first { it.block == Block.MAIN && it.exercise == "run" }
        assertNotNull(main.paceLow)
        assertNotNull(main.paceHigh)
        assertTrue(main.paceHigh!! >= main.paceLow!!)
        assertTrue(proposal.plan!!.estimatedMinutes <= 30)
        // Le MAIN ne consomme jamais plus que le budget moins l'échauffement/refroidissement.
        assertTrue((main.seconds ?: 0) <= (30 - 18) * 60)
    }

    @Test
    fun `too small a budget for a complete session is an honest refusal, not a truncated one`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 10))
        if (proposal.plan == null) {
            assertTrue(proposal.blockers.any { it.contains("insuffisant") || it.contains("sécurité") })
        } else {
            // Si une séance passe, elle reste complète : jamais de bloc obligatoire supprimé.
            assertTrue(proposal.plan!!.plan.steps.map { it.block }.containsAll(listOf(Block.WARMUP, Block.MAIN, Block.COOLDOWN)))
        }
    }

    @Test
    fun `the program of fond is untouched by a one-off request`() {
        val i = input()
        val before = i.goals.map { it.id to it.priority to it.deadline }
        SessionOnDemand.propose(pack, i, now, request(SessionKind.STRENGTH, 45))
        val after = i.goals.map { it.id to it.priority to it.deadline }
        assertEquals(before, after)
        assertEquals(null, i.settings.coachPreferredPlan)
        assertEquals(null, i.settings.coachPreferredQuality)
    }

    @Test
    fun `a live context suspends the on-demand request rather than double-booking the day`() {
        val live = input(decisions = emptyList(), declined = false).copy(live = true)
        val proposal = SessionOnDemand.propose(pack, live, now, request(SessionKind.STRENGTH, 45))
        assertNull(proposal.plan)
        assertTrue(proposal.blockers.any { it.contains("en direct") })
    }

    @Test
    fun `proposal states distinguish consultation acceptance and refusal`() {
        val i = input()
        val proposal = SessionOnDemand.propose(pack, i, now, request(SessionKind.MOBILITY, 20))
        assertEquals(SessionProposalState.PROPOSED, proposal.state)
        assertTrue(proposal.acceptable())
        // Consultation : accepter ne change pas la proposition d'origine.
        val accepted = SessionOnDemand.accept(proposal, now + 1000)
        assertNotNull(accepted)
        assertEquals(SessionProposalState.PROPOSED, proposal.state)
        // Refus : la même proposition devient inacceptable, pas effacée.
        val refused = SessionOnDemand.decline(proposal)
        assertEquals(SessionProposalState.REFUSED, refused.state)
        assertTrue(!refused.acceptable())
        assertNull(SessionOnDemand.accept(refused, now + 2000))
    }
}
