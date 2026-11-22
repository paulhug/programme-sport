package com.programmesport.experience.body

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.BodyLocation
import com.programmesport.Codec
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Origin
import com.programmesport.Pack
import com.programmesport.Pain
import com.programmesport.Plan
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.Step
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.cerveau.CoachingBrain
import com.programmesport.cerveau.CoachingJournal
import com.programmesport.cerveau.CoachingRule
import com.programmesport.cerveau.RegionalLoadModel
import com.programmesport.cerveau.SessionCandidate
import com.programmesport.cerveau.Verdict
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lot 5 — le cerveau de coaching sur la taxonomie anatomique et le catalogue réels. Journaux synthétiques. */
class AnatomyRegionAtlasTest {
    private val anatomy = AnatomyV2.default.exercises
    private val atlas = AnatomyRegionAtlas(anatomy)
    private val pack: Pack = Codec.json.decodeFromString(Pack.serializer(),
        requireNotNull(javaClass.getResourceAsStream("/base-fr.json")).use { it.readBytes().toString(Charsets.UTF_8) })
    private val zone = ZoneId.of("Europe/Paris")
    private val day = 86_400_000L
    private val now = 1_781_524_800_000L

    private fun session(id: String, at: Long, exercise: String, sets: Int, rpe: Double? = 8.0, state: ActivityState = ActivityState.COMPLETED) =
        Activity(id, "strength", at, zone.id, sources = listOf(Source(Origin.MANUAL, "fixture", id, at)), state = state,
            sets = (1..sets).map { SetResult("$id-$it", "st", exercise, Block.MAIN, it, at, Load(LoadKind.BODYWEIGHT), reps = 8, rpe = rpe) })
    private fun step(id: String, exercise: String, sets: Int, hard: Boolean = false) =
        Step(id, exercise, Block.MAIN, sets, reps = 8, rest = 90, rir = 1, instruction = "", purpose = "", hard = hard)

    @Test fun `chaque exercice du catalogue anatomique a une region principale connue de la taxonomie`() {
        assertTrue(atlas.regions.isNotEmpty())
        anatomy.exerciseIds.forEach { id ->
            val shares = atlas.shares(id)!!
            assertTrue(id, shares.values.any { it == 1.0 })
            assertTrue(id, shares.keys.all { it in atlas.regions } && atlas.touches(id)!!.all { it in atlas.regions })
            assertTrue(id, atlas.touches(id)!!.containsAll(shares.keys))
        }
        assertNull(atlas.shares("exercice_qui_n_existe_pas"))
    }

    @Test fun `tout le catalogue d exercices du pack est localise`() {
        val missing = pack.exercises.map { it.id }.filter { atlas.shares(it) == null }
        assertTrue("exercices du pack sans région : $missing", missing.isEmpty())
    }

    @Test fun `les zones de douleur declarees rejoignent la taxonomie, autre reste non localise`() {
        BodyLocation.zones.keys.filter { it != "other" }.forEach { z ->
            val regions = atlas.painRegions(z)
            assertNotNull(z, regions)
            assertTrue(z, regions!!.isNotEmpty() && regions.all { it in atlas.regions })
        }
        assertNull(atlas.painRegions("other"))
        assertNull(atlas.painRegions("zone inconnue"))
        assertEquals(setOf("region:knee"), atlas.painRegions("region:knee"))
        assertEquals(setOf("region:knee"), atlas.painRegions("genou"))
    }

    @Test fun `un genou douloureux retire l intensite d un squat sans aucune regle declaree`() {
        assertTrue(atlas.touches("squat")!!.contains("region:knee"))
        val journal = (2..80 step 3).map { session("a$it", now - it * day, "squat", 4) }
        val pain = Pain("d1", "genou", "gauche", 3, now - day, "fixture", emptySet())
        val candidate = SessionCandidate(Plan("p", "Jambes", "strength", listOf(step("s1", "squat", 4, hard = true), step("s2", "bench", 3, hard = true))))
        val calm = CoachingBrain.propose(pack, CoachingJournal(journal), atlas, listOf(candidate), now, zone)
        assertTrue(calm.decisions.single { it.stepId == "s1" }.reasons.none { it.rule.startsWith("pain") })
        val hurt = CoachingBrain.propose(pack, CoachingJournal(journal, listOf(pain)), atlas, listOf(candidate), now, zone)
        val squat = hurt.decisions.single { it.stepId == "s1" }
        assertTrue(squat.reasons.any { it.rule == CoachingRule.PAIN_REGION && it.region == "region:knee" })
        assertFalse(squat.adjusted!!.hard)
        assertTrue(squat.adjusted!!.rir!! >= 3)
        assertTrue(hurt.decisions.single { it.stepId == "s2" }.reasons.none { it.rule.startsWith("pain") })
    }

