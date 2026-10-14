package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contre-épreuves d'intégration du checkpoint 41.
 * Elles ne modifient pas les règles de Mistral : elles constatent le comportement
 * du moteur importé sur le pack du produit.
 */
class SessionOnDemandQualificationTest {

    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String, quality: String) = Goal(
        id, id, quality, "general_$quality",
        null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now,
    )

    private fun exposure(id: String, exercise: String, daysAgo: Long, reps: Int) = Activity(
        id, "strength", now - daysAgo * day, "dos", duration = 240000,
        sources = listOf(Source(Origin.MANUAL, "test", at = now - daysAgo * day)),
        sets = (1..3).map { n ->
            SetResult(
                "$id-$n", "$id-main", exercise, Block.MAIN, n, now - daysAgo * day,
                Load(LoadKind.BODYWEIGHT), reps = reps, techniqueOk = true,
            )
        },
        planned = mapOf("$id-main" to 3),
    )

    private fun input(activities: List<Activity>, goals: List<Goal>) = Input(
        activities,
        goals,
        emptyList(),
        pack.equipment.map { it.copy(confirmed = true) },
        Settings(),
        emptyList(),
        false,
        false,
        emptyList(),
    )

    @Test
    fun `filterHardWork removes only the hard step that serves the suspended legs goal`() {
        val legs = goal("legs", "legs")
        val facts = input(emptyList(), listOf(legs))
        val recovery = CoachRecovery.review(pack, facts, legs, now)
        val period = CoachPeriodization.review(legs, now)
        assertTrue(recovery.blocksHardWork)
        assertFalse(CoachPeriodization.blocksDirectHardWork(period))

        val pushup = pack.templates.first { it.id == "push" }.steps.first { it.exercise == "pushup" }
        val squat = pack.templates.first { it.id == "foundation" }.steps.first { it.exercise == "squat" }
            .copy(hard = true)
        assertTrue(pushup.hard)
        assertTrue("legs" in pack.exercises.first { it.id == "squat" }.transfers)
        assertFalse("legs" in pack.exercises.first { it.id == "pushup" }.transfers)
        val plan = Plan(
            id = "probe-hard-work",
            name = "Sonde",
            sport = "strength",
            steps = listOf(pushup, squat),
        )
        val notices = mutableListOf<String>()
        val filtered = SessionOnDemand.filterHardWork(
            pack, plan, listOf(legs), mapOf(legs.id to period), mapOf(legs.id to recovery), notices,
        )
        val kept = filtered.steps.map { it.exercise }
        assertTrue(
            "pushup doit rester : il ne sert pas l'objectif jambes. Conservé : $kept. Notices : $notices",
            filtered.steps.any { it.exercise == "pushup" && it.hard },
        )
        assertFalse(
            "le squat difficile doit être retiré : il sert l'objectif jambes. Conservé : $kept. Notices : $notices",
            filtered.steps.any { it.exercise == "squat" },
        )
    }

    @Test
    fun `a suspended legs goal keeps a recent pushup beside a moderate squat`() {
        val legs = goal("legs", "legs")
        val activities = listOf(
            exposure("stale-squat", "squat", 26, 8),
            exposure("fresh-push", "pushup", 2, 6),
        )
        val proposal = SessionOnDemand.propose(
            pack, input(activities, listOf(legs)), now,
            SessionOnDemandRequest(SessionKind.STRENGTH, 45, at = now),
        )
        val session = proposal.plan?.plan
        val mains = session?.steps?.filter { it.block == Block.MAIN }?.map { it.exercise }.orEmpty()
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        assertNotNull(session)
        assertTrue(
            "pushup a une exposition récente et ne transfère pas vers legs. MAIN obtenus : $mains. Notices : ${proposal.notices}",
            mains.contains("pushup"),
        )
        assertTrue("squat modéré conservé. MAIN : $mains", mains.contains("squat"))
        assertTrue(session!!.steps.none { it.hard && it.exercise == "squat" })
    }

    @Test
    fun `full body 45 without history states a shorter safe session honestly`() {
        val proposal = SessionOnDemand.propose(
            pack, input(emptyList(), listOf(goal("run", "run"))), now,
            SessionOnDemandRequest(SessionKind.STRENGTH, 45, at = now),
        )
        assertTrue(proposal.blockers.joinToString(" | "), proposal.blockers.isEmpty())
        val offered = proposal.plan!!
        val session = offered.plan
        val mains = session.steps.filter { it.block == Block.MAIN }
        val qualities = mains.associate { step ->
            step.exercise to pack.exercises.first { it.id == step.exercise }.transfers.keys.sorted()
        }
        val blocks = session.steps.map { it.block }.toSet()
        assertEquals(offered.estimatedMinutes.toLong(), Coach.estimateMinutes(session).toLong())
        assertTrue(blocks.containsAll(Block.entries.toList()))
        assertEquals(listOf("wall_pushup", "squat", "bridge", "calf"), mains.map { it.exercise })
        assertTrue(session.steps.none { it.hard })
        assertFalse(session.calibration)
        val estimated = offered.estimatedMinutes
        val half = 45 / 2
        // « inférieure au budget » n'était pas un contrat à part : il fallait dire
        // qu'une séance plus courte est assumée. La notice doit maintenant nommer la
        // durée proposée, le budget de 45 min et la raison de l'écart.
        val gap = proposal.notices.firstOrNull {
            it.contains(estimated.toString()) && it.contains("45")
        }
        val said = gap != null && (
            gap.contains("plafonnent") ||
                gap.contains("n'est pas comblé") ||
                gap.contains("prescriptions sûres")
            )
        assertTrue(
            "durée $estimated min pour un budget de 45 ; seuil entier budget/2 = $half ; notice (durée, budget, raison) = $said ; qualités MAIN = $qualities ; raisons = ${offered.reasons} ; notices = ${proposal.notices}",
            estimated >= 45 || (estimated < 45 && said),
        )
    }
}
