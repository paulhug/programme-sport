package com.programmesport.visual.guide

import com.programmesport.Pack
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.visual.ExerciseMotions
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseGuideTest {
    private val pack: Pack = Json { ignoreUnknownKeys = true }.decodeFromString(
        Pack.serializer(), requireNotNull(javaClass.getResourceAsStream("/base-fr.json")).use { it.readBytes().toString(Charsets.UTF_8) },
    )
    private val catalog = pack.exercises.associateBy { it.id }

    @Test
    fun everyGuideCoversEveryTopicOrSaysWhyNot() {
        assertTrue(Guides.ALL.isNotEmpty())
        Guides.ALL.forEach { g ->
            assertEquals("${g.exerciseId} : sujets manquants", emptySet<GuideTopic>(), g.missingTopics())
            g.notApplicable.forEach { (t, why) -> assertTrue("${g.exerciseId} : $t sans raison", why.length > 10) }
        }
    }

    @Test
    fun identifiersAreUniqueAndReferencesResolve() = Guides.ALL.forEach { g ->
        val ids = (g.setup + g.cues).map { it.id } + g.errors.map { it.id } + g.phases.map { it.id }
        assertEquals("${g.exerciseId} : identifiants en double", ids.size, ids.toSet().size)
        assertNotNull("${g.exerciseId} absent du catalogue", catalog[g.exerciseId])
        g.variants.mapNotNull { it.catalogId }.forEach { assertNotNull("${g.exerciseId} : variante $it absente du catalogue", catalog[it]) }
        assertTrue("${g.exerciseId} : une variante hors catalogue doit le dire", g.variants.filter { it.catalogId == null }.all { "catalogue" in it.whyFr })
        // Les rôles musculaires racontés sont exactement ceux du moteur anatomique (ni oubli, ni invention).
        val ea = requireNotNull(AnatomyV2.default.exercises[g.exerciseId])
        assertEquals("${g.exerciseId} : muscles", ea.muscles.keys.map { it.value }.toSet(), g.muscleRolesFr.keys)
        val joints = ea.joints.map { it.key }.toSet()
        g.joints.forEach { assertTrue("${g.exerciseId} : articulation ${it.code} hors moteur ($joints)", it.code in joints) }
    }

    @Test
    fun everyErrorHasACorrectionAndTheStopSignalsAreExplicit() = Guides.ALL.forEach { g ->
        g.errors.forEach { e ->
            assertTrue("${e.id} : correction", e.fixFr.length > 20)
            assertTrue("${e.id} : ce qu'on voit", e.seeFr.length > 15)
            assertTrue("${e.id} : pourquoi", e.riskFr.length > 15)
        }
        assertTrue("${g.exerciseId} : au moins un signal d'arrêt", g.errors.any { it.severity == Severity.STOP })
        assertTrue("${g.exerciseId} : la douleur arrête la série", g.errors.any { it.severity == Severity.STOP && "ouleur" in it.titleFr })
        assertTrue(g.sensations.mustNotHurtFr.isNotEmpty())
        assertTrue("${g.exerciseId} : que faire en cas d'échec", g.safety.failureFr.isNotEmpty())
    }

    @Test
    fun theDrawingObeysItsOwnCues() {
        Guides.ALL.forEach { g ->
            val motion = requireNotNull(ExerciseMotions.of(g.exerciseId))
            val audit = GuideRig.audit(g, motion)
            assertTrue("${g.exerciseId} : au moins trois consignes mesurées", audit.size >= 3)
            audit.forEach { (cue, m) ->
                assertNotNull("${cue.id} : repère introuvable sur le rig", m)
                println("${g.exerciseId} · ${cue.id} : %.1f %s (attendu %.0f…%.0f)".format(m!!.value, m.unitFr, m.check.min, m.check.max))
                assertTrue("${cue.id} « ${cue.shortFr} » : %.1f %s hors de %.0f…%.0f".format(m.value, m.unitFr, m.check.min, m.check.max), m.ok)
            }
        }
    }

    @Test
    fun everyDeclaredFaultIsDrawableAndDiffersFromTheRightPose() = Guides.ALL.forEach { g ->
        val motion = requireNotNull(ExerciseMotions.of(g.exerciseId))
        val tl = com.programmesport.visual.explorer.RepTimeline.of(g)
        g.errors.filter { it.fault != null }.forEach { e ->
            val f = e.fault!!
            // À l'étape où l'erreur survient (comme l'explorateur la montre).
            val phase = tl.at(requireNotNull(tl.momentOf(e.stages, e.moment)) { "${e.id} : étape absente de la boucle" }).rigPhase
            val wrong = assertNotNull("${g.exerciseId} : faute $f non dessinable", motion.faultPose(f, phase)).let { motion.faultPose(f, phase)!! }
            val right = motion.pose(phase)
            val moved = listOf(wrong.hip - right.hip, wrong.headPivot - right.headPivot, wrong.wrist(com.programmesport.visual.Near.NEAR) - right.wrist(com.programmesport.visual.Near.NEAR),
                wrong.ankle(com.programmesport.visual.Near.NEAR) - right.ankle(com.programmesport.visual.Near.NEAR)).maxOf { it.length }
            assertTrue("${g.exerciseId} : faute $f trop discrète ($moved)", moved > 12f)
        }
    }
}
