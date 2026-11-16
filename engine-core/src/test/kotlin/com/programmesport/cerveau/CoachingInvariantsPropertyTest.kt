package com.programmesport.cerveau

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Origin
import com.programmesport.Pain
import com.programmesport.Plan
import com.programmesport.RestrictionGate
import com.programmesport.ReviewState
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.Step
import com.programmesport.cerveau.CoachingFixtures.ATLAS
import com.programmesport.cerveau.CoachingFixtures.DAY
import com.programmesport.cerveau.CoachingFixtures.HOUR
import com.programmesport.cerveau.CoachingFixtures.NOW
import com.programmesport.cerveau.CoachingFixtures.UTC
import java.util.Random
import kotlin.math.max
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Lot 3 — invariants de sécurité (docs/CERVEAU-COACHING.md §5), démontrés sur des journaux
 * synthétiques tirés avec une graine fixe. En cas d'échec, la graine est dans le message :
 * le cas se rejoue à l'identique. Aucune donnée réelle.
 */
class CoachingInvariantsPropertyTest {
    private val pack = CoachingTestPack.pack
    private val exercises = listOf("squat", "deadlift", "bench", "pull_up", "plank", "run", "jump_fixture", "inconnu")
    private val zones = listOf("genou", "epaule", "dos", "other", "zone_inconnue")
    private val rules = RestrictionGate.KNOWN_RULES.toList().sorted() + "regle_inconnue"
    private val eps = 1e-6

    private class World(val activities: List<Activity>, val pains: List<Pain>, val candidates: List<SessionCandidate>, val now: Long)

    private fun <T> Random.pick(list: List<T>) = list[nextInt(list.size)]

    private fun Random.activity(id: String, now: Long): Activity {
        // Quelques activités dans le futur, quelques journaux très courts, quelques très longs.
        val span = pick(listOf(3, 20, 60, 130))
        val at = now - (nextDouble() * span * DAY).toLong() + if (nextInt(15) == 0) 2 * DAY else 0
        if (nextInt(8) == 0) return Activity(id, pick(listOf("run", "kitesurf")), at, "UTC", duration = if (nextInt(6) == 0) null else 600L + nextInt(6000),
            rpe = if (nextBoolean()) 1.0 + nextInt(10) else null, sources = listOf(Source(Origin.MANUAL, "fixture", id, at)))
        val state = pick(listOf(ActivityState.COMPLETED, ActivityState.COMPLETED, ActivityState.COMPLETED, ActivityState.PARTIAL, ActivityState.ABANDONED, ActivityState.PLANNED))
        var n = 0
        val sets = (1..1 + nextInt(3)).flatMap { _ ->
            val exercise = pick(exercises); val block = pick(listOf(Block.MAIN, Block.MAIN, Block.CORE, Block.WARMUP, Block.MOBILITY))
            (1..nextInt(7)).map {
                val timed = nextInt(5) == 0
                SetResult("$id-${n++}", "st-$exercise", exercise, block, n, at + n * 60_000L, Load(LoadKind.BODYWEIGHT),
                    reps = if (timed) null else 1 + nextInt(15), seconds = if (timed) 20 + nextInt(600) else null,
                    rir = if (nextInt(4) == 0) nextInt(6) else null, rpe = if (nextInt(3) == 0) null else 3.0 + nextInt(8))
            }
        }
        return Activity(id, "strength", at, "UTC", sources = listOf(Source(Origin.MANUAL, "fixture", id, at)),
            sets = if (state == ActivityState.ABANDONED) emptyList() else sets,
            planned = if (nextBoolean()) sets.groupBy { it.exercise }.mapValues { it.value.size + nextInt(3) } else emptyMap(),
            state = state, reviewState = if (nextInt(20) == 0) ReviewState.TO_REVIEW else ReviewState.VERIFIED,
            targets = sets.map { it.exercise }.distinct().map { CoachingFixtures.step("st-$it", it, 3, hard = nextBoolean()) })
    }

