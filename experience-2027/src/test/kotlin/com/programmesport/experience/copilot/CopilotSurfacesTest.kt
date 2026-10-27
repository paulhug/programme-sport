package com.programmesport.experience.copilot

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.planning.PlanningFixture
import com.programmesport.experience.timeline.LifeTimeline
import com.programmesport.experience.timeline.TimelineInput
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/**
 * P1/P2 — chaque objet se questionne avec ses propres questions ; chaque réponse est une carte du moteur, ou un « je ne
 * sais pas » explicite ; le brief distingue ses natures et se tait quand rien ne mérite d'interrompre.
 */
class CopilotSurfacesTest {
    private val zone = PlanningFixture.zone
    private val now = PlanningFixture.now
    private fun at(s: String) = PlanningFixture.at(s)
    private val anatomy = AnatomyV2.default.exercises
    /** Un exercice réel du catalogue anatomique, avec son muscle principal. */
    private val squat = anatomy.exerciseIds.sorted().first { id -> anatomy[id]!!.muscles.containsValue(MuscleRole.PRIMARY) }
    private val primary = anatomy[squat]!!.muscles.entries.first { it.value == MuscleRole.PRIMARY }.key.value
    private val other = anatomy.exerciseIds.sorted().first { id -> id != squat && anatomy[id]!!.muscles[com.programmesport.anatomy.StructureId(primary)] != null }

    private fun set(id: String, ex: String, at: Long, kg: Double?, reps: Int = 8, ord: Int = 1) =
        SetResult(id, "st-$ex", ex, Block.MAIN, ord, at, if (kg == null) Load(LoadKind.BODYWEIGHT) else Load(LoadKind.BAR_TOTAL, kg), reps = reps)
    private fun session(id: String, day: String, vararg sets: SetResult) =
        Session(id, Plan("plan-force", "Force bas du corps", "strength", listOf(Step("st", squat, Block.MAIN, 3, 8, rest = 120, instruction = "", purpose = ""))),
            at(day), null, actual = sets.toList(), finished = at(day) + 3_600_000)
    private fun act(id: String, sport: String, at: Long, dur: Long? = 2400, dist: Double? = null, review: ReviewState = ReviewState.VERIFIED) =
        Activity(id, sport, at, zone.id, dur, dist, sources = listOf(Source(Origin.IMPORTED, "Samsung Health", at = at)), reviewState = review)
    private fun world(vararg mods: (SelfWorld) -> SelfWorld): SelfWorld =
        mods.fold(SelfWorld(now = now, zone = zone, anatomy = anatomy)) { w, m -> m(w) }

    @Test fun aMuscleIsAskedAboutWhatLitItAndNeverClaimsFatigue() {
        val s1 = session("s1", "2026-10-18T18:00", set("a", squat, at("2026-10-18T18:10"), 60.0), set("b", squat, at("2026-10-18T18:15"), 60.0),
            set("c", other, at("2026-10-18T18:30"), 20.0))
        val scene = AskComposer.scene(SelfNode.Muscle(primary), world({ it.copy(sessions = listOf(s1)) }))
        assertEquals("Muscle", scene.natureFr)
        assertEquals(listOf(AskKind.QUESTION, AskKind.EXPLAIN, AskKind.ACTION), scene.intents.map { it.kind })
        assertEquals("Pourquoi est-il allumé ?", scene.intents[0].labelFr)
        val why = scene.intents[0].card as LiveCard.Comparison
        assertEquals(2, why.rows.size)
        assertTrue(why.refs.all { it is SelfNode.Exercise })
        assertTrue(scene.unknown.single().contains("pas une mesure de fatigue"))
        assertTrue((scene.intents[2].card as LiveCard.Prepared).action is AskAction.NotePain)
        // Au repos : la question change, la carte dit qu'aucune série ne le sollicite.
        val rest = AskComposer.scene(SelfNode.Muscle(primary), world())
        assertEquals("Pourquoi est-il éteint ?", rest.intents[0].labelFr)
        assertTrue(rest.intents[0].card is LiveCard.Unknown)
    }

