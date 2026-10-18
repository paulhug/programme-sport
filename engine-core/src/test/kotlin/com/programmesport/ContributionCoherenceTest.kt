package com.programmesport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * SPORT 52 — COHÉRENCE DE LA CHARGE ET DE LA FATIGUE AVEC SPORT 50/51.
 *
 * Engine.contribution réutilise le verdict de durée active (unique système de
 * qualification) : la dose et la fatigue des activités sans séries sont fondées
 * sur la durée ADMISSIBLE — jamais sur un temps écoulé gonflé par les pauses.
 * Une activité REJECTED n'est pas une fatigue nulle certaine : réponse prudente
 * et explicite (RPE déclaré + temps écoulé documenté seulement), jamais la
 * pleine dose. La contribution des séries réalisées est préservée.
 */
class ContributionCoherenceTest {
    private val pack = ContentPack.load()
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L
    private val engine = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))

    private fun goal(id: String = "run", quality: String = "run") =
        Goal(id, id, quality, "run_5k_seconds", null, "s", 1.0, now + 60 * day, GoalStatus.ACTIVE, now, now)

    private fun input(activities: List<Activity>) = Input(
        activities, listOf(goal()), emptyList(), emptyList(),
        Settings(easyPace = 390, coachMaxMinutes = null), emptyList(), false, false, emptyList(),
    )

    private fun activity(
        sport: String = "run",
        elapsed: Long? = 3600,
        active: Long? = null,
        continuity: EffortContinuity = EffortContinuity.PAR_DEFAULT,
        rpe: Double? = 7.0,
        at: Long = now - 2 * day,
        sets: List<SetResult> = emptyList(),
    ) = Activity(
        "a-$sport-$elapsed-$active-$continuity-$at", sport, at, "UTC",
        duration = elapsed, rpe = rpe, sources = listOf(Source(Origin.MEASURED, "gps", "rec", at)),
        sets = sets, activeDuration = active, effortContinuity = continuity,
    )

    private fun stimulusOf(sport: String, a: Activity): Double =
        engine.contribution(a).stimulus.entries
            .filter { it.key in (pack.sports.first { s -> s.id == sport }.qualities.keys) }
            .sumOf { it.value }

    // — 1. Cas déterministe : 60 min écoulées, 20 de pauses, 40 mesurées —
    @Test
    fun `bike with pauses contributes measured effort only never elapsed time`() {
        val gappy = activity("bike", 3600, 2400, EffortContinuity.PAUSES_DECLARED)
        val honest = activity("bike", 2400, 2400, EffortContinuity.CONTINUOUS)
        // La sortie 60/20/40 contribue EXACTEMENT comme une vraie sortie de 40 min :
        val cGappy = engine.contribution(gappy)
        val cHonest = engine.contribution(honest)
        assertEquals(cHonest.stimulus.keys, cGappy.stimulus.keys)
        cHonest.stimulus.forEach { (q, v) -> assertEquals("qualité $q", v, cGappy.stimulus[q]!!, 1e-9) }
        cHonest.fatigue.forEach { (q, v) -> assertEquals("fatigue $q", v, cGappy.fatigue[q]!!, 1e-9) }
        // Et strictement MOINS qu'une vraie sortie de 60 min continues.
        val full = engine.contribution(activity("bike", 3600, 3600, EffortContinuity.CONTINUOUS))
        assertTrue(full.fatigue.values.sum() > cGappy.fatigue.values.sum())
    }

    // — 2. DATA_GAPS : pas la pleine dose, pas une fatigue nulle certaine —
    @Test
    fun `data gaps activity contributes prudently never fully nor certainly zero`() {
        val a = activity("run", 3600, null, EffortContinuity.DATA_GAPS, rpe = 7.0)
        val c = engine.contribution(a)
        val fullRun = engine.contribution(activity("run", 3600, 3600, EffortContinuity.CONTINUOUS, rpe = 7.0))
        // La contribution est STRICTEMENT inférieure à celle d'une course continue
        // démontrée de même temps écoulé : le temps non qualifiable ne compte pas.
        assertTrue(
            "la dose DATA_GAPS doit être inf\u00e9rieure \u00e0 la course continue",
            c.stimulus.values.sum() < fullRun.stimulus.values.sum(),
        )
        // MAIS pas une fatigue nulle certaine : le RPE déclaré témoigne d'un effort
        // ressenti réel — une petite contribution prudente subsiste.
        assertTrue(
            "une mesure insuffisante n'est pas une preuve d'absence d'effort",
            c.stimulus.values.sum() > 0.0,
        )
        assertTrue(c.stimulus.values.all { it <= 0.25 * 1.01 })
    }

    @Test
    fun `rejected activity without any duration contributes nothing`() {
        // Sans AUCUNE durée documentée : l'activité ne prouve ni temps ni effort —
        // dose nulle (l'invariant historique est préservé).
        val a = activity("run", null, null, EffortContinuity.DATA_GAPS, rpe = 7.0)
        assertTrue(engine.contribution(a).stimulus.values.all { it == 0.0 })
        assertTrue(engine.contribution(a).fatigue.values.all { it == 0.0 })
    }

    @Test
    fun `rejected activity without rpe contributes nothing even with elapsed time`() {
        // Temps écoulé documenté mais aucune mesure d'effort NI ressenti : rien de
        // fiable ne justifie une dose — zéro, sans inventer.
        val a = activity("run", 3600, null, EffortContinuity.DATA_GAPS, rpe = null)
        assertTrue(engine.contribution(a).stimulus.values.all { it == 0.0 })
    }

    // — 3. Rétrocompatibilité : historique PAR_DEFAULT inchangé —
    @Test
    fun `historical activity without new fields keeps its exact contribution`() {
        val a = activity("run", 3600, null, EffortContinuity.PAR_DEFAULT, rpe = 7.0)
        val c = engine.contribution(a)
        // Comportement historique : temps écoulé 60 min, RPE 7 → intensité 0,75,
        // dose = 1,0 × 0,75 = 0,75 ; qualité run (c=5) → 5/5 × 0,75 = 0,75.
        assertEquals(0.75, c.stimulus.getValue("run"), 1e-9)
        assertEquals(0.75, c.fatigue.getValue("run"), 1e-9)
    }

    // — 4. Séries : contribution démontrée préservée (aucun changement) —
    @Test
    fun `strength contribution proven by sets is preserved`() {
        val row = SetResult("s1", "step", "pushup", Block.MAIN, 1, now - 2 * day,
            Load(LoadKind.BODYWEIGHT), reps = 6, techniqueOk = true)
        val a = activity("strength", elapsed = null, at = now - 2 * day, sets = listOf(row))
        val c = engine.contribution(a)
        // La dose des séries alimente les qualités (push) comme toujours.
        assertTrue(c.stimulus.getValue("push") > 0.0)
        assertTrue(c.fatigue.getValue("push") > 0.0)
    }

    // — 5. Engine.replay : la fatigue reflète les efforts démontrés —
    @Test
    fun `replay fatigue reflects admissible effort not pause inflated time`() {
        // Deux historiques : l'un avec 60 min continues, l'autre 60 écoulées /
        // 20 de pauses / 40 mesurées. La fatigue cumulée du second est celle
        // d'une vraie sortie de 40 min — inférieure à celle du premier.
        fun fatigueAfter(a: Activity): Double {
            val states = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
                .replay(input(listOf(a)))
            return states.getValue("run").fatigue
        }
        val continuous = fatigueAfter(activity("run", 3600, 3600, EffortContinuity.CONTINUOUS, at = now - day))
        val withPauses = fatigueAfter(activity("run", 3600, 2400, EffortContinuity.PAUSES_DECLARED, at = now - day))
        val honest40 = fatigueAfter(activity("run", 2400, 2400, EffortContinuity.CONTINUOUS, at = now - day))
        assertEquals("60/20/40 fatigue comme une vraie 40 min", honest40, withPauses, 1e-9)
        assertTrue(continuous > withPauses)
    }

    @Test
    fun `data gaps activity does not inflate replay fatigue`() {
        fun fatigueAfter(a: Activity): Double =
            Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
                .replay(input(listOf(a))).getValue("run").fatigue
        val gappy = fatigueAfter(activity("run", 5400, null, EffortContinuity.DATA_GAPS, at = now - day))
        val honest = fatigueAfter(activity("run", 3600, 3600, EffortContinuity.CONTINUOUS, at = now - day))
        // Une sortie 90 min non qualifiable ne crée pas PLUS de fatigue qu'une
        // vraie course continue de 60 min démontrées.
        assertTrue(gappy < honest)
    }

    // — 6. Conséquences Coach : la décision d'espacement suit l'effort démontré —
    @Test
    fun `hard run spacing reflects demonstrated effort`() {
        // stepSafetyErrors sur une étape difficile vérifie l'espacement via les
        // états de qualité : la fatigue venant de replay, l'espacement suit
        // désormais l'effort réellement démontré (règle inchangée, données honnêtes).
        val recentHard = activity("run", 3600, 3600, EffortContinuity.CONTINUOUS, rpe = 8.0, at = now - 6 * 3600_000L)
        val states = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)).replay(input(listOf(recentHard)))
        assertTrue("la course continue d\u00e9montr\u00e9e marque l'effort difficile", states.getValue("run").hardAt != null)
        // Le même temps écoulé avec 20 min de pauses contribue moins de fatigue.
        val withPauses = activity("run", 3600, 2400, EffortContinuity.PAUSES_DECLARED, rpe = 8.0, at = now - 6 * 3600_000L)
        val states2 = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)).replay(input(listOf(withPauses)))
        assertTrue(states.getValue("run").fatigue > states2.getValue("run").fatigue)
    }

    // — 7. Doublons : la déduplication de replay reste par id —
    @Test
    fun `duplicate activities are still counted once`() {
        val a = activity("run", 3600, 3600, EffortContinuity.CONTINUOUS, at = now - day)
        val duplicate = a.copy(id = "other")
        // Deux activités IDENTIQUES (même contenu, ids différents) comptent deux fois —
        // la déduplication est par id ; deux fois la MÊME activité (même id) une fois.
        val states = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
            .replay(input(listOf(a, a.copy())))
        val single = Engine(pack, Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC))
            .replay(input(listOf(a)))
        assertEquals(single.getValue("run").fatigue, states.getValue("run").fatigue, 1e-9)
    }

    // — 8. Natation : sport reconnu, mêmes règles —
    @Test
    fun `swim contribution uses admissible duration`() {
        val swim = activity("swim", 2400, 1500, EffortContinuity.PAUSES_DECLARED)
        val c = engine.contribution(swim)
        val honest = engine.contribution(activity("swim", 1500, 1500, EffortContinuity.CONTINUOUS))
        c.stimulus.forEach { (q, v) -> assertEquals("qualité $q", honest.stimulus[q]!!, v, 1e-9) }
    }
}