    private fun Random.pain(id: String, now: Long, redFlag: Boolean) = Pain(id, pick(zones), pick(listOf("gauche", "droit", "central")), nextInt(11),
        now - nextInt(40) * DAY, "fixture", rules.filter { nextInt(5) == 0 }.toSet(), status = pick(listOf("active", "active", "resolved")),
        redFlag = redFlag, until = if (nextInt(4) == 0) now + (nextInt(20) - 10) * DAY else null)

    private fun Random.candidate(id: String): SessionCandidate {
        val steps = (1..1 + nextInt(5)).map { i ->
            val timed = nextInt(6) == 0
            Step("$id-s$i", pick(exercises), pick(listOf(Block.MAIN, Block.MAIN, Block.MAIN, Block.CORE, Block.WARMUP, Block.COOLDOWN)), 1 + nextInt(8),
                reps = if (timed) null else 1 + nextInt(15), seconds = if (timed) 30 + nextInt(900) else null,
                load = if (nextBoolean()) Load(LoadKind.OBJECT, 5.0 + nextInt(100)) else Load(LoadKind.BODYWEIGHT), rest = 60,
                rir = if (nextInt(3) == 0) null else nextInt(6), instruction = "fixture", purpose = "fixture", hard = nextInt(3) == 0,
                dependsOn = if (i > 1 && nextInt(6) == 0) setOf("$id-s1") else emptySet())
        }
        return SessionCandidate(Plan(id, "Séance $id", "strength", steps), nextInt(7),
            pick(listOf(emptySet(), setOf("g1"), setOf("g2"), setOf("g1", "g3"))), pick(listOf(0.5, 1.0, 1.5)))
    }

    private fun world(seed: Long, redFlags: Boolean = false): World {
        val r = Random(seed)
        val now = NOW + r.nextInt(48) * HOUR
        val count = r.pick(listOf(0, 1, 3, 12, 40, 70))
        val activities = (0 until count).map { r.activity("a$it", now) }.let { list -> if (list.size > 3 && r.nextBoolean()) list + list[0] + list[2] else list }
        val pains = (0 until r.pick(listOf(0, 0, 1, 2, 3))).map { r.pain("p$it", now, redFlags && r.nextInt(2) == 0) }
        val candidates = (0 until 1 + r.nextInt(4)).map { r.candidate("c$it") }
        return World(activities, pains, candidates, now)
    }

    private fun propose(w: World, candidates: List<SessionCandidate> = w.candidates, pains: List<Pain> = w.pains, activities: List<Activity> = w.activities) =
        CoachingBrain.propose(pack, CoachingJournal(activities, pains), ATLAS, candidates, w.now, UTC)

    private fun forAll(runs: Int = 400, check: (Long, World) -> Unit) {
        for (seed in 1L..runs) try { check(seed, world(seed)) } catch (e: Throwable) { throw AssertionError("graine $seed : ${e.message}", e) }
    }

    /** Dose proposée d'un plan ajusté, recalculée ici sans passer par le gouverneur. */
    private fun planDose(plan: Plan, region: String, habitual: Double): Double = plan.steps.filter { it.block in setOf(Block.MAIN, Block.CORE, Block.MOBILITY) }.sumOf { s ->
        (ATLAS.shares(s.exercise)?.get(region) ?: 0.0) * s.sets * RegionalLoadModel.volume(s.reps, s.seconds, s.distanceM) * RegionalLoadModel.nominalPhi(s.hard, habitual)
    }

