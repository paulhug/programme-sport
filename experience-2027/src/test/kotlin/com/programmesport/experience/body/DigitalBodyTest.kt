package com.programmesport.experience.body

import com.programmesport.*
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.MuscleRole
import com.programmesport.experience.copilot.SelfWorld
import com.programmesport.experience.planning.PlanningFixture
import com.programmesport.experience.timeline.LifeTimeline
import com.programmesport.experience.timeline.Nature
import com.programmesport.experience.timeline.TimelineInput
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** Le Corps numérique : des couches de natures distinctes, le temps comme dimension, une région qui raconte son histoire. */
class DigitalBodyTest {
    private val zone = PlanningFixture.zone
    private val now = PlanningFixture.now
    private val today = LocalDate.of(2026, 10, 20)
    private fun at(s: String) = PlanningFixture.at(s)
    private val anatomy = AnatomyV2.default.exercises
    private val ex = anatomy.exerciseIds.sorted().first { anatomy[it]!!.muscles.containsValue(MuscleRole.PRIMARY) }
    private val muscle = anatomy[ex]!!.muscles.entries.first { it.value == MuscleRole.PRIMARY }.key
    private val region = anatomy.taxonomy.broadRegionOf(muscle).value

    private fun set(id: String, day: String, kg: Double?) = SetResult(id, "st", ex, Block.MAIN, 1, at(day),
        if (kg == null) Load(LoadKind.BODYWEIGHT) else Load(LoadKind.BAR_TOTAL, kg, tare = 20.0), reps = 8)
    private fun session(id: String, day: String, vararg sets: SetResult) = Session(id,
        Plan("p-$id", "Force bas du corps", "strength", listOf(Step("st", ex, Block.MAIN, 3, 8, rest = 90, instruction = "", purpose = ""))),
        at(day), null, actual = sets.toList(), finished = at(day) + 3_600_000)
    private fun world(sessions: List<Session> = emptyList(), pains: List<Pain> = emptyList(), goals: List<Goal> = emptyList(),
        plans: Map<String, Plan> = emptyMap(), future: List<com.programmesport.experience.timeline.TimelineEvent> = emptyList()) =
        SelfWorld(sessions = sessions, pains = pains, goals = goals, anatomy = anatomy, plans = plans, future = future, now = now, zone = zone)

    @Test fun theLoadLayerIsAnEstimateThatComparesWithThePreviousWindow() {
        val w = world(listOf(session("a", "2026-10-08T18:00", set("a1", "2026-10-08T18:10", 50.0)),
            session("b", "2026-10-18T18:00", set("b1", "2026-10-18T18:10", 55.0), set("b2", "2026-10-18T18:15", 55.0))))
        val week = BodyWindow.ending(BodySpan.WEEK, today, DigitalBody.firstDay(w))
        val s = DigitalBody.scene(w, BodyLayer.LOAD, week, compareAsked = true)
        assertEquals("Estimation", s.layer.natureFr)
        assertTrue(s.layer.honestyFr.contains("Pas une fatigue"))
        val r = s.readings.first { it.id == region }
        assertEquals(Change.UP, r.change)
        assertTrue(s.highlights.containsKey(muscle.value))
        // La semaine d'avant ne contient que la séance du 8 : on la traverse vers le passé.
        val before = DigitalBody.scene(w, BodyLayer.LOAD, week.previous()!!, compareAsked = false)
        assertTrue(before.readings.first { it.id == region }.value < r.value)
        assertNull("on ne dépasse pas aujourd'hui", week.next(today))
        assertEquals(week, week.previous()!!.next(today))
    }

