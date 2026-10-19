package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MISSION 48 — SÉANCES DE COURSE À LA DEMANDE, TYPES RÉELS ET DURÉES ADAPTATIVES.
 *
 * Le moteur avait déjà les vrais types ([RunSessions]) mais la demande libre ne
 * produisait qu'une course facile. Démonstrations de valeur avec de VRAIS plans :
 * le type change RÉELLEMENT la prescription (allures chiffrées, structure,
 * durées) — pas seulement le titre.
 */
class RunSessionsOnDemandTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    private fun goal() =
        Goal("run", "run", "run", "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(activities: List<Activity> = emptyList(), pain: List<Pain> = emptyList()) = Input(
        activities, listOf(goal()), pain, pack.equipment.map { it.copy(confirmed = true) },
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun request(kind: RunSessionsOnDemand.Kind?, minutes: Int) =
        SessionOnDemandRequest(kind = SessionKind.RUN, minutes = minutes, at = now, runKind = kind)

    /** Référence VMA : Luc Léger validé — même construction que RunTrainingZonesTest. */
    private fun legerTest(at: Long = now - 3 * day): TestResult {
        val p = pack.tests.first { it.id == "leger_20m" }
        val s = ShuttleBenchmark.result(6, 9)
        return TestResult(
            "ll-$at", p.id, s.total.toDouble(), at, true, true, attempt = "ll-$at", context = "standardized",
            version = p.version, seconds = ShuttleBenchmark.legs[s.total - 1].endMs / 1000.0,
            distanceM = s.total * 20.0, lowerIsBetter = false,
            shuttle = s, audio = ShuttleBenchmark.VERSION,
            conditions = BenchmarkConditions("Gymnase", warmupDose = 2, sound = true, audioVersion = ShuttleBenchmark.VERSION),
        )
    }

    private fun runActivity(minutes: Long, at: Long = now - 2 * day) = Activity(
        "a-run-$minutes-$at", "run", at, "normal", duration = minutes * 60,
        sources = listOf(Source(Origin.MANUAL, "test", at = at)),
        sets = listOf(SetResult("run-effort", "run-main", "run", Block.MAIN, 1, at,
            Load(LoadKind.BODYWEIGHT), seconds = (minutes * 60).toInt(), techniqueOk = true)),
    )

    private fun mainStep(proposal: SessionOnDemandProposal) =
        proposal.plan!!.plan.steps.first { it.block == Block.MAIN }

    // 1. Course facile sans historique : proposition prudente, allures chiffrées.
    @Test
    fun `easy run without history is prudent and paced`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(null, 35))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mainStep(p)
        assertEquals("run", main.exercise)
        assertNotNull(main.paceLow)
        assertNotNull(main.paceHigh)
        // Volume prudent cp46, plafonné par le budget : 35 - 18 = 17 min réelles.
        assertEquals(17 * 60, main.seconds!!)
        // Échauffement couru et retour au calme chiffrés, toujours présents.
        val blocks = p.plan!!.plan.steps.map { it.block }.toSet()
        assertTrue(Block.WARMUP in blocks && Block.COOLDOWN in blocks)
        val jog = p.plan!!.plan.steps.first { it.exercise == "run" && it.block == Block.WARMUP }
        assertNotNull(jog.paceLow)
        val cool = p.plan!!.plan.steps.first { it.exercise == "run" && it.block == Block.COOLDOWN }
        assertNotNull(cool.paceLow)
    }

    // 2. Tempo et fractionné DISTINCTS avec référence valide.
    @Test
    fun `tempo and short intervals are genuinely different with a valid reference`() {
        val tests = listOf(legerTest())
        val tempo = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.TEMPO, 45), tests)
        val intervals = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.SHORT_INTERVALS, 45), tests)
        assertTrue(tempo.blockers.joinToString(" | "), tempo.blockers.isEmpty())
        assertTrue(intervals.blockers.joinToString(" | "), intervals.blockers.isEmpty())
        val tempoMain = mainStep(tempo)
        val intervalMain = mainStep(intervals)
        // Structure réellement différente : continu vs 8 × 45 s.
        assertEquals(1, tempoMain.sets)
        assertEquals(20 * 60, tempoMain.seconds!!)
        assertEquals(8, intervalMain.sets)
        assertEquals(45, intervalMain.seconds!!)
        assertEquals(75, intervalMain.rest)
        // Allures DISTINCTES : tempo en zone TEMPO, fractionné en zone VMA (plus rapide).
        assertTrue(
            "tempo plus lent que VMA attendu : ${tempoMain.paceLow} vs ${intervalMain.paceLow}",
            tempoMain.paceLow!! > intervalMain.paceLow!!,
        )
        // Les deux portent des allures chiffrées sourcées.
        assertTrue(tempo.notices.any { it.contains("Luc Léger") })
        assertTrue(intervals.notices.any { it.contains("Luc Léger") })
    }

    // 3. Fractionné sans référence : refus explicatif avec la voie de calibration.
    @Test
    fun `intervals without reference are refused with the real calibration path`() {
        val p = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.SHORT_INTERVALS, 40))
        assertNull(p.plan)
        assertTrue(
            "refus VMA attendu : ${p.blockers}",
            p.blockers.any { it.contains("test") && (it.contains("Léger") || it.contains("Cooper")) },
        )
        assertTrue(p.blockers.any { it.contains("Voie réellement disponible") })
        // Aucune boucle : la course facile reste explicitement mentionnée comme disponible.
        assertTrue(p.blockers.any { it.contains("course facile reste disponible") })
    }

    // 4. Sortie longue compatible avec le niveau démontré — pas de 70 min rigides.
    @Test
    fun `long run is bounded by demonstrated level and budget never rigidly 70`() {
        // Dernière sortie continue : 50 minutes démontrées, budget 60.
        val acts = listOf(runActivity(50))
        val p = SessionOnDemand.propose(pack, input(acts), now, request(RunSessionsOnDemand.Kind.LONG_RUN, 60))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mainStep(p)
        // 50 × 1,25 = 62,5 → plafonné par le budget (60 - 18 = 42 min).
        assertEquals(42 * 60, main.seconds!!)
        assertTrue(main.seconds!! < 70 * 60)
        // Bornage DIT avec les nombres réels.
        assertTrue(p.notices.any { it.contains("bornée par votre niveau démontré") })
        // Pas de VMA déduite : l'allure est la plage facile déclarée élargie.
        assertTrue(p.notices.any { it.contains("aucune VMA") })
        assertTrue(main.paceLow!! >= 390)
    }

    @Test fun `long run instruction states each pace once and keeps the declared seconds`() {
        val p = SessionOnDemand.propose(pack, input(listOf(runActivity(50))), now, request(RunSessionsOnDemand.Kind.LONG_RUN, 60))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mainStep(p)
        assertEquals(400, main.paceLow)
        assertEquals(440, main.paceHigh)
        assertEquals(42 * 60, main.seconds)
        assertEquals("6:40/km", RunningGoals.paceLabel(main.paceLow!!.toDouble()))
        assertEquals("7:20/km", RunningGoals.paceLabel(main.paceHigh!!.toDouble()))
        assertEquals(
            "Sortie longue en endurance fondamentale (6:40/km à 7:20/km) ; conversation possible ; ni accélération finale ni distance imposée.",
            main.instruction,
        )
        assertFalse(main.instruction.contains("/km/km"))
    }

    @Test
    fun `long run request shorter than habit gets the requested duration not 70 minutes`() {
        // Une demande de 35 min ne reçoit PAS 70 min : 35 - 18 = 17 min plafonnées
        // par le démontré (50 × 1,25 = 62,5) → 17 min réelles.
        val acts = listOf(runActivity(50))
        val p = SessionOnDemand.propose(pack, input(acts), now, request(RunSessionsOnDemand.Kind.LONG_RUN, 35))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mainStep(p)
        assertEquals(17 * 60, main.seconds!!)
        assertTrue(main.seconds!! < 35 * 60)
    }

    @Test
    fun `long run without sufficient history is refused with the real progression path`() {
        // Aucune sortie démontrée : refus explicatif, jamais une longue distance inventée.
        val none = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.LONG_RUN, 90))
        assertNull(none.plan)
        assertTrue(none.blockers.any { it.contains("Sortie longue") && it.contains("allongez") })
        // Sortie trop courte (20 min) : la base d'endurance manque.
        val short = SessionOnDemand.propose(
            pack, input(listOf(runActivity(20))), now, request(RunSessionsOnDemand.Kind.LONG_RUN, 90),
        )
        assertNull(short.plan)
        assertTrue(short.blockers.any { it.contains("base d'endurance") })
    }

    // 5. Changement de type en cours de conversation : le dernier choix prime.
    @Test
    fun `conversation keeps last explicit run kind and replaces stale proposal`() {
        val tests = listOf(legerTest())
        val state0 = OnDemandConversationState(startedAt = now)
        // « Je veux faire une séance de fractionné court de 40 minutes. »
        val (s1, t1) = SessionOnDemandConversation.turn(
            pack, input(), now, state0, "Je veux faire une séance de fractionné court de 40 minutes", tests = tests,
        )
        assertTrue("séance attendue : $t1", t1 is OnDemandConversationTurn.Offered)
        assertEquals(RunSessionsOnDemand.Kind.SHORT_INTERVALS, s1.runKind)
        val first = t1 as OnDemandConversationTurn.Offered
        assertEquals(8, mainStep(first.proposal).sets)
        // « Finalement, fais-moi une course facile de 35 minutes. » — remplace.
        val (s2, t2) = SessionOnDemandConversation.turn(
            pack, input(), now, s1, "Finalement, fais-moi une course facile de 35 minutes", tests = tests,
        )
        assertTrue(t2 is OnDemandConversationTurn.Offered)
        assertEquals(RunSessionsOnDemand.Kind.EASY, s2.runKind)
        assertEquals(35, s2.minutes)
        val second = t2 as OnDemandConversationTurn.Offered
        // La NOUVELLE proposition est une course facile, pas l'ancienne mémorisée.
        assertEquals("Course facile à la demande", second.proposal.plan!!.plan.name)
        assertEquals(1, mainStep(second.proposal).sets)
    }

    @Test
    fun `tempo preferred over footing changes the prescription not only the title`() {
        val tests = listOf(legerTest())
        val state0 = OnDemandConversationState(startedAt = now)
        val (s1, _) = SessionOnDemandConversation.turn(
            pack, input(), now, state0, "Un footing de 45 minutes", tests = tests,
        )
        assertEquals(RunSessionsOnDemand.Kind.EASY, s1.runKind)
        val (s2, t2) = SessionOnDemandConversation.turn(
            pack, input(), now, s1, "Je préfère une séance tempo plutôt qu'un footing", tests = tests,
        )
        assertEquals(RunSessionsOnDemand.Kind.TEMPO, s2.runKind)
        val offered = t2 as OnDemandConversationTurn.Offered
        val main = mainStep(offered.proposal)
        // Tempo réel : 20 min continues en zone TEMPO (0,72-0,82 de la VMA Léger).
        assertEquals(20 * 60, main.seconds!!)
        // Palier 6 entier = 11 km/h, pas 11 m/s. Le réglage facile déclaré
        // n’altère pas les zones dérivées du test : 3600 / (11 × fraction).
        assertEquals(399, main.paceLow)
        assertEquals(455, main.paceHigh)
    }

    // 6. Douleur interdisant la course : refus nommé.
    @Test
    fun `pain restricting run refuses the session with named reason`() {
        val pain = listOf(Pain("p1", "genou", "central", 3, now, "contexte", setOf("no_run")))
        val p = SessionOnDemand.propose(
            pack, input(pain = pain), now, request(RunSessionsOnDemand.Kind.TEMPO, 45), listOf(legerTest()),
        )
        assertNull(p.plan)
        assertTrue(p.blockers.any { it.contains("course ou les impacts") })
    }

    // 7. Aucune création implicite d'objectif ni de performance.
    @Test
    fun `typed run session writes nothing and creates no goal nor performance`() {
        val i = input()
        val before = i.goals.map { it.id }
        val p = SessionOnDemand.propose(
            pack, i, now, request(RunSessionsOnDemand.Kind.TEMPO, 45), listOf(legerTest()),
        )
        assertTrue(p.blockers.isEmpty())
        assertEquals(before, i.goals.map { it.id })
        assertEquals(0, i.activities.size)
        assertEquals(0, i.decisions.size)
        assertEquals(0, i.sessions.size)
        // La proposition ne prétend aucune performance réalisée.
        assertTrue(p.plan!!.reasons.none { it.endsWith("?") })
    }

    // 8. Seuil et VMA : types distincts, fenêtres sourcées distinctes.
    @Test
    fun `threshold and vma types use their sourced windows`() {
        val tests = listOf(legerTest())
        val threshold = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.THRESHOLD, 45), tests)
        val vma = SessionOnDemand.propose(pack, input(), now, request(RunSessionsOnDemand.Kind.VMA, 45), tests)
        assertTrue(threshold.blockers.isEmpty() && vma.blockers.isEmpty())
        val t = mainStep(threshold)
        val v = mainStep(vma)
        assertEquals(2, t.sets)
        assertEquals(10 * 60, t.seconds!!)
        assertEquals(6, v.sets)
        assertEquals(60, v.seconds!!)
        // La fenêtre VMA est plus rapide que la fenêtre seuil.
        assertTrue(v.paceLow!! < t.paceLow!!)
    }

    // 9. Sortie longue adaptée à la dernière sortie (formulation de la mission).
    @Test
    fun `long run adapted to last demonstrated run`() {
        val acts = listOf(runActivity(75))
        val p = SessionOnDemand.propose(pack, input(acts), now, request(RunSessionsOnDemand.Kind.LONG_RUN, 100))
        assertTrue(p.blockers.joinToString(" | "), p.blockers.isEmpty())
        val main = mainStep(p)
        // 75 × 1,25 = 93,75 → plafonné par le budget (100 - 18 = 82).
        assertEquals(82 * 60, main.seconds!!)
    }

    // 10. Rétrocompatibilité : null/EASY = course facile cp46 exacte.
    @Test
    fun `easy and null keep the exact cp46 run behaviour`() {
        val acts = listOf(runActivity(40))
        val nullKind = SessionOnDemand.propose(pack, input(acts), now, request(null, 45))
        val easy = SessionOnDemand.propose(pack, input(acts), now, request(RunSessionsOnDemand.Kind.EASY, 45))
        assertTrue(nullKind.blockers.isEmpty() && easy.blockers.isEmpty())
        assertEquals(
            nullKind.plan!!.plan.steps.map { it.id to it.seconds },
            easy.plan!!.plan.steps.map { it.id to it.seconds },
        )
        assertEquals("Course facile à la demande", easy.plan!!.plan.name)
    }
    @Test fun `aggregate duration partial workout and stale effort never demonstrate a continuous long run`() {
        val activity = runActivity(50)
        val invalid = listOf(activity.copy(sets = emptyList()), activity.copy(state = ActivityState.PARTIAL),
            activity.copy(reviewState = ReviewState.TO_REVIEW), runActivity(50, now - 40 * day),
            activity.copy(sets = (1..5).map { activity.sets.single().copy(id = "rep-$it", ordinal = it, seconds = 600) }))
        invalid.forEach { value ->
            val p = SessionOnDemand.propose(pack, input(listOf(value)), now, request(RunSessionsOnDemand.Kind.LONG_RUN, 90))
            assertNull("must not infer continuity from ${value.id}", p.plan)
            assertTrue(p.blockers.isNotEmpty())
        }
    }

}