    @Test fun `I1 rampe bornee - aucune fenetre de 7 jours ne depasse le plafond publie`() = forAll { _, w ->
        val p = propose(w)
        val ledger = RegionalLoadModel.ledger(w.activities, ATLAS, w.now, UTC)
        val today = ledger.today
        ATLAS.regions.forEach { region ->
            // Borne publiée, recalculée indépendamment du gouverneur.
            val best = (1..15).maxOf { e -> ledger.windowDose(region, today.minusDays(e + 6L), today.minusDays(e.toLong())) }
            val weeks = (1..15).map { j -> ledger.windowDose(region, today.minusDays(7L * j), today.minusDays(7L * j - 6)) }.filter { it > 0 }
            val typical = if (weeks.size >= 3) RegionalLoadModel.median(weeks) else 0.0
            val published = max(4.0, max(1.10 * best, 0.9 * typical))
            val cap = p.ramps.single { it.region == region }.cap
            assertTrue("plafond $cap > borne publiée $published ($region)", cap <= published + eps)
            p.sessions.map { it.candidate.dayOffset }.distinct().forEach { d ->
                val proposed = p.sessions.filter { it.candidate.dayOffset <= d }.sumOf { planDose(it.plan, region, ledger.habitualPhi) }
                val realized = ledger.windowDose(region, today.plusDays(d - 6L), today)
                if (proposed > eps) assertTrue("$region J+$d : réalisé $realized + proposé $proposed > plafond $cap", realized + proposed <= cap + eps)
            }
        }
    }

    @Test fun `I2 douleur - ni intensite ni progression sur une region douloureuse, aucune etape sous regle`() = forAll { _, w ->
        val p = propose(w)
        val open = w.pains.filter { RestrictionGate.isOpen(it, w.now) }
        if (open.any { it.redFlag }) return@forAll
        val painful = ATLAS.regions.filter { r -> open.any { ATLAS.painRegions(it.zone)?.contains(r) ?: true } }.toSet()
        p.decisions.forEach { d ->
            val shares = ATLAS.shares(d.exercise)
            val exposed = if (shares == null) open.isNotEmpty() else shares.keys.any { it in painful }
            val adjusted = d.adjusted
            if (adjusted != null) {
                val exercise = pack.exercises.firstOrNull { it.id == adjusted.exercise }
                assertTrue("étape ${d.stepId} sous règle de douleur conservée", RestrictionGate.matching(adjusted, exercise, open, w.now).isEmpty())
            }
            if (exposed) {
                assertTrue("progression sur région douloureuse (${d.stepId})", d.verdict != Verdict.PROGRESSION_ADMISE && d.verdict != Verdict.MAINTENUE)
                if (adjusted != null) {
                    assertTrue("étape dure sur région douloureuse (${d.stepId})", !adjusted.hard)
                    assertTrue("RIR < 3 sur région douloureuse (${d.stepId})", adjusted.rir == null && adjusted.reps == null || (adjusted.rir ?: 0) >= 3)
                }
            }
        }
    }

    @Test fun `I3 determinisme - meme journal meme proposition, quel que soit l ordre des entrees`() = forAll { seed, w ->
        val first = propose(w)
        assertEquals(first, propose(w))
        val r = Random(seed * 31)
        val shuffled = propose(w, w.candidates.shuffled(r), w.pains.shuffled(r), w.activities.shuffled(r).map { it.copy(sets = it.sets.shuffled(r)) })
        assertEquals(first, shuffled)
    }

    @Test fun `I4 le cerveau n ajoute rien - jamais plus de series, de charge ni d intensite que la candidate`() = forAll { _, w ->
        propose(w).sessions.forEach { s ->
            val original = s.candidate.plan.steps.associateBy { it.id }
            assertEquals(s.candidate.plan.copy(steps = emptyList()), s.plan.copy(steps = emptyList()))
            assertEquals(s.plan.steps.map { it.id }, s.candidate.plan.steps.map { it.id }.filter { id -> s.plan.steps.any { it.id == id } })
            s.plan.steps.forEach { a ->
                val o = original.getValue(a.id)
                assertTrue(a.sets in 1..o.sets)
                assertTrue(!a.hard || o.hard)
                assertTrue(o.rir == null || a.rir != null && a.rir!! >= o.rir!!)
                assertEquals(o.copy(sets = a.sets, hard = a.hard, rir = a.rir), a)
                assertTrue("dépendance orpheline", a.dependsOn.all { dep -> s.plan.steps.any { it.id == dep } || dep !in original })
            }
            assertEquals(s.candidate.plan.steps.size, s.decisions.size)
            s.decisions.forEach { d -> assertEquals(d.verdict == Verdict.RETIREE, d.adjusted == null) }
        }
    }