    @Test fun aGoalChangesItsQuestionsWithItsSituationAndPainRestrictionIsShownNotJudged() {
        val late = Goal("g", "Semi en 1 h 50", "endurance", "half_time", 6600.0, "s", 1.0, at("2026-10-10T09:00"), GoalStatus.ACTIVE, now, now)
        val pain = Pain("p", "genou", "gauche", 4, at("2026-10-15T10:00"), "course", setOf("no_run"))
        val scene = AskComposer.scene(SelfNode.Goal("g"), world({ it.copy(goals = listOf(late), pains = listOf(pain)) }))
        assertTrue(scene.situationFr!!.startsWith("Échéance dépassée de 10 jours"))
        assertEquals("Pourquoi suis-je en retard ?", scene.intents[0].labelFr)
        assertTrue("sans test, l'écart n'est pas inventé", scene.intents[0].card is LiveCard.Unknown)
        assertEquals("Ma douleur est-elle compatible ?", scene.intents[1].labelFr)
        val restriction = scene.intents[1].card as LiveCard.Figures
        assertEquals("sans course", restriction.items.single().labelFr)
        assertTrue(restriction.noteFr!!.contains("ne juge pas"))
        assertEquals("Décider : prolonger, terminer ou mettre en pause", scene.intents[2].labelFr)
        assertEquals(CopilotContext("goal", "g"), scene.context)
        // Proche et mesuré : la question devient « Suis-je prêt », la carte une évolution réelle.
        val close = late.copy(deadline = at("2026-10-29T09:00"), metric = "cooper_720")
        val tests = listOf(TestResult("t1", "cooper_720", 2400.0, at("2026-09-01T10:00"), true, true), TestResult("t2", "cooper_720", 2550.0, at("2026-10-01T10:00"), true, true))
        val ready = AskComposer.scene(SelfNode.Goal("g"), world({ it.copy(goals = listOf(close), tests = tests) }))
        assertEquals("Suis-je prêt pour l'échéance ?", ready.intents[0].labelFr)
        assertEquals(2, (ready.intents[0].card as LiveCard.Trend).points.size)
    }

    @Test fun aFinishedSessionComparesWithTheSameSessionAndExplainsWhatItWorked() {
        val first = session("s1", "2026-10-11T18:00", set("a", squat, at("2026-10-11T18:10"), 50.0))
        val second = session("s2", "2026-10-18T18:00", set("b", squat, at("2026-10-18T18:10"), 55.0), set("c", squat, at("2026-10-18T18:15"), 55.0, ord = 2))
        val w = world({ it.copy(sessions = listOf(first, second)) })
        val scene = AskComposer.scene(SelfNode.Session("s2"), w)
        val cmp = scene.intents[0].card as LiveCard.Comparison
        assertEquals(listOf("1", "2"), cmp.rows.map { it.valueFr })
        assertTrue(cmp.rows.last().current)
        assertTrue(cmp.noteFr!!.contains("poids du corps exclu"))
        assertTrue(scene.intents[1].card is LiveCard.Body)
        assertEquals(AskAction.PreviewPlan("plan-force"), (scene.intents[2].card as LiveCard.Prepared).action)
        assertEquals(CopilotContext("activity", "s2"), scene.context)
        assertTrue(AskComposer.scene(SelfNode.Session("s1"), w).intents[0].card is LiveCard.Unknown)
        // Une série se compare à la meilleure antérieure ; au poids du corps, rien à comparer.
        val rec = AskComposer.scene(SelfNode.SetRecord("s2", "b"), w).intents[0].card as LiveCard.Comparison
        assertEquals("Plus lourd que tout ce qui précède", rec.titleFr)
        val bw = session("s3", "2026-10-19T18:00", set("d", squat, at("2026-10-19T18:10"), null))
        assertTrue(AskComposer.scene(SelfNode.SetRecord("s3", "d"), w.copy(sessions = w.sessions + bw)).intents[0].card is LiveCard.Unknown)
    }

    @Test fun anImportToReviewSaysWhatIsUnknownAndOffersToVerify() {
        val a = act("x", "run", at("2026-10-19T08:00"), null, 8000.0, ReviewState.TO_REVIEW)
        val b = act("y", "run", at("2026-10-12T08:00"), 2700, 9000.0)
        val scene = AskComposer.scene(SelfNode.Activity("x"), world({ it.copy(activities = listOf(a, b)) }))
        assertTrue(scene.unknown.any { it.contains("jamais comptée comme zéro") })
        assertTrue(scene.unknown.any { it.contains("Import non vérifié") })
        assertEquals(2, (scene.intents[0].card as LiveCard.Comparison).rows.size)
        assertEquals("Vérifier l'import", scene.intents[2].labelFr)
        val src = scene.intents[1].card as LiveCard.Figures
        assertEquals("Importé", src.items.first().valueFr)
    }

    @Test fun aHealthMetricWithoutConsentReadsNothingAndSaysSo() {
        val obs = Observation("o", "resting_hr", 52.0, "bpm", at("2026-10-19T07:00"), zone.id, Source(Origin.MEASURED, "Montre", at = now))
        val refused = AskComposer.scene(SelfNode.HealthMetric("resting_hr", "FC de repos"), world({ it.copy(observations = listOf(obs, obs.copy(id = "o2", value = 50.0))) }))
        assertTrue(refused.known.isEmpty())
        val card = refused.intents.single().card as LiveCard.Unknown
        assertEquals(AskAction.OpenHealthSettings, card.remedy)
        assertNull(refused.context)
        val allowed = AskComposer.scene(SelfNode.HealthMetric("resting_hr", "FC de repos"),
            world({ it.copy(healthAllowed = true, observations = listOf(obs.copy(at = at("2026-10-12T07:00")), obs.copy(id = "o2", value = 50.0))) }))
        assertEquals(2, (allowed.intents.single().card as LiveCard.Trend).points.size)
    }