    @Test fun declaredLoadsAreNotStrengthAndMobilityIsNeverInvented() {
        val w = world(listOf(session("a", "2026-09-25T18:00", set("a1", "2026-09-25T18:10", 50.0)),
            session("b", "2026-10-18T18:00", set("b1", "2026-10-18T18:10", 60.0))))
        val month = BodyWindow.ending(BodySpan.MONTH, today, DigitalBody.firstDay(w))
        val loads = DigitalBody.scene(w, BodyLayer.LOADS, BodyWindow(BodySpan.WEEK, today.plusDays(1), today.minusDays(6)), compareAsked = false)
        assertEquals("Déclaré", loads.layer.natureFr)
        assertTrue(loads.layer.honestyFr.contains("Pas une force mesurée"))
        assertTrue(loads.readings.any { it.id == region })
        val all = DigitalBody.scene(w, BodyLayer.LOADS, BodyWindow.ending(BodySpan.ALL, today, DigitalBody.firstDay(w)), compareAsked = true)
        assertTrue("sur « Tout », aucune comparaison", all.readings.all { it.change == null } && !all.compared)
        assertTrue(DigitalBody.scene(w, BodyLayer.LOAD, BodyWindow.ending(BodySpan.ALL, today, DigitalBody.firstDay(w)), true).readings.all { it.change == null })
        assertEquals(LocalDate.of(2026, 9, 25), all.window.from)
        val mobility = DigitalBody.scene(w, BodyLayer.MOBILITY, month, compareAsked = false)
        assertTrue(mobility.readings.isEmpty())
        assertTrue(mobility.emptyFr!!.contains("aucun test de mobilité"))
        // Au poids du corps, rien n'est estimé à la place d'une charge.
        val bw = world(listOf(session("c", "2026-10-18T18:00", set("c1", "2026-10-18T18:10", null))))
        assertTrue(DigitalBody.scene(bw, BodyLayer.LOADS, month, false).emptyFr!!.contains("Rien n'est estimé"))
    }

    @Test fun declaredPainsLandOnTheirRegionWithHumanRestrictions() {
        val p = Pain("p", muscle.value, "gauche", 4, at("2026-10-15T10:00"), "course", setOf("no_run", "no_impact"))
        val s = DigitalBody.scene(world(pains = listOf(p)), BodyLayer.PAIN, BodyWindow.ending(BodySpan.MONTH, today, null), false)
        val r = s.readings.single()
        assertEquals(region, r.id)
        assertEquals("active", r.valueFr)
        assertTrue(r.detailFr, r.detailFr.contains("sans course") && r.detailFr.contains("4/10"))
        val unknownZone = Pain("q", "zone inconnue", "gauche", 2, at("2026-10-15T10:00"), "course", emptySet())
        val s2 = DigitalBody.scene(world(pains = listOf(unknownZone)), BodyLayer.PAIN, BodyWindow.ending(BodySpan.MONTH, today, null), false)
        assertTrue(s2.readings.isEmpty()); assertTrue(s2.summaryFr.contains("sans zone reconnue"))
    }

    @Test fun aRegionTellsItsStoryFromTheJournalTheCatalogAndThePlanning() {
        val sessions = listOf(session("a", "2026-10-08T18:00", set("a1", "2026-10-08T18:10", 50.0)),
            session("b", "2026-10-18T18:00", set("b1", "2026-10-18T18:10", 55.0)))
        val goal = Goal("g", "Charge cible", null, "load", 80.0, "kg", 1.0, null, GoalStatus.ACTIVE, now, now,
            exerciseTarget = ExerciseGoalSpec(ex, GoalMeasure.values().first()))
        val plan = Plan("plan-footing", "Force demain", "strength", listOf(Step("s1", ex, Block.MAIN, 3, 8, rest = 90, instruction = "", purpose = "")))
        val events = LifeTimeline.events(TimelineInput(emptyList(), planning = PlanningFixture.input, nowAt = now, zone = zone))
        val story = DigitalBody.story(world(sessions, goals = listOf(goal), plans = mapOf("plan-footing" to plan), future = events), region)!!
        assertEquals(1, story.exercises.size)
        assertEquals(Change.UP, story.exercises.single().change)
        assertTrue(story.exercises.single().bestFr!!.contains("55"))
        assertEquals(listOf("b", "a"), story.sessions.map { it.id })
        assertTrue(story.exposureFr, story.exposureFr.startsWith("Dernière exposition : il y a 2 jours"))
        assertEquals(listOf("g" to "Charge cible"), story.goals)
        assertTrue("la séance proposée qui la sollicite", story.upcoming.any { it.planId == "plan-footing" })
        assertTrue(story.unknown.any { it.contains("pas une mesure de fatigue") })
        assertTrue(story.unknown.any { it.contains("mobilité de cette région n'est pas mesurée") })
        assertTrue(events.any { it.nature == Nature.PROPOSED })
        val empty = DigitalBody.story(world(), region)!!
        assertEquals("Jamais sollicitée dans le journal.", empty.exposureFr)
        assertTrue(empty.exercises.isEmpty())
        assertTrue(empty.catalogExercises.isNotEmpty())
    }
}