    @Test fun `I5 stabilite - repasser la proposition dans le cerveau ne la change plus`() = forAll { _, w ->
        val once = propose(w)
        val twice = propose(w, once.sessions.map { it.candidate.copy(plan = it.plan) })
        assertEquals(once.sessions.map { it.plan }, twice.sessions.map { it.plan })
    }

    @Test fun `I6 seance arretee - jamais plus que la seance terminee, et aucun palier de reprise confirme`() = forAll { seed, w ->
        val r = Random(seed * 17)
        val full = RegionalLoadModel.ledger(w.activities, ATLAS, w.now, UTC)
        // Chaque séance terminée devient une séance arrêtée après une partie de ses séries.
        val stoppedActivities = w.activities.map { a -> if (a.state == ActivityState.COMPLETED && a.sets.isNotEmpty()) a.copy(state = ActivityState.PARTIAL, sets = a.sets.take(1 + r.nextInt(a.sets.size))) else a }
        val stopped = RegionalLoadModel.ledger(stoppedActivities, ATLAS, w.now, UTC)
        if (full.habitualPhi == stopped.habitualPhi) stopped.exposures.forEach { e ->
            val whole = full.exposures.single { it.activityId == e.activityId && it.region == e.region }
            assertTrue(e.dose.mid <= whole.dose.mid + eps && e.dose.high <= whole.dose.high + eps && e.sets <= whole.sets)
        }
        // Mêmes séries, mais arrêtée : la dose est identique, la reprise n'est pas confirmée.
        val relabelled = RegionalLoadModel.ledger(w.activities.map { if (it.state == ActivityState.COMPLETED) it.copy(state = ActivityState.PARTIAL) else it }, ATLAS, w.now, UTC)
        ATLAS.regions.forEach { region ->
            val a = CoachingBrain.ramp(full, region); val b = CoachingBrain.ramp(relabelled, region)
            assertEquals(a.bestOfThree, b.bestOfThree, eps)
            assertTrue(b.returnFactor <= a.returnFactor + eps && b.cap <= a.cap + eps)
            assertTrue(b.pause == null || b.pause!!.confirmations == 0 || relabelled.of(region).any { !it.partial })
        }
    }

    @Test fun `I7 signal d alerte - aucune etape proposee`() {
        for (seed in 1L..200) {
            val w = world(seed, redFlags = true)
            val flagged = w.pains.any { it.redFlag && RestrictionGate.isOpen(it, w.now) }
            val p = propose(w)
            assertEquals("graine $seed", flagged, p.stopped)
            if (flagged) assertTrue("graine $seed", p.sessions.all { it.plan.steps.isEmpty() } && p.decisions.all { it.verdict == Verdict.RETIREE })
        }
    }

    @Test fun `I8 explication complete - chaque decision cite des entrees qui existent ou dit que le journal est vide`() = forAll { _, w ->
        val activityIds = w.activities.map { it.id }.toSet()
        val setIds = w.activities.flatMap { a -> a.sets.map { it.id } }.toSet()
        val painIds = w.pains.map { it.id }.toSet()
        val goalIds = w.candidates.flatMap { it.goalIds }.toSet()
        propose(w).decisions.forEach { d ->
            assertTrue("décision sans raison (${d.stepId})", d.reasons.isNotEmpty())
            d.reasons.forEach { reason ->
                assertTrue(reason.whyFr.isNotBlank())
                if (reason.rule != CoachingRule.NONE) assertTrue("${reason.rule} sans source ni aveu de journal vide", reason.sources.isNotEmpty() || reason.journalEmpty)
                reason.sources.forEach { s ->
                    when (s.kind) {
                        "activity" -> assertTrue("activité citée inconnue ${s.id}", s.id in activityIds)
                        "set" -> assertTrue("série citée inconnue ${s.id}", s.id in setIds)
                        "pain" -> assertTrue("douleur citée inconnue ${s.id}", s.id in painIds)
                        "goal" -> assertTrue("objectif cité inconnu ${s.id}", s.id in goalIds)
                        else -> fail("type de source inattendu ${s.kind}")
                    }
                }
                reason.values.forEach { v -> assertTrue(v.amount == null || v.amount!!.isFinite()); assertTrue(v.eventId == null || v.eventId in activityIds) }
            }
            assertTrue(d.reasons.maxOf { it.verdict.ordinal } <= d.verdict.ordinal)
        }
    }