    @Test fun aRouteDifficultyComesFromItsDeclaredReliefOnly() {
        val flat = RunningRoute("r", "Boucle des quais", GeoPoint(48.85, 2.35), listOf(GeoPoint(48.85, 2.35), GeoPoint(48.86, 2.36)), 8000.0, 8000.0, 2700,
            ascentM = null, mode = RunMode.values().first(), computedAt = now)
        val s = AskComposer.scene(SelfNode.Route("r"), world({ it.copy(routes = listOf(flat)) }))
        assertEquals("Relief non renseigné", s.situationFr)
        assertTrue(s.intents[0].card is LiveCard.Unknown)
        val hill = flat.copy(ascentM = 420.0, elevationProfile = listOf(GeoPoint(45.0, 6.0, 1000.0), GeoPoint(45.01, 6.0, 1300.0), GeoPoint(45.02, 6.0, 1420.0)))
        val h = AskComposer.scene(SelfNode.Route("r"), world({ it.copy(routes = listOf(hill)) }))
        assertTrue(h.situationFr!!.startsWith("Itinéraire exigeant"))
        assertEquals(3, (h.intents[1].card as LiveCard.Profile).elevations.size)
    }

    @Test fun theBriefRanksDecisionsFirstSaysWhyAndStaysQuietWhenNothingIsNew() {
        // Personne sans données : brief calme, et il le dit.
        val empty = MorningBrief.compose(world())
        assertTrue(empty.quiet)
        assertTrue(empty.leadFr.startsWith("Ton journal est vide"))
        assertEquals(OrbMood.QUIET, OrbIntents.of(null, empty, false).mood)
        // Un journal tranquille (dernière séance il y a 3 jours, rien de prévu) : calme aussi.
        val calm = MorningBrief.compose(world({ it.copy(activities = listOf(act("a", "run", at("2026-10-17T08:00")))) }))
        assertTrue(calm.quiet); assertEquals("Rien de nouveau ne mérite de t'interrompre ce matin.", calm.leadFr)
        // Un import à vérifier, une sortie d'hier, le planning du jour, une échéance proche.
        val events = LifeTimeline.events(TimelineInput(emptyList(), planning = PlanningFixture.input, nowAt = now, zone = zone))
        val goal = Goal("g", "10 km en 50 min", null, "cooper_720", 3000.0, "s", 1.0, at("2026-11-02T09:00"), GoalStatus.ACTIVE, now, now)
        val full = MorningBrief.compose(world({ it.copy(activities = listOf(act("y", "run", at("2026-10-19T18:00"), 3000, 8000.0),
            act("x", "swim", at("2026-10-18T08:00"), null, review = ReviewState.TO_REVIEW)), goals = listOf(goal), future = events) }))
        assertFalse(full.quiet)
        assertEquals(BriefNature.DECISION, full.items.first().nature)
        assertTrue(full.items.all { it.why.isNotEmpty() })
        assertEquals(listOf(BriefNature.DECISION, BriefNature.HAPPENED, BriefNature.PLANNED), full.items.map { it.nature })
        assertTrue("le reste est compté, pas caché", full.moreCount >= 1)
        // L'orbe : la décision l'emporte sur la proposition ; une séance en cours l'emporte sur tout ; la génération ne change pas le geste.
        val orb = OrbIntents.of(null, full, false)
        assertEquals(OrbMood.DECISION, orb.mood)
        assertEquals(OrbTap.Resume, OrbIntents.of("Force · 3/12", full, true).tap)
        assertEquals(orb.tap, OrbIntents.of(null, full, true).tap)
        assertEquals(OrbMood.GENERATING, OrbIntents.of(null, full, true).mood)
        assertEquals(OrbTap.StartToday, OrbIntents.of(null, null, false).tap)
    }

    @Test fun aLongGapIsAFactSaidWithoutReproachAndAPainRestrictionShowsInWhy() {
        val gap = MorningBrief.compose(world({ it.copy(activities = listOf(act("a", "run", at("2026-10-02T08:00")))) }))
        assertEquals("Dernière activité il y a 18 jours", gap.items.single().titleFr)
        val events = LifeTimeline.events(TimelineInput(emptyList(), planning = PlanningFixture.input.copy(
            proposals = listOf(PlanningFixture.run.copy(slot = PlanningFixture.run.slot.copy(startAt = at("2026-10-20T17:00"), dayAt = PlanningFixture.day(LocalDate.of(2026, 10, 20)))))),
            nowAt = now, zone = zone))
        val pain = Pain("p", "genou", "gauche", 3, at("2026-10-15T10:00"), "course", setOf("no_run"), reviewAt = at("2026-10-19T09:00"))
        val b = MorningBrief.compose(world({ it.copy(pains = listOf(pain), future = events) }))
        val decision = b.items.first { it.nature == BriefNature.DECISION }
        assertTrue(decision.titleFr.contains("genou"))
        assertTrue(decision.why.any { it.textFr.startsWith("Aujourd'hui") })
        val possible = b.items.firstOrNull { it.nature == BriefNature.POSSIBLE }
        if (possible != null) assertTrue(possible.why.any { it.textFr.contains("Douleur active") })
    }
}
