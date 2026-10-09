package com.programmesport.experience.programs

import com.programmesport.Goal
import com.programmesport.GoalAnalysis
import com.programmesport.GoalProgram
import com.programmesport.GoalProgramStatus
import com.programmesport.GoalStatus
import com.programmesport.Point
import com.programmesport.TestResult
import com.programmesport.experience.training.TrainingDemo
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgramsHubTest {
    private val now = Instant.ofEpochMilli(TrainingDemo.START)
    private val day = 86_400_000L
    private fun goal(id: String, name: String, metric: String, unit: String, target: Double?, status: GoalStatus = GoalStatus.ACTIVE,
        deadline: Long? = null, programId: String? = null) =
        Goal(id, name, "run", metric, target, unit, 1.0, deadline, status, 0, 0, programId = programId)
    private fun analysis(g: Goal, base: Double?, latest: Double?) = GoalAnalysis(g, emptyList(), base?.let { Point(now.toEpochMilli() - 60 * day, it) },
        latest?.let { Point(now.toEpochMilli() - 3 * day, it) }, null, null, null, null, "", "", null, "", "")

    @Test fun referenceProgrammesNeverDisappearAndRealMeasuresAloneMakeAGauge() {
        val fiveK = goal("g5", "Course · 5 km en 25 min", "run_5k_seconds", "s", 1500.0, deadline = now.toEpochMilli() + 42 * day)
        val pull = goal("gp", "12 tractions", "pullup_max", "répétitions", 12.0)
        val leger = goal("gl", "Luc Léger", "leger_20m_shuttles", "navettes", null, status = GoalStatus.PAUSED)
        val program = GoalProgram("prog", "Saison", created = 0, modified = 0, status = GoalProgramStatus.ARCHIVED)
        val scene = ProgramsHub.scene(ProgramsInputs(listOf(fiveK, pull, leger), listOf(program), TrainingDemo.pack.tests,
            listOf(TestResult("t1", "leger_20m", 54.0, now.toEpochMilli() - 10 * day, true, true)),
            analyses = mapOf("g5" to analysis(fiveK, 1680.0, 1590.0), "gp" to analysis(pull, null, null)),
            now = now, zone = TrainingDemo.zone))
        // En cours : plan adaptatif, course adaptative (objectif de course actif), puis les objectifs.
        assertEquals(listOf("adaptive", "running", "g5", "gp"), scene.active.map { it.id })
        val g5 = scene.active.first { it.id == "g5" }
        assertEquals("Cible : 25 min", g5.objectiveFr)
        assertEquals("échéance dans 6 semaines", g5.deadlineFr)
        assertEquals("Départ 28 min, dernière mesure 26 min 30 s, cible 25 min", g5.gauge?.descriptionFr)
        assertEquals(0.5f, g5.gauge!!.fraction!!, 1e-4f)
        // Sans mesure, aucune jauge : on ne dessine pas un progrès supposé.
        assertNull(scene.active.first { it.id == "gp" }.gauge)
        // En pause ou archivé : gardé, jamais effacé.
        assertEquals(setOf("prog", "gl"), scene.resting.map { it.id }.toSet())
        assertEquals("En pause", scene.resting.first { it.id == "gl" }.statusFr)
        // Catalogue : tous les programmes de référence, suivis ou non, avec leur dernier résultat réel.
        val running = scene.catalog.first().items
        assertEquals(listOf("leger_20m", "cooper_720", "run_5k", "run_10k", "run_15k", "run_21k", "run_30k", "run_42k"), running.map { it.protocolId })
        val legerItem = running.first()
        assertTrue(legerItem.lastFr!!.startsWith("palier "))
        assertTrue(running.first { it.protocolId == "run_5k" }.followed)
        assertEquals("Temps sur 21 km mesurés (un semi-marathon fait 21,1 km)", running.first { it.protocolId == "run_21k" }.measuresFr)
        val strength = scene.catalog[1].items.map { it.protocolId }
        assertTrue(strength.containsAll(listOf("pullup_max", "pushup_max", "dips_max", "hang_max", "plank_120")))
        assertEquals(listOf("builder", "ask"), scene.free.map { it.id })
    }
}
