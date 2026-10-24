package com.programmesport.experience.progress

import com.programmesport.Activity
import com.programmesport.ActivityState
import com.programmesport.Block
import com.programmesport.Load
import com.programmesport.LoadKind
import com.programmesport.Origin
import com.programmesport.SetResult
import com.programmesport.Source
import com.programmesport.TestResult
import com.programmesport.experience.training.TrainingDemo
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressUniverseTest {
    private val day = 86_400_000L
    private val now = TrainingDemo.START
    private val zone = TrainingDemo.zone
    private fun run(id: String, daysAgo: Int, km: Double, seconds: Long, context: String = "normal") =
        Activity(id, "run", now - daysAgo * day, "Europe/Paris", duration = seconds, distanceM = km * 1000,
            sources = listOf(Source(Origin.MANUAL, "Démonstration", at = now)), context = context)
    private fun bench(id: String, daysAgo: Int, reps: List<Int>, kg: Double, context: String = "normal", technique: Boolean = true): Activity {
        val at = now - daysAgo * day
        val load = Load(LoadKind.BAR_TOTAL, kg, "bar20", 20.0)
        return Activity(id, "strength", at, "Europe/Paris", sources = listOf(Source(Origin.MANUAL, "Démonstration", at = at)),
            sets = reps.mapIndexed { i, r -> SetResult("$id-$i", "m1", "bench", Block.MAIN, i + 1, at + i, load, reps = r, techniqueOk = technique, context = context) })
    }
    private fun inputs(activities: List<Activity>, tests: List<TestResult> = emptyList(), period: ProgressPeriod = ProgressPeriod.MONTHS3) =
        ProgressInputs(activities, tests, TrainingDemo.pack.tests, emptyList(), emptyMap(), TrainingDemo.exercises, period, Instant.ofEpochMilli(now), zone)

    @Test fun theHomeSaysWhatWasDoneAndComparesOnlyWhatIsComparable() {
        val activities = listOf(run("r1", 40, 5.0, 1650), run("r2", 20, 10.0, 3480), run("r3", 2, 5.0, 1560),
            bench("b1", 30, listOf(8, 8, 7), 60.0), bench("b2", 10, listOf(9, 8, 8), 60.0), bench("b3", 3, listOf(10, 9), 60.0, context = "light"))
        val home = ProgressUniverse.home(inputs(activities, listOf(TestResult("t1", "pullup_max", 7.0, now - 50 * day, true, true),
            TestResult("t2", "pullup_max", 9.0, now - 5 * day, true, true))))
        assertEquals("6 activités réalisées", home.facts.activitiesFr)
        assertEquals(6, home.facts.activeDays)
        // Journal vide : zéro jour actif, dit par une phrase dans l'écran (jamais « aucun » en chiffre).
        val none = ProgressUniverse.home(inputs(emptyList()))
        assertTrue(none.facts.empty); assertEquals(0, none.facts.activeDays)
        val partial = bench("partial", 1, listOf(6), 60.0).copy(state = ActivityState.PARTIAL)
        val abandoned = run("left", 1, 3.0, 900).copy(state = ActivityState.ABANDONED, sets = emptyList())
        val mixed = ProgressUniverse.home(inputs(activities + partial + abandoned))
        assertEquals("6 activités réalisées · 1 partielle", mixed.facts.activitiesFr)
        assertEquals(listOf("Course", "Force et exercices", "Tests"), home.groups.map { it.titleFr })
        val runLine = home.groups[0].lines.single()
        assertEquals("5 km à 5:12 /km", runLine.latestFr)
        // La course de 10 km n'est pas comparée à un 5 km : seule la meilleure allure sur 5 km ±5 % compte.
        assertEquals("Meilleure allure sur cette distance (±5 %)", runLine.compareFr)
        val benchLine = home.groups[1].lines.single()
        assertEquals("Développé couché à la barre · 60 kg au total, barre comprise", benchLine.titleFr)
        assertEquals("Meilleure série : 10 rép.", benchLine.latestFr)
        assertEquals("Dernière séance non comparable (contexte modifié ou technique non confirmée)", benchLine.compareFr)
        val test = home.groups[2].lines.single()
        assertEquals("9 répétitions", test.latestFr)
        assertTrue(test.compareFr!!.startsWith("Précédent : 7 répétitions"))
    }

    @Test fun chartsLinkOnlyComparablePointsAndDrawGapsInsteadOfLines() {
        val activities = listOf(run("r1", 120, 5.0, 1700), run("r2", 20, 5.0, 1620), run("r3", 12, 10.0, 3400), run("r4", 2, 5.0, 1560))
        val detail = ProgressUniverse.runDetail(inputs(activities))
        val chart = assertNotNull(detail.chart).let { detail.chart!! }
        assertEquals(4, chart.points.size)
        // r3 (10 km) est creux ; r1 → r2 traverse 100 jours sans mesure : lacune, pas de ligne.
        assertFalse(chart.points.first { it.point.id == "r3" }.point.comparable)
        assertEquals(1, chart.gaps.size)
        assertEquals("100 jours sans mesure", chart.gaps.single().labelFr)
        val segments = chart.points.map { it.segment }
        assertTrue("r1 isolé de r2", segments[0] != segments[1])
        assertNull("r3, creux, n'appartient à aucun trait", segments[2])
        assertEquals("r2 et r4 se relient par-dessus le 10 km creux (18 jours)", segments[1], segments[3])
        assertEquals("Axe inversé : plus haut = plus rapide ou plus court.", chart.axisNoteFr)
        // Le plus rapide est le plus haut (y le plus petit).
        assertEquals("r4", chart.points.minBy { it.y }.point.id)
        assertEquals("r4", ProgressCharts.step(chart, null, -1)?.point?.id)
        assertEquals("r3", ProgressCharts.step(chart, "r4", -1)?.point?.id)
        assertTrue(chart.descriptionFr.startsWith("4 points"))
        assertNull(ProgressCharts.scene(emptyList(), { "$it" }, zone))
    }

    @Test fun aGapFollowsTheSeriesCadenceNotAFixedDuration() {
        fun pts(vararg daysAgo: Int) = daysAgo.map { d -> ChartPoint("p$d", Instant.ofEpochMilli(now - d * day), 10.0 + d % 3, "v", "j$d") }
        // Un test toutes les cinq semaines : une série reliée, aucune lacune.
        val tests = ProgressCharts.scene(pts(175, 140, 105, 70, 35, 0), { "$it" }, zone)!!
        assertTrue(tests.gaps.isEmpty())
        assertEquals(1, tests.points.mapNotNull { it.segment }.distinct().size)
        // Une course par semaine, puis trois mois d'arrêt : la lacune est dite et la ligne coupée.
        val weekly = ProgressCharts.scene(pts(140, 133, 126, 119, 28, 21, 14, 7, 0), { "$it" }, zone)!!
        assertEquals(listOf("91 jours sans mesure"), weekly.gaps.map { it.labelFr })
        assertEquals(2, weekly.points.mapNotNull { it.segment }.distinct().size)
        // Une semaine sans séance dans un rythme de trois par semaine n'est pas une lacune (plancher de 14 jours).
        assertTrue(ProgressCharts.scene(pts(30, 28, 26, 24, 15, 13, 11), { "$it" }, zone)!!.gaps.isEmpty())
    }
    @Test fun aGoalRowSelectsItsOwnSourcePointAfterNewestFirstOrdering() {
        val g = com.programmesport.Goal("goal", "Tractions", null, "pullup_max", 12.0, "rép.", 1.0, null,
            com.programmesport.GoalStatus.ACTIVE, now, now)
        val facts = listOf(
            com.programmesport.GoalFact(com.programmesport.Point(now - 30 * day, 5.0), "Test", "source-first"),
            com.programmesport.GoalFact(com.programmesport.Point(now - 2 * day, 8.0), "Test", "source-latest"))
        val review = com.programmesport.GoalProgress.analyze(TrainingDemo.pack, g,
            com.programmesport.Input(emptyList(), listOf(g), emptyList(), emptyList(), com.programmesport.Settings()),
            emptyList(), emptyList(), now).copy(facts = facts)
        val detail = ProgressUniverse.goalDetail(inputs(emptyList()).copy(goals = listOf(g), analyses = mapOf(g.id to review)), g.id)
        assertEquals("goal:1", detail.rows.first().id)
        for (row in detail.rows) {
            val point = detail.chart!!.points.single { it.point.id == row.id }.point
            assertEquals(row.valueFr, point.valueFr)
        }
    }

}
