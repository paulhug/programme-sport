package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MISSION 49B — EXTENSION DES SÉANCES LIBRES MULTISPORTS : TYPE de séance.
 *
 * Le type multisport (endurance / fractionné / randonnée vallonnée) change
 * RÉELLEMENT la prescription : structures distinctes, efforts bornés par durées
 * et perception — jamais une vitesse inventée. Rétrocompatibilité : null ou
 * ENDURANCE = comportement cp49 exact, cp48 intact.
 */
class MultisportSessionTypeTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal() =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(activities: List<Activity> = emptyList()) = Input(
        activities, listOf(goal()), emptyList(), pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun request(kind: SessionKind, minutes: Int, type: MultisportOnDemand.MultisportSessionKind? = null) =
        SessionOnDemandRequest(kind = kind, minutes = minutes, multisportKind = type, at = now)

    private fun mains(p: SessionOnDemandProposal) = p.plan!!.plan.steps.filter { it.block == Block.MAIN }

    private fun activityAt(sport: String, minutes: Long, at: Long = now - 2 * day) = Activity(
        "a-$sport-$minutes-$at", sport, at, "normal", duration = minutes * 60,
        sources = listOf(Source(Origin.MANUAL, "test", at = at)),
    )

    // — Vélo : endurance vs fractionné RÉELLEMENT distincts —
    @Test
    fun `bike intervals produce a genuinely different structure with no invented power`() {
        val endurance = SessionOnDemand.propose(pack, input(), now, request(SessionKind.BIKE, 45))
        val intervals = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.BIKE, 45, MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertTrue(endurance.blockers.isEmpty() && intervals.blockers.isEmpty())
        // ENDURANCE : un seul bloc continu (cp49).
        assertEquals(1, mains(endurance).size)
        // INTERVALS : échauffement + série d'efforts — structure réellement différente.
        val intervalSteps = mains(intervals)
        assertEquals(2, intervalSteps.size)
        val fast = intervalSteps[1]
        assertTrue(fast.sets > 1)
        assertEquals(240, fast.seconds!!)
        assertEquals(120, fast.rest)
        // AUCUNE puissance ni vitesse inventée : la perception borne l'effort.
        assertNull(fast.paceLow)
        assertTrue(fast.instruction.contains("Aucune puissance cible"))
        assertTrue(intervals.notices.any { it.contains("AUCUNE puissance ni vitesse inventée") })
        assertTrue(intervals.notices.none { it.contains("Endurance à intensité conversation uniquement") })
        assertTrue(endurance.notices.any { it.contains("Endurance à intensité conversation uniquement") })
    }

    // — Marche : fractionné par durées, aucune vitesse de référence inventée —
    @Test
    fun `walk intervals are honest durations with perception not invented speed`() {
        val p = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.WALK, 45, MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val steps = mains(p)
        assertEquals(2, steps.size)
        val fast = steps[1]
        assertTrue(fast.sets >= 3)
        assertEquals(120, fast.seconds!!)
        // Perception, pas de vitesse.
        assertTrue(fast.instruction.contains("Aucune vitesse cible"))
        assertTrue(p.notices.any { it.contains("AUCUNE vitesse de référence inventée") })
    }

    // — Randonnée vallonnée : relief réel inconnu, aucun dénivelé inventé —
    @Test
    fun `hilly walk bounds intensity by perception and invents no elevation`() {
        val p = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.WALK, 60, MultisportOnDemand.MultisportSessionKind.HILLY_WALK),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mains(p).single()
        assertTrue(main.instruction.contains("Terrain vallonné"))
        assertTrue(main.instruction.contains("Aucun dénivelé cible"))
        assertTrue(p.notices.any { it.contains("aucun dénivelé n'est inventé") })
    }

    // — Natation : fractionné REFUSÉ honnêtement, endurance intacte —
    @Test
    fun `swim intervals are refused honestly while endurance remains available`() {
        val refused = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.SWIM, 40, MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertNull(refused.plan)
        assertTrue(refused.blockers.any { it.contains("Fractionné en natation") })
        assertTrue(refused.blockers.any { it.contains("Voie réellement disponible") })
        // L'endurance natation reste proposable (cp49 intact).
        val endurance = SessionOnDemand.propose(pack, input(), now, request(SessionKind.SWIM, 40))
        assertTrue(endurance.blockers.isEmpty())
        assertEquals("swim_freestyle", mains(endurance).single().exercise)
    }

    // — Rétrocompatibilité : null = ENDURANCE = cp49 exact —
    @Test
    fun `null and endurance produce the exact cp49 behaviour`() {
        val nullType = SessionOnDemand.propose(pack, input(), now, request(SessionKind.BIKE, 45, null))
        val endurance = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.BIKE, 45, MultisportOnDemand.MultisportSessionKind.ENDURANCE),
        )
        assertTrue(nullType.blockers.isEmpty() && endurance.blockers.isEmpty())
        assertEquals(
            nullType.plan!!.plan.steps.map { it.id to it.seconds },
            endurance.plan!!.plan.steps.map { it.id to it.seconds },
        )
    }

    // — Sport 48 intact : les types course ne sont pas touchés —
    @Test
    fun `run kinds keep working unchanged`() {
        val leger = pack.tests.first { it.id == "leger_20m" }
        val s = ShuttleBenchmark.result(6, 9)
        val test = TestResult(
            "ll-$now", leger.id, s.total.toDouble(), now - 3 * day, true, true, attempt = "ll-$now",
            context = "standardized", version = leger.version,
            seconds = (s.total * 20.0 / ShuttleBenchmark.speed(6)),
            distanceM = s.total * 20.0, lowerIsBetter = false, shuttle = s, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
        val p = SessionOnDemand.propose(
            pack, input(), now,
            SessionOnDemandRequest(kind = SessionKind.RUN, minutes = 45, runKind = RunSessionsOnDemand.Kind.TEMPO, at = now),
            listOf(test),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        assertEquals(20 * 60, mains(p).single().seconds!!)
    }

    // — Le type multisport ne déborde pas sur les autres disciplines —
    @Test
    fun `intervals type does not leak into run or strength`() {
        // Course : le type multisport est ignoré, la course facile cp46 est produite.
        val run = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.RUN, 35, MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertTrue(run.blockers.joinToString(" | "), run.blockers.isEmpty())
        assertEquals("run", mains(run).single().exercise)
        assertEquals(1, mains(run).single().sets)
        // Musculation : inchangée (le type multisport ne la concerne pas).
        val strength = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.STRENGTH, 45, MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertTrue(strength.blockers.isEmpty())
        assertEquals(
            setOf("wall_pushup", "squat", "bridge", "calf"),
            strength.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }.toSet(),
        )
    }

    // — Conversation : type multisport compris, dernier choix conservé —
    @Test
    fun `conversation understands multisport session types and keeps last choice`() {
        val state0 = OnDemandConversationState(startedAt = now)
        // « Un vélo de 45 minutes » puis « plutôt fractionné » : le type se pose
        // sur la discipline multisport déjà établie.
        val (s1, t1) = SessionOnDemandConversation.turn(
            pack, input(), now, state0, "Je veux faire du vélo 45 minutes",
        )
        assertTrue("séance attendue : $t1", t1 is OnDemandConversationTurn.Offered)
        assertEquals(SessionKind.BIKE, s1.kind)
        val (s2, t2) = SessionOnDemandConversation.turn(
            pack, input(), now, s1, "Plutôt fractionné en fait",
        )
        assertTrue(t2 is OnDemandConversationTurn.Offered)
        assertEquals(MultisportOnDemand.MultisportSessionKind.INTERVALS, s2.multisportKind)
        val offered = t2 as OnDemandConversationTurn.Offered
        // La proposition est RÉELLEMENT fractionnée (structure d'efforts).
        val intervalSteps = offered.proposal.plan!!.plan.steps.filter { it.block == Block.MAIN }
        assertTrue("structure fractionnée attendue : ${intervalSteps.map { it.sets }}", intervalSteps.any { it.sets > 1 })
        // « Randonnée vallonnée » explicite porte sa discipline.
        val (s3, t3) = SessionOnDemandConversation.turn(
            pack, input(), now, OnDemandConversationState(startedAt = now), "Une randonnée vallonnée de 2 heures",
        )
        assertTrue(t3 is OnDemandConversationTurn.Offered)
        assertEquals(SessionKind.WALK, s3.kind)
        assertEquals(MultisportOnDemand.MultisportSessionKind.HILLY_WALK, s3.multisportKind)
        assertEquals(120, s3.minutes)
    }

    // — Ruck : le fractionné s'applique aussi, charge inchangée —
    @Test
    fun `ruck intervals keep the carried load convention`() {
        val p = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.RUCK, 45, MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        // Sans démonstration : la charge portée reste INCONNUE avec méthode de choix.
        val fast = mains(p)[1]
        assertTrue(fast.instruction.contains("Poids porté INCONNU"))
    }

    // — Historique : le fractionné reste borné par le démontré —
    @Test
    fun `intervals volume is bounded by demonstrated level`() {
        val acts = listOf(activityAt("bike", 40))
        val p = SessionOnDemand.propose(
            pack, input(activities = acts), now, request(SessionKind.BIKE, 30, MultisportOnDemand.MultisportSessionKind.INTERVALS),
        )
        assertTrue(p.blockers.isEmpty())
        // Budget 30 - 12 = 18 min de travail : 3 efforts de 4+2 = 18 → 3 sets max.
        val fast = mains(p)[1]
        assertTrue(fast.sets <= 3)
    }
}
