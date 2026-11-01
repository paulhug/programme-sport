package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0 Experience 2027 — séance alternative à la demande : composition adaptative.
 *
 * La durée est une intention de planification : la séance vise réellement le budget
 * demandé (20, 45, 90, 120 min… toute la plage 10..180) par passages, séries plafonnées
 * et compléments du catalogue — jamais par gonflement d'échauffement ni volume inventé.
 *
 * Contre-épreuves Cursor (SessionOnDemandQualificationTest, PR #66) reproduites ici :
 * - filterHardWork retire l'étape qui SERT l'objectif suspendu, pas le plan entier ;
 * - une séance plus courte que le budget porte la notice honnête (deux nombres dits) ;
 * - aucune notice « étapes difficiles retirées » sans retrait réel.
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
    ) = Goal(
        id, id, quality, if (quality == "run") "run_5k_seconds" else "general_$quality",
        null, "s", priority, deadline, GoalStatus.ACTIVE, now, now,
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

    private fun exposureActivity(
        id: String,
        exercise: String,
        daysAgo: Long,
        reps: Int,
        load: Load = Load(LoadKind.BODYWEIGHT),
        sets: Int = 3,
        rpe: Double? = null,
    ) = Activity(
        id, "strength", now - daysAgo * day, "dos", duration = 240000,
        rpe = rpe,
        sources = listOf(Source(Origin.MANUAL, "test", at = now - daysAgo * day)),
        sets = (1..sets).map { n ->
            SetResult(
                "$id-$n", "$id-main", exercise, Block.MAIN, n, now - daysAgo * day,
                load, reps = reps, techniqueOk = true, rpe = rpe,
            )
        },
        planned = mapOf("$id-main" to sets),
    )

    /** Toute proposition de force : blocs complets, durée ≤ budget, aucune étape dure sans exposition, aucun hard retourné, calibration honnête. */
    private fun assertStrengthInvariant(proposal: SessionOnDemandProposal, budget: Int, history: Boolean) {
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val offered = proposal.plan!!
        val session = offered.plan
        val blocks = session.steps.map { it.block }.toSet()
        assertTrue("blocs manquants: $blocks", blocks.containsAll(Block.entries.toList()))
        assertTrue("durée ${offered.estimatedMinutes} > budget $budget", offered.estimatedMinutes <= budget)
        assertEquals(offered.estimatedMinutes.toLong(), Coach.estimateMinutes(session).toLong())
        assertTrue(session.steps.filter { it.block == Block.MAIN }.all { it.tempo != null && it.rir != null })
        if (!history) {
            assertTrue("aucun hard sans exposition réelle", session.steps.none { it.hard })
            assertFalse(session.calibration)
        }
        // Écart honnête : si la séance est plus courte, la même notice nomme la durée
        // proposée, le budget demandé et la raison (plafond catalogue / restrictions,
        // reliquat non comblé). La formule « inférieure au budget » seule ne suffit pas.
        if (offered.estimatedMinutes < budget) {
            val gap = proposal.notices.firstOrNull {
                it.contains(offered.estimatedMinutes.toString()) && it.contains(budget.toString())
            }
            assertTrue(
                "l'écart doit nommer ${offered.estimatedMinutes} min, le budget $budget et la raison. Notices : ${proposal.notices}",
                gap != null && (
                    gap.contains("plafonnent") ||
                        gap.contains("n'est pas comblé") ||
                        gap.contains("prescriptions sûres")
                    ),
            )
        }
        // Notices = actions réelles : aucune mention de retrait d'étapes dures sans hard dans le squelette d'origine.
        assertTrue(proposal.notices.none { it.contains("étape difficile retirée") && session.steps.any { s -> s.hard } })
    }

    // 1. Recette centrale : course prévue → Full Body 45 minutes, immédiatement exploitable.

    @Test
    fun `full body 45 without history produces a complete session aiming the requested duration`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45))
        assertStrengthInvariant(proposal, 45, history = false)
        val mains = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }
        // Prise de repères : socle modéré du catalogue, aucun hard sans exposition.
        assertEquals(listOf("wall_pushup", "squat", "bridge", "calf"), mains)
        assertTrue(proposal.plan!!.reasons.none { it.endsWith("?") })
    }

    @Test
    fun `hard exercises enter the session only with a recent real main exposure`() {
        val history = listOf(
            exposureActivity("h-push", "pushup", 3, 6),
            exposureActivity("h-pull", "pullup", 3, 3),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities = history), now, request(SessionKind.STRENGTH, 45),
        )
        assertStrengthInvariant(proposal, 45, history = true)
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }
        assertTrue(mains.any { it.exercise == "pushup" })
        assertTrue(mains.any { it.exercise == "pullup" })
        assertTrue(session.steps.any { it.block == Block.WARMUP && it.exercise == "scap_pull" })
        // Couverture complète dite : tirage présent.
        assertTrue(proposal.notices.any { it.contains("Couverture complète") })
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

    // 2. Composition adaptative : la durée demandée est visée, toute la plage.

    @Test
    fun `twenty minute full body is a real twenty minute session not a truncated ninety`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 20))
        assertStrengthInvariant(proposal, 20, history = false)
        // Une séance de 20 minutes compose différemment : séries réduites, aucun
        // gonflement d'échauffement, aucun passage artificiel.
        val session = proposal.plan!!.plan
        assertTrue(session.steps.filter { it.block == Block.MAIN }.none { it.id.startsWith("od-r") })
    }

    @Test
    fun `ninety minute full body without history stays at the catalog dose and says the gap`() {
        // Volume démontré : sans exposition comparable, la capacité est inconnue et la
        // durée demandée ne justifie JAMAIS une augmentation de volume — ni séries
        // portées, ni passages répétés, ni exercice inventé. L'écart est DIT.
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 90))
        assertStrengthInvariant(proposal, 90, history = false)
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }
        // Un seul passage, doses EXACTES du catalogue.
        assertTrue(mains.none { it.id.startsWith("od-r") })
        mains.groupBy { it.exercise }.forEach { (exercise, steps) ->
            val catalog = pack.templates.flatMap { it.steps }
                .first { it.block == Block.MAIN && it.exercise == exercise }.sets
            assertEquals("dose catalogue exacte pour $exercise", catalog, steps.sumOf { it.sets })
        }
    }

    @Test
    fun `ninety minute full body with demonstrated exposures composes justified rounds`() {
        // Avec des expositions sur CHAQUE exercice principal, les passages sont
        // justifiables — et les étapes difficiles restent bornées à 2 passages.
        val history = listOf(
            exposureActivity("h-push", "pushup", 3, 6),
            exposureActivity("h-pull", "pullup", 3, 3),
            exposureActivity("h-squat", "squat", 3, 8),
            exposureActivity("h-bridge", "bridge", 3, 10),
            exposureActivity("h-calf", "calf", 3, 8),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities = history), now, request(SessionKind.STRENGTH, 90),
        )
        assertStrengthInvariant(proposal, 90, history = true)
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }
        assertTrue(mains.any { it.id.startsWith("od-r") })
        // Étapes difficiles bornées : jamais plus de 2 passages de hard.
        val hardExercises = mains.filter { it.hard }.map { it.exercise }.distinct()
        hardExercises.forEach { exercise ->
            assertTrue(
                "au plus 2 passages de $exercise",
                mains.count { it.exercise == exercise } <= 2,
            )
        }
        assertTrue(proposal.plan!!.adjustments.any { it.contains("passages") })
    }

    @Test
    fun `one hundred twenty minute full body without history refuses to fill the clock`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 120))
        assertStrengthInvariant(proposal, 120, history = false)
        // La séance reste à la dose de référence du catalogue ; l'écart avec le budget
        // demandé est DIT avec les deux nombres — jamais comblé par du volume.
        assertTrue(proposal.plan!!.estimatedMinutes < 120)
        assertTrue(proposal.notices.any { it.contains(proposal.plan!!.estimatedMinutes.toString()) && it.contains("120") })
    }

    @Test
    fun `sampling the whole duration range never exceeds the budget`() {
        // La règle est générale : pour TOUTE durée valide, la séance ne dépasse jamais
        // le budget et reste complète. 10 minutes peut être refusée honnêtement.
        for (minutes in listOf(15, 25, 35, 60, 75, 100, 150, 180)) {
            val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, minutes))
            if (proposal.plan != null) {
                assertTrue("à $minutes min", proposal.plan!!.estimatedMinutes <= minutes)
                assertTrue(
                    "à $minutes min",
                    proposal.plan!!.plan.steps.map { it.block }.containsAll(Block.entries.toList()),
                )
            } else {
                assertTrue("à $minutes min", proposal.blockers.isNotEmpty())
            }
        }
    }

    // 3. Musculation prévue → mobilité légère 20 minutes.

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

    // 4. Matériel.

    @Test
    fun `no equipment produces an equipment free session without inventing substitutes`() {
        val proposal = SessionOnDemand.propose(
            pack, input(equipment = emptyList()), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertTrue(session.steps.any { it.block == Block.MAIN })
        assertTrue(session.steps.none { pack.exercises.find { e -> e.id == it.exercise }?.equipment.orEmpty().isNotEmpty() })
        assertTrue(session.steps.none { it.exercise == "pullup" })
        assertTrue(session.steps.none { it.exercise == "pushup" })
    }

    @Test
    fun `bodyweight only request keeps only equipment free exercises`() {
        val proposal = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.STRENGTH, 45, bodyweightOnly = true),
        )
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertTrue(session.steps.any { it.block == Block.MAIN })
        assertTrue(session.steps.none { pack.exercises.find { e -> e.id == it.exercise }?.equipment.orEmpty().isNotEmpty() })
        assertTrue(session.steps.all { it.load.kind == LoadKind.BODYWEIGHT })
    }

    @Test
    fun `restricted equipment composes within the safe subset`() {
        // Matériel restreint : seulement le banc. Les exercices à matériel restent hors
        // du squelette ; la séance se compose sur le socle au poids du corps.
        val bench = pack.equipment.filter { it.id == "bench" }.map { it.copy(confirmed = true) }
        val proposal = SessionOnDemand.propose(
            pack, input(equipment = bench), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertTrue(session.steps.none { it.exercise == "pullup" })
        assertStrengthInvariant(proposal, 45, history = false)
    }

    // 5. Charges.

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
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        val main = session.steps.first { it.block == Block.MAIN && it.exercise == "squat" }
        assertEquals(LoadKind.MACHINE, main.load.kind)
        assertEquals(80.0, main.load.kg!!, 0.0)
        assertEquals("leg_press_machine", main.load.equipment)
        assertTrue(main.instruction.contains("reprise de ta dernière exposition"))
        assertTrue(proposal.notices.any { it.contains("squat") && it.contains("comparable") })
    }

    @Test
    fun `no calibration means bodyweight and an explicit load-choice method, never a guessed max`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45))
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }
        assertTrue(mains.isNotEmpty())
        assertTrue(mains.none { it.load.kind in setOf(LoadKind.BAR_TOTAL, LoadKind.PAIR, LoadKind.MACHINE) })
        mains.forEach {
            assertEquals(LoadKind.BODYWEIGHT, it.load.kind)
            assertTrue(it.instruction.contains("poids du corps"))
            assertTrue(it.instruction.contains("réserve"))
        }
        assertTrue(proposal.notices.any { it.contains("aucune exposition réalisée comparable") })
    }

    // 6. Récupération — contre-épreuves Cursor.

    @Test
    fun `filterHardWork removes only the hard step that serves the suspended goal`() {
        // Contre-épreuve Cursor 1 : Coach.serves évalué SUR L'ÉTAPE, pas sur le plan.
        val legs = goal("legs", "legs")
        val facts = input(emptyList(), listOf(legs))
        val recovery = CoachRecovery.review(pack, facts, legs, now)
        val period = CoachPeriodization.review(legs, now)
        assertTrue(recovery.blocksHardWork)
        assertFalse(CoachPeriodization.blocksDirectHardWork(period))
        val pushup = pack.templates.first { it.id == "push" }.steps.first { it.exercise == "pushup" }
        val squat = pack.templates.first { it.id == "foundation" }.steps.first { it.exercise == "squat" }
            .copy(hard = true)
        val plan = Plan("probe", "Sonde", "strength", listOf(pushup, squat))
        val notices = mutableListOf<String>()
        val filtered = SessionOnDemand.filterHardWork(
            pack, plan, listOf(legs), mapOf(legs.id to period), mapOf(legs.id to recovery), notices,
        )
        val kept = filtered.steps.map { it.exercise }
        assertTrue("pushup doit rester : il ne sert pas l'objectif jambes. Conservé : $kept", filtered.steps.any { it.exercise == "pushup" && it.hard })
        assertFalse("le squat difficile doit être retiré : il sert l'objectif jambes. Conservé : $kept", filtered.steps.any { it.exercise == "squat" })
    }

    @Test
    fun `a suspended legs goal keeps a recent pushup beside a moderate squat`() {
        // Contre-épreuve Cursor 2 : pushup (push/core) reste alors que legs est suspendu.
        val legs = listOf(goal("legs", "legs"))
        val activities = listOf(
            exposureActivity("stale-squat", "squat", 26, 8),
            exposureActivity("fresh-push", "pushup", 2, 6),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities = activities, goals = legs), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        val mains = session.steps.filter { it.block == Block.MAIN }.map { it.exercise }
        assertTrue("pushup a une exposition récente et ne transfère pas vers legs. MAIN : $mains", mains.contains("pushup"))
        assertTrue("squat modéré conservé. MAIN : $mains", mains.contains("squat"))
        assertTrue(session.steps.none { it.hard && it.exercise == "squat" })
    }

    @Test
    fun `full body 45 without history states a shorter session honestly with both numbers`() {
        // Contre-épreuve Cursor 3 : la notice d'écart dit la durée estimée ET le budget.
        val proposal = SessionOnDemand.propose(
            pack, input(emptyList(), listOf(goal("run", "run"))), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val offered = proposal.plan!!
        val estimated = offered.estimatedMinutes
        val gap = proposal.notices.firstOrNull {
            it.contains(estimated.toString()) && it.contains("45")
        }
        val said = gap != null && (
            gap.contains("plafonnent") ||
                gap.contains("n'est pas comblé") ||
                gap.contains("prescriptions sûres")
            )
        assertTrue(
            "durée $estimated min pour un budget de 45 ; la notice doit nommer la durée, le budget et la raison. Notices : ${proposal.notices}",
            estimated >= 45 || (estimated < 45 && said),
        )
    }

    @Test
    fun `recovery notice appears only when a hard step was actually removed`() {
        // Sans historique (aucun hard dans le squelette) : aucune notice de retrait
        // d'étape difficile — chaque notice correspond à une action réelle.
        val proposal = SessionOnDemand.propose(
            pack, input(emptyList(), listOf(goal("legs", "legs"))), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.isEmpty())
        assertTrue(proposal.notices.none { it.contains("étape difficile retirée") })
    }

    @Test
    fun `hard step serving a suspended goal is removed with a named notice`() {
        val push = listOf(goal("push", "push"))
        val stalePush = (1..3).map { i -> exposureActivity("s$i", "pushup", 25L + i, 6, rpe = 9.5) }
        val proposal = SessionOnDemand.propose(
            pack, input(activities = stalePush, goals = push), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertTrue(session.steps.none { it.exercise == "pushup" })
        assertTrue(session.steps.any { it.block == Block.MAIN })
        assertTrue(proposal.plan!!.adjustments.any { it.contains("étape difficile retirée") })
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
    fun `active pain removes every concerned step including warmup without inventing a variant`() {
        val pain = listOf(
            Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(pain = pain), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertTrue(session.steps.none { it.block == Block.MAIN && it.exercise == "wall_pushup" })
        assertTrue(session.steps.none { it.exercise == "wall_slide" })
        assertTrue(session.steps.any { it.block == Block.WARMUP })
        assertTrue(session.steps.any { it.block == Block.MAIN })
        assertTrue(proposal.plan!!.adjustments.any { it.contains("retirée") || it.contains("retiré") })
    }

    // 7. Refus / acceptation.

    @Test
    fun `refusing the alternative leaves everything untouched`() {
        val i = input()
        val proposal = SessionOnDemand.propose(pack, i, now, request(SessionKind.STRENGTH, 45))
        val refused = SessionOnDemand.decline(proposal)
        assertEquals(SessionProposalState.REFUSED, refused.state)
        assertTrue(refused.plan === proposal.plan)
        assertTrue(i.activities.isEmpty())
        assertTrue(i.sessions.isEmpty())
        assertTrue(i.decisions.isEmpty())
        assertEquals(GoalStatus.ACTIVE, i.goals.single().status)
        assertFalse(refused.acceptable())
    }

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
        assertTrue(i.activities.isEmpty())
        assertTrue(i.sessions.isEmpty())
    }

    @Test
    fun `a partially aborted session creates no fictitious performance`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 45))
        val session = SessionOnDemand.accept(proposal, now)!!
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
        assertEquals(1, partial.actual.size)
        assertEquals(4, partial.actual.single().reps)
        assertEquals(Stage.ABORTED, partial.stage)
        assertTrue(input().activities.isEmpty())
    }

    // 8. Contrats et bornes.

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
    fun `too small a budget is an honest refusal with the real minimum, not a truncated session`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 10))
        assertNull(proposal.plan)
        assertTrue(proposal.blockers.any { it.contains("insuffisant") && it.contains("minutes dans ce contexte") })
    }

    @Test
    fun `run request produces a run session with pace, aiming the budget`() {
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.RUN, 30))
        assertTrue(proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertEquals("run", session.sport)
        val main = session.steps.first { it.block == Block.MAIN && it.exercise == "run" }
        assertNotNull(main.paceLow)
        assertNotNull(main.paceHigh)
        assertTrue(main.paceHigh!! >= main.paceLow!!)
        assertTrue(proposal.plan!!.estimatedMinutes <= 30)
        assertTrue((main.seconds ?: 0) <= (30 - 18) * 60)
    }

    @Test
    fun `the program of fond is untouched by a one-off request`() {
        val i = input()
        val before = i.goals.map { Triple(it.id, it.priority, it.deadline) }
        SessionOnDemand.propose(pack, i, now, request(SessionKind.STRENGTH, 45))
        val after = i.goals.map { Triple(it.id, it.priority, it.deadline) }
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
        val accepted = SessionOnDemand.accept(proposal, now + 1000)
        assertNotNull(accepted)
        assertEquals(SessionProposalState.PROPOSED, proposal.state)
        val refused = SessionOnDemand.decline(proposal)
        assertEquals(SessionProposalState.REFUSED, refused.state)
        assertFalse(refused.acceptable())
        assertNull(SessionOnDemand.accept(refused, now + 2000))
    }

    // Volume « démontré » — politique P0 (contre-épreuves Cursor volume).

    @Test
    fun `volume never exceeds the demonstrated ceiling even at one hundred eighty minutes`() {
        // Sans historique, toute la plage 10..180 reste à la dose catalogue : la durée
        // cible ne justifie jamais à elle seule une augmentation de volume.
        for (minutes in listOf(20, 45, 90, 120, 180)) {
            val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, minutes))
            assertTrue(proposal.blockers.joinToString(" | ") + " à $minutes", proposal.plan != null)
            val mains = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }
            mains.groupBy { it.exercise }.forEach { (exercise, steps) ->
                val catalog = pack.templates.flatMap { it.steps }
                    .first { it.block == Block.MAIN && it.exercise == exercise }.sets
                assertTrue(
                    "à $minutes min, $exercise : ${steps.sumOf { it.sets }} séries > catalogue $catalog",
                    steps.sumOf { it.sets } <= catalog,
                )
                assertTrue("à $minutes min, $exercise répété", steps.size == 1)
            }
        }
    }

    @Test
    fun `partial exposures repeat only the demonstrated exercises and keep the others at the catalog dose`() {
        // Expositions sur pompes/tractions/squat mais pas pont/mollets : les passages
        // supplémentaires concernent UNIQUEMENT les exercices à capacité DÉMONTRÉE — répéter
        // un exercice est justifié par SA propre exposition. Les autres restent à la dose
        // EXACTE du catalogue, en un seul passage : aucune donnée n'est une permission.
        //
        // Lot B — la règle précédente (« aucun passage multiple tant qu'un exercice principal
        // reste de capacité inconnue ») était une limitation ARTIFICIELLE de composition :
        // elle écartait le budget alors même que les expositions permettaient de le servir.
        val history = listOf(
            exposureActivity("h-push", "pushup", 3, 6),
            exposureActivity("h-pull", "pullup", 3, 3),
            exposureActivity("h-squat", "squat", 3, 8),
        )
        val demonstrated = setOf("pushup", "pullup", "squat")
        val proposal = SessionOnDemand.propose(
            pack, input(activities = history), now, request(SessionKind.STRENGTH, 90),
        )
        assertStrengthInvariant(proposal, 90, history = true)
        val mains = proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }
        // Un passage supplémentaire ne concerne QUE les exercices démontrés.
        mains.filter { it.id.startsWith("od-r") }.forEach { step ->
            assertTrue("passage sur un exercice non démontré : ${step.exercise}", step.exercise in demonstrated)
        }
        // Les exercices NON démontrés : dose catalogue exacte, un seul passage.
        val bridgeSteps = mains.filter { it.exercise == "bridge" }
        assertEquals("bridge non démontré : un seul passage", 1, bridgeSteps.size)
        assertEquals("bridge non démontré reste au catalogue", 2, bridgeSteps.sumOf { it.sets })
        // Le squat démontré peut dépasser le catalogue — et être répété.
        val squatSteps = mains.filter { it.exercise == "squat" }
        assertTrue("squat démontré peut dépasser le catalogue : ${squatSteps.sumOf { it.sets }}", squatSteps.sumOf { it.sets } >= 2)
    }

    @Test
    fun `stability between neighbouring budgets never drops a structure`() {
        // Une minute de budget en plus ne retire jamais une structure : la prescription
        // est monotone dans le budget (contre-épreuve du 22'→2 passages / 23'→1).
        fun signature(budget: Int): Pair<Int, Int> {
            val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, budget))
            val mains = proposal.plan?.plan?.steps?.filter { it.block == Block.MAIN } ?: return 0 to 0
            return mains.size to mains.sumOf { it.sets }
        }
        var previous = signature(16)
        for (budget in 17..60) {
            val current = signature(budget)
            assertTrue(
                "à $budget min, la structure régresse : $previous -> $current",
                current.first >= previous.first && current.second >= previous.second,
            )
            previous = current
        }
    }

    @Test
    fun `shoulder pain keeps the compatible session and filters supplements before insertion`() {
        // Contre-épreuve Cursor : la douleur retire wall_slide/wall_pushup ; les
        // compléments (side_plank, thoracic — zones épaule) doivent être écartés AVANT
        // insertion, sans faire tomber squat/bridge/mollets.
        val pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")))
        val proposal = SessionOnDemand.propose(
            pack, input(pain = pain), now, request(SessionKind.STRENGTH, 45),
        )
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val session = proposal.plan!!.plan
        assertTrue(session.steps.any { it.block == Block.MAIN && it.exercise == "squat" })
        session.steps.forEach { step ->
            val zones = pack.exercises.firstOrNull { it.id == step.exercise }?.zones.orEmpty()
            assertFalse(
                "${step.exercise} (${step.block}) sollicite l'épaule restreinte",
                BodyLocation.affects("epaule", zones),
            )
        }
    }

    @Test
    fun `announced minimum at refusal is a budget that actually succeeds`() {
        val refused = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, 12))
        assertNull(refused.plan)
        val match = Regex("demande (\\d+) minutes").find(refused.blockers.joinToString(" "))?.groupValues?.get(1)
        assertNotNull("le bloqueur annonce un minimum chiffré", match)
        val announced = match!!.toInt()
        val retry = SessionOnDemand.propose(pack, input(), now, request(SessionKind.STRENGTH, announced))
        assertTrue(
            "le minimum annoncé ($announced) doit réussir ; bloqueurs : ${retry.blockers}",
            retry.plan != null,
        )
    }

    @Test
    fun `run without observed history keeps a prudent main volume and says the gap`() {
        // Contre-épreuve Cursor : plus de footing de 162 min sans historique — le volume
        // principal reste prudent, l'écart avec un budget long est DIT.
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.RUN, 90))
        assertTrue(proposal.blockers.isEmpty())
        val main = proposal.plan!!.plan.steps.first { it.block == Block.MAIN && it.exercise == "run" }
        assertTrue("volume principal sans historique : ${main.seconds}s", (main.seconds ?: 0) <= 1800)
        assertTrue(proposal.plan!!.estimatedMinutes < 90)
        assertTrue(proposal.notices.any { it.contains("reliquat") })
    }

    @Test
    fun `mobility long request keeps the catalog dose instead of stretching`() {
        // Répéter des étirements n'ajoute rien : la demande longue reçoit la dose du
        // catalogue avec l'écart DIT.
        val proposal = SessionOnDemand.propose(pack, input(), now, request(SessionKind.MOBILITY, 90))
        assertTrue(proposal.blockers.isEmpty())
        assertTrue(proposal.plan!!.estimatedMinutes < 90)
        assertTrue(proposal.notices.any { it.contains(proposal.plan!!.estimatedMinutes.toString()) })
    }
}