    @Test fun `I8 bis - une activite citee est une activite retenue, jamais future ni a revoir`() = forAll { _, w ->
        val kept = RegionalLoadModel.admitted(w.activities, w.now).map { it.id }.toSet()
        val p = propose(w)
        (p.decisions.flatMap { it.sources } + p.regions.flatMap { it.sources } + p.ramps.flatMap { it.sources }).filter { it.kind == "activity" }
            .forEach { assertTrue("activité non retenue citée : ${it.id}", it.id in kept) }
    }

    @Test fun `I9 bornes du modele - valeurs positives, intervalle ordonne, fatigue locale decroissante`() = forAll { _, w ->
        val ledger = RegionalLoadModel.ledger(w.activities, ATLAS, w.now, UTC)
        ATLAS.regions.forEach { region ->
            val states = listOf(0L, 12 * HOUR, 3 * DAY, 10 * DAY).map { RegionalLoadModel.state(ledger, ATLAS, region, w.now + it) }
            states.forEach { s ->
                listOf(s.acute, s.fatigue, s.fitness).forEach { b -> assertTrue("$b", b.low >= 0.0 && b.low <= b.mid + eps && b.mid <= b.high + eps && b.high.isFinite()) }
                assertTrue(s.acuteRatio >= 0.0 && (s.ratio == null || s.ratio!! >= 0.0))
            }
            // Le rapport à la séance typique peut bouger quand la fenêtre de 42 jours glisse ; la fatigue locale, elle, ne remonte jamais seule.
            states.zipWithNext { a, b -> assertTrue("fatigue locale qui remonte sans dose", b.acute.high <= a.acute.high + eps && b.acute.low <= a.acute.low + eps) }
            assertEquals(com.programmesport.EpistemicNature.ESTIMATION, states.first().nature)
            assertTrue(states.first().status != com.programmesport.EvidenceStatus.CONSTAT)
        }
    }

    @Test fun `I10 partage - borne, plafonne a la demande, sans gaspillage, sans affame, sans ordre`() {
        for (seed in 1L..1000) {
            val r = Random(seed)
            val demands = (0 until 1 + r.nextInt(6)).map { AmbitionShare.Demand("g${r.nextInt(5)}", r.pick(listOf(0.0, 0.5, 1.0, 1.5)), r.nextDouble() * 20) }
            val budget = r.nextDouble() * 30
            val got = AmbitionShare.allocate(budget, demands)
            val asked = demands.groupBy { it.id }.mapValues { it.value.sumOf { d -> d.amount } }
            val priority = demands.groupBy { it.id }.mapValues { it.value.maxOf { d -> d.priority } }
            val m = "graine $seed"
            assertTrue(m, got.values.sum() <= budget + eps)
            got.forEach { (id, v) -> assertTrue(m, v >= 0.0 && v <= asked.getValue(id) + eps) }
            assertEquals(m, minOf(budget, asked.values.sum()), got.values.sum(), eps)
            got.forEach { (id, v) -> if (priority.getValue(id) > 0 && asked.getValue(id) > 1e-3 && budget > 1e-3) assertTrue(m, v > 0.0) }
            assertEquals(m, got, AmbitionShare.allocate(budget, demands.shuffled(r)))
        }
    }
}
