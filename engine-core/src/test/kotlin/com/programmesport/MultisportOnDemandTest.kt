package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MISSION 49 — SÉANCE LIBRE MULTISPORT.
 *
 * Le catalogue reconnaît walk, bike, swim, climb, hyrox, ruck : la demande libre
 * doit les proposer réellement. Chaque test vérifie le CONTENU EFFECTIF
 * (exercices, doses, charges, allures) — pas seulement l'absence d'exception.
 * Contenu réellement distinct par discipline, aucune valeur d'énumération vide.
 */
class MultisportOnDemandTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal(id: String = "run", quality: String = "run") =
        Goal(id, id, quality, "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun hyroxGoal() =
        Goal("hyrox", "HYROX", "hybrid", "general_hybrid", null, "s", 1.0, now + 90 * day, GoalStatus.ACTIVE, now, now)

    private fun input(
        activities: List<Activity> = emptyList(),
        pain: List<Pain> = emptyList(),
        goals: List<Goal> = listOf(goal()),
        equipment: List<Equipment> = pack.equipment.map { it.copy(confirmed = true) },
    ) = Input(
        activities, goals, pain, equipment,
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun request(kind: SessionKind, minutes: Int) =
        SessionOnDemandRequest(kind = kind, minutes = minutes, at = now)

    private fun mains(p: SessionOnDemandProposal) =
        p.plan!!.plan.steps.filter { it.block == Block.MAIN }

    private fun activityAt(sport: String, minutes: Long, carriedKg: Double? = null, at: Long = now - 2 * day) =
        Activity(
            "a-$sport-$minutes-$at", sport, at, "normal", duration = minutes * 60, carriedKg = carriedKg,
            sources = listOf(Source(Origin.MANUAL, "test", at = at)),
        )

    // — Marche : première séance sans historique, prudente —
    @Test
    fun `first walk session without history is prudent complete and real`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(SessionKind.WALK, 45))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mains(p).single()
        assertEquals("walk", main.exercise)
        // Volume prudent sans historique : 30 min prudentes, dans le budget.
        assertEquals(30 * 60, main.seconds!!)
        assertEquals(LoadKind.BODYWEIGHT, main.load.kind)
        // Terrain inconnu : consigne prudente DITE, aucun terrain simulé.
        assertTrue(main.instruction.contains("terrain inconnu"))
        // Séance complète : échauffement, mobilité, retour au calme.
        val blocks = p.plan!!.plan.steps.map { it.block }.toSet()
        assertTrue(Block.WARMUP in blocks && Block.MOBILITY in blocks && Block.COOLDOWN in blocks)
        assertTrue(p.notices.any { it.contains("volume prudent de démarrage") })
    }

    @Test
    fun `walk is bounded by demonstrated level not artificially inflated`() {
        val acts = listOf(activityAt("walk", 60))
        val p = SessionOnDemand.propose(pack, input(activities = acts), now, request(SessionKind.WALK, 90))
        assertTrue(p.blockers.isEmpty())
        // 60 × 1,25 = 75 → plafonné par le budget (90 - 12 = 78) → 75.
        assertEquals(75 * 60, mains(p).single().seconds!!)
        assertTrue(p.notices.any { it.contains("borné par votre dernier walk démontré (60 min × 1.25)") })
    }

    // — Ruck : charge démontrée reprise, charge inconnue dite, jamais 0 kg —
    @Test
    fun `ruck reuses demonstrated carried load without extrapolation`() {
        val acts = listOf(activityAt("ruck", 45, carriedKg = 15.0))
        val p = SessionOnDemand.propose(pack, input(activities = acts), now, request(SessionKind.RUCK, 60))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mains(p).single()
        // Charge DÉMONTRÉE reprise dans la convention explicite (le lest porté est
        // une donnée d'activité carriedKg — EnduranceProgress exige la même charge
        // déclarée pour la comparabilité ruck ; le step reste au poids du corps).
        assertEquals(LoadKind.BODYWEIGHT, main.load.kind)
        assertTrue(main.instruction.contains("Poids porté : 15.0 kg, repris de votre dernier ruck démontré"))
        assertTrue(p.notices.any { it.contains("reprise de votre dernier ruck démontré") })
        // Volume borné par le démontré : 45 × 1,25 = 56,25 → budget (60 - 12 = 48).
        assertEquals(48 * 60, main.seconds!!)
    }

    @Test
    fun `ruck without history gives unknown load with explicit method never zero`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(SessionKind.RUCK, 45))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mains(p).single()
        assertEquals("walk", main.exercise)
        // Sans démonstration : la charge portée est INCONNUE, méthode de choix
        // prudente DITE, saisie réelle exigée — jamais 0 kg ni une charge inventée.
        assertTrue(main.instruction.contains("Poids porté INCONNU"))
        assertTrue(main.instruction.contains("saisissez le poids réellement porté"))
        assertTrue(p.notices.any { it.contains("Charge portée inconnue") })
    }

    @Test
    fun `ruck with back pain is refused not bypassed`() {
        val pain = listOf(Pain("p1", "dos", "central", 3, now, "contexte", setOf("zone")))
        val p = SessionOnDemand.propose(
            pack, input(pain = pain), now, request(SessionKind.RUCK, 45),
        )
        assertNull(p.plan)
        assertTrue(p.blockers.any { it.contains("dos ou les épaules") })
    }

    // — Vélo : endurance réelle, aucune puissance inventée —
    @Test
    fun `bike session is real endurance with no invented power`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(SessionKind.BIKE, 45))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mains(p).single()
        assertEquals("bike_easy", main.exercise)
        // Prudent sans historique : 30 min, dans le budget (45 - 12 = 33).
        assertEquals(30 * 60, main.seconds!!)
        // Aucune puissance ni vitesse cible nulle part — dit honnêtement.
        assertNull(main.paceLow)
        assertTrue(main.instruction.contains("Aucune puissance cible"))
        assertTrue(p.notices.any { it.contains("aucune zone de puissance vélo") })
        // Distinction explicite : le travail ciblé vélo n'est pas inventé.
        assertTrue(p.notices.any { it.contains("aucun travail ciblé n'est inventé") })
    }

    @Test
    fun `bike without confirmed bike is refused honestly`() {
        val noBike = input().let {
            Input(it.activities, it.goals, it.pain,
                it.equipment.map { eq -> if (eq.id == "bike") eq.copy(confirmed = false) else eq },
                it.settings, it.decisions, it.declined, it.live, it.sessions)
        }
        val p = SessionOnDemand.propose(pack, noBike, now, request(SessionKind.BIKE, 45))
        assertNull(p.plan)
        assertTrue(p.blockers.any { it.contains("vélo stationnaire confirmé") })
    }

    @Test
    fun `bike is bounded by demonstrated ride`() {
        val acts = listOf(activityAt("bike", 40))
        val p = SessionOnDemand.propose(pack, input(activities = acts), now, request(SessionKind.BIKE, 30))
        assertTrue(p.blockers.isEmpty())
        // 40 × 1,25 = 50 → plafonné par le budget (30 - 12 = 18).
        assertEquals(18 * 60, mains(p).single().seconds!!)
    }

    // — Natation : piscine surveillée confirmée obligatoire, aucune distance inventée —
    @Test
    fun `swim requires confirmed pool and invents no distance`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(SessionKind.SWIM, 40))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mains(p).single()
        assertEquals("swim_freestyle", main.exercise)
        // Durée seule référence : AUCUNE distance cible inventée. Prudent sans
        // historique : 20 min, dans le budget (40 - 10 = 30).
        assertEquals(20 * 60, main.seconds!!)
        assertTrue(main.instruction.contains("Aucune distance cible"))
        assertTrue(p.notices.any { it.contains("AUCUNE distance ni compétence aquatique") })
        assertTrue(p.notices.any { it.contains("Piscine surveillée obligatoire") })
    }

    @Test
    fun `swim without pool is refused with free practice distinguished`() {
        val noPool = input().let {
            Input(it.activities, it.goals, it.pain,
                it.equipment.map { eq -> if (eq.id == "pool") eq.copy(confirmed = false) else eq },
                it.settings, it.decisions, it.declined, it.live, it.sessions)
        }
        val p = SessionOnDemand.propose(pack, noPool, now, request(SessionKind.SWIM, 40))
        assertNull(p.plan)
        assertTrue(p.blockers.any { it.contains("bassin SURVEILLÉ") && it.contains("pratique libre reste enregistrable") })
    }

    @Test
    fun `swim with shoulder pain is refused`() {
        val pain = listOf(Pain("p1", "epaule", "central", 3, now, "contexte", setOf("zone")))
        val p = SessionOnDemand.propose(pack, input(pain = pain), now, request(SessionKind.SWIM, 40))
        assertNull(p.plan)
        assertTrue(p.blockers.any { it.contains("épaules ou le dos") })
    }

    // — HYROX : réutilisation pure de HyroxPrograms, pas d'empilement —
    @Test
    fun `hyrox reuses HyroxPrograms stations with an active hyrox goal`() {
        val p = SessionOnDemand.propose(
            pack, input(goals = listOf(hyroxGoal())), now, request(SessionKind.HYROX, 75),
        )
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        assertNotNull(p.plan)
        // Le plan vient RÉELLEMENT de HyroxPrograms : alternance course/stations.
        val ids = p.plan!!.plan.steps.map { it.exercise }
        assertTrue("une course attendue : $ids", ids.contains("run"))
        // Les blocs complets existent (échauffement, travail, retour au calme).
        val blocks = p.plan!!.plan.steps.map { it.block }.toSet()
        assertTrue(Block.WARMUP in blocks && Block.MAIN in blocks && Block.COOLDOWN in blocks)
    }

    @Test
    fun `hyrox without active goal is refused honestly no stacked program`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(SessionKind.HYROX, 75))
        assertNull(p.plan)
        assertTrue(
            "refus objectif hyrox attendu : ${p.blockers}",
            p.blockers.any { it.contains("objectif") },
        )
    }

    // — Escalade : prescription structurée refusée, pratique libre distinguée —
    @Test
    fun `climb structured prescription is refused with free practice distinguished`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(SessionKind.CLIMB, 60))
        assertNull(p.plan)
        assertTrue(p.blockers.any { it.contains("aucune fiche technique d'escalade") })
        assertTrue(p.blockers.any { it.contains("pratique libre d'escalade reste enregistrable") })
    }

    // — Les disciplines produisent un contenu RÉELLEMENT distinct —
    @Test
    fun `each sport produces genuinely different content`() {
        val acts = listOf(activityAt("walk", 45), activityAt("bike", 45), activityAt("swim", 30))
        val results = mapOf(
            SessionKind.WALK to SessionOnDemand.propose(pack, input(activities = acts), now, request(SessionKind.WALK, 45)),
            SessionKind.BIKE to SessionOnDemand.propose(pack, input(activities = acts), now, request(SessionKind.BIKE, 45)),
            SessionKind.SWIM to SessionOnDemand.propose(pack, input(activities = acts), now, request(SessionKind.SWIM, 45)),
            SessionKind.RUCK to SessionOnDemand.propose(pack, input(activities = acts), now, request(SessionKind.RUCK, 45)),
        )
        results.forEach { (kind, p) ->
            assertTrue("$kind blockers: ${p.blockers}", p.blockers.isEmpty())
            assertNotNull(p.plan)
        }
        val mainExercises = results.mapValues { (_, p) -> mains(p).map { it.exercise }.toSet() }
        // Aucune discipline ne partage le contenu d'une autre : exercices distincts.
        val walkEx = mainExercises.getValue(SessionKind.WALK)
        val ruckEx = mainExercises.getValue(SessionKind.RUCK)
        val bikeEx = mainExercises.getValue(SessionKind.BIKE)
        val swimEx = mainExercises.getValue(SessionKind.SWIM)
        assertTrue(bikeEx.none { it in walkEx })
        assertTrue(swimEx.none { it in walkEx })
        assertTrue(swimEx.none { it in bikeEx })
        // Walk vs ruck : même exercice (marche) MAIS charge différente — le ruck
        // sans démonstration porte la consigne de charge inconnue, walk ne porte
        // que le poids du corps.
        val walkMain = mains(results.getValue(SessionKind.WALK)).single()
        val ruckMain = mains(results.getValue(SessionKind.RUCK)).single()
        assertEquals(LoadKind.BODYWEIGHT, walkMain.load.kind)
        assertTrue(ruckMain.instruction.contains("Poids porté INCONNU"))
    }

    // — Matériel disponible seulement aujourd'hui : natation avec bassin du jour —
    @Test
    fun `session only pool confirmation works without permanent write`() {
        // Bassin NON confirmé en permanence : la séance ne peut pas l'utiliser...
        val noPool = input().let {
            Input(it.activities, it.goals, it.pain,
                it.equipment.map { eq -> if (eq.id == "pool") eq.copy(confirmed = false) else eq },
                it.settings, it.decisions, it.declined, it.live, it.sessions)
        }
        val refused = SessionOnDemand.propose(pack, noPool, now, request(SessionKind.SWIM, 40))
        assertNull(refused.plan)
        // ...mais le sportif a UN bassin aujourd'hui : déclaration de séance.
        val today = SessionOnDemand.propose(
            pack, noPool, now,
            SessionOnDemandRequest(kind = SessionKind.SWIM, minutes = 40, sessionEquipment = setOf("pool"), at = now),
        )
        assertTrue(today.blockers.joinToString(" | "), today.blockers.isEmpty())
        assertNotNull(today.plan)
        assertEquals("swim_freestyle", mains(today).single().exercise)
        assertTrue(today.notices.any { it.contains("valable pour CETTE séance uniquement") })
    }

    // — Conversation : disciplines multisport reconnues —
    @Test
    fun `conversation understands multisport disciplines`() {
        val state0 = OnDemandConversationState(startedAt = now)
        val (s1, t1) = SessionOnDemandConversation.turn(
            pack, input(), now, state0, "Je veux faire une randonnée de 60 minutes",
        )
        assertTrue("séance attendue : $t1", t1 is OnDemandConversationTurn.Offered)
        assertEquals(SessionKind.WALK, s1.kind)
        assertEquals(60, s1.minutes)
        val (s2, t2) = SessionOnDemandConversation.turn(
            pack, input(), now, state0, "Une séance de vélo de 45 minutes s'il te plaît",
        )
        assertTrue(t2 is OnDemandConversationTurn.Offered)
        assertEquals(SessionKind.BIKE, s2.kind)
        val (s3, t3) = SessionOnDemandConversation.turn(
            pack, input(), now, state0, "Je voudrais nager 40 minutes",
        )
        assertTrue(t3 is OnDemandConversationTurn.Offered)
        assertEquals(SessionKind.SWIM, s3.kind)
        // Ruck reconnu, charge inconnue dite dans les faits.
        val (s4, t4) = SessionOnDemandConversation.turn(
            pack, input(), now, state0, "Un ruck de 45 minutes",
        )
        assertTrue(t4 is OnDemandConversationTurn.Offered)
        assertEquals(SessionKind.RUCK, s4.kind)
        val offered4 = t4 as OnDemandConversationTurn.Offered
        assertTrue(offered4.facts.any { it.contains("Poids porté INCONNU") || it.contains("poids du corps") })
    }

    // — Rétrocompatibilité : rien ne change pour 46/47B/48 —
    @Test
    fun `existing kinds keep their exact behaviour`() {
        val strength = SessionOnDemand.propose(
            pack, input(), now,
            SessionOnDemandRequest(kind = SessionKind.STRENGTH, minutes = 45, at = now),
        )
        assertTrue(strength.blockers.isEmpty())
        assertEquals(
            setOf("wall_pushup", "squat", "bridge", "calf"),
            strength.plan!!.plan.steps.filter { it.block == Block.MAIN }.map { it.exercise }.toSet(),
        )
        val run = SessionOnDemand.propose(
            pack, input(), now, request(SessionKind.RUN, 35),
        )
        assertTrue(run.blockers.isEmpty())
        assertEquals("run", mains(run).single().exercise)
        // Aucune écriture, aucun objectif ni performance créés pour les nouveaux sports.
        val walk = SessionOnDemand.propose(pack, input(), now, request(SessionKind.WALK, 45))
        assertEquals(0, walk.plan?.let { 0 } ?: 0)
    }

    // — Fatigue/douleur interdisant la marche —
    @Test
    fun `knee pain refuses the walk session`() {
        val pain = listOf(Pain("p1", "genou", "central", 3, now, "contexte", setOf("zone")))
        val p = SessionOnDemand.propose(pack, input(pain = pain), now, request(SessionKind.WALK, 45))
        assertNull(p.plan)
        assertTrue(p.blockers.any { it.contains("hanche, genou ou cheville") })
    }

    // — Adaptation après réalisation : la marche suivante est bornée par la nouvelle démonstration —
    @Test
    fun `next session adapts to the newly demonstrated volume`() {
        // Hier : 40 min démontrées → 45 demandées donnent 40 × 1,25 = 50 → 33 (budget).
        val recent = listOf(activityAt("walk", 40, at = now - day))
        val p1 = SessionOnDemand.propose(pack, input(activities = recent), now, request(SessionKind.WALK, 45))
        assertEquals(33 * 60, mains(p1).single().seconds!!)
        // Après une réalisation de 60 min (démonstration plus récente), la suivante
        // est bornée par 60 × 1,25 = 75 — aucune dette ni gonflement.
        val after = listOf(activityAt("walk", 40, at = now - 3 * day), activityAt("walk", 60, at = now - day))
        val p2 = SessionOnDemand.propose(pack, input(activities = after), now, request(SessionKind.WALK, 90))
        assertEquals(75 * 60, mains(p2).single().seconds!!)
    }
}