    @Test fun `la fiche de region dit la recuperation estimee seulement si le journal realise la porte`() {
        val region = atlas.shares("squat")!!.entries.first { it.value == 1.0 }.key
        val empty = SelfWorld(anatomy = anatomy, pack = pack, now = now, zone = zone)
        assertNull(RegionCoaching.state(empty, region))
        assertEquals("Jamais sollicitée dans le journal.", DigitalBody.story(empty, region)!!.exposureFr)

        val fresh = SelfWorld(activities = listOf(session("a", now - 3_600_000L, "squat", 6, rpe = 9.0)), anatomy = anatomy, pack = pack, now = now, zone = zone)
        val state = RegionCoaching.state(fresh, region)!!
        assertEquals("Récupération estimée : encore chargée (peu de séances)", RegionCoaching.lineFr(state))
        assertTrue(DigitalBody.story(fresh, region)!!.exposureFr.endsWith(" · Récupération estimée : encore chargée (peu de séances)"))

        val rested = fresh.copy(now = now + 6 * day)
        assertEquals("Récupération estimée : disponible (peu de séances)", RegionCoaching.lineFr(RegionCoaching.state(rested, region)!!))
        // Une séance prévue n'est pas un fait : elle ne dit rien de la récupération.
        val planned = SelfWorld(activities = listOf(session("a", now - 3_600_000L, "squat", 6, state = ActivityState.PLANNED)), anatomy = anatomy, pack = pack, now = now, zone = zone)
        assertNull(RegionCoaching.state(planned, region))
    }

    @Test fun `sur le catalogue reel - rampe bornee, determinisme, rien d ajoute`() {
        val ids = pack.exercises.map { it.id }.sorted()
        for (seed in 1L..80) {
            val r = Random(seed)
            val journal = (0 until r.nextInt(50)).map { session("a$it", now - (r.nextDouble() * 90 * day).toLong(), ids[r.nextInt(ids.size)], 1 + r.nextInt(6),
                if (r.nextBoolean()) 4.0 + r.nextInt(7) else null, if (r.nextInt(5) == 0) ActivityState.PARTIAL else ActivityState.COMPLETED) }
            val candidates = (0..r.nextInt(3)).map { c -> SessionCandidate(Plan("c$c", "Séance", "strength",
                (0..r.nextInt(5)).map { step("c$c-s$it", ids[r.nextInt(ids.size)], 1 + r.nextInt(7), r.nextInt(3) == 0) }), r.nextInt(7)) }
            val p = CoachingBrain.propose(pack, CoachingJournal(journal), atlas, candidates, now, zone)
            assertEquals("graine $seed", p, CoachingBrain.propose(pack, CoachingJournal(journal.shuffled(r)), atlas, candidates.shuffled(r), now, zone))
            val ledger = RegionalLoadModel.ledger(journal, atlas, now, zone)
            atlas.regions.forEach { region ->
                val cap = p.ramps.single { it.region == region }.cap
                p.sessions.map { it.candidate.dayOffset }.distinct().forEach { d ->
                    val proposed = p.sessions.filter { it.candidate.dayOffset <= d }.sumOf { s -> s.plan.steps.sumOf { st ->
                        (atlas.shares(st.exercise)?.get(region) ?: 0.0) * st.sets * RegionalLoadModel.nominalPhi(st.hard, ledger.habitualPhi) } }
                    val realized = ledger.windowDose(region, ledger.today.plusDays(d - 6L), ledger.today)
                    if (proposed > 1e-6) assertTrue("graine $seed $region J+$d", realized + proposed <= cap + 1e-6)
                }
            }
            p.sessions.forEach { s -> s.plan.steps.forEach { a -> val o = s.candidate.plan.steps.single { it.id == a.id }
                assertTrue("graine $seed", a.sets <= o.sets && (!a.hard || o.hard) && a.rir!! >= o.rir!!) } }
            assertTrue("graine $seed", p.decisions.all { it.verdict != Verdict.PROGRESSION_ADMISE || it.adjusted == it.original })
        }
    }
}
