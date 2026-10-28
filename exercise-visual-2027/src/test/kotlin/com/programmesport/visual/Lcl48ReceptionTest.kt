package com.programmesport.visual

import com.programmesport.ContentPack
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

/**
 * Réception L-CL-48 : six candidates pédagogiques hors poses2027 (pas d'admission officielle).
 * SYNTHESIS_UNREVIEWED — revue visuelle / métriques locales, pas validation professionnelle.
 */
class Lcl48ReceptionTest {
    private val ids = listOf("db_fly", "thoracic", "hip90", "woodchop", "turkish_getup", "cable_fly")
    private val candidates = File("../docs/evidence/grokbot/croquis-20261025/L-CL-48/candidates")
    private val rendus = File("../docs/evidence/grokbot/croquis-20261025/L-CL-48/rendus")

    private fun load(id: String): AuthoredFigure {
        val file = File(candidates, "$id.json")
        assertTrue(id, file.isFile)
        val spec = AuthoredPose2027.parse(file.readText())
        assertEquals(id, id, spec.id)
        return AuthoredPose2027.build(spec)
    }

    private fun handGap(b: Body3): Float {
        val hn = b.grip(Near.NEAR); val hf = b.grip(Near.FAR)
        return hypot(hn.x - hf.x, hypot(hn.y - hf.y, hn.z - hf.z))
    }

    @Test fun sixCandidatesStayOutsideOfficialAdmissionAndPoses2027() {
        val catalogue = ContentPack.load().exercises.map { it.id }.toSet()
        ids.forEach { id ->
            assertTrue(id, id in catalogue)
            assertNull(id, IllustrationReview2027.authored(id))
            assertNull(id, javaClass.getResource("/poses2027/$id.json"))
            assertTrue(id, IllustrationReview2027.declarations.entries.containsKey(id))
            assertTrue(id, IllustrationReview2027.declarations.entries.getValue(id).contains("L-CL-48"))
            assertTrue(id, File(candidates, "$id.json").isFile)
            assertTrue(id, File(rendus, "$id/thumb.svg").isFile)
        }
    }

    @Test fun everyCandidateBuildsWithoutBlockingIssues() {
        ids.forEach { id ->
            val fig = load(id)
            assertTrue("$id blocking ${fig.blocking}", fig.blocking.isEmpty())
            assertTrue(id, fig.spec.noteFr!!.contains("pas une validation professionnelle") ||
                fig.spec.noteFr!!.contains("SYNTHESIS_UNREVIEWED"))
        }
    }

    @Test fun cableFlyClosesInFrontOfChestWithStaggeredStance() {
        val fig = load("cable_fly")
        assertEquals(2, fig.spec.held.size)
        assertTrue(fig.spec.supports.count { it.kind == "pulley" } >= 2)
        val open = handGap(fig.bodies[0])
        val closed = handGap(fig.bodies[1])
        assertTrue("open gap $open", open > 400f)
        assertTrue("closed gap $closed", closed < 40f)
        val footZ = abs(fig.bodies[1].ankle.getValue(Near.NEAR).z - fig.bodies[1].ankle.getValue(Near.FAR).z)
        assertTrue("stagger $footZ", footZ > 80f)
        val midY = (fig.bodies[1].grip(Near.NEAR).y + fig.bodies[1].grip(Near.FAR).y) / 2
        val chestY = (fig.bodies[1].pelvis.y + fig.bodies[1].neckBase.y) / 2
        assertTrue("close at chest mid=$midY chest=$chestY", abs(midY - chestY) < 120f)
    }

    @Test fun woodchopTwoHandGripAndWiderStance() {
        val fig = load("woodchop")
        assertTrue(fig.spec.held.any { it.kind == "handle" && (it.at == "hands") })
        assertTrue(fig.spec.supports.any { it.kind == "pulley" })
        val high = handGap(fig.bodies[0])
        val low = handGap(fig.bodies[1])
        assertTrue("high grip $high", high < 100f)
        assertTrue("low grip $low", low < 120f)
        val abd = fig.spec.frames[0].near.hipAbduction
        assertTrue("stance abd $abd", abd >= 18f)
    }

    @Test fun dbFlyUsesDumbbellsOnBenchNotPulleys() {
        val fig = load("db_fly")
        assertTrue(fig.spec.held.all { it.kind == "dumbbell" })
        assertTrue(fig.spec.supports.any { it.kind == "bench" })
        assertTrue(fig.spec.supports.none { it.kind == "pulley" })
        assertEquals("flank", fig.spec.frames[0].view)
        assertEquals("top", fig.spec.frames[1].view)
    }

    @Test fun turkishGetupUsesCatalogueDumbbellWithReturnSequence() {
        val fig = load("turkish_getup")
        assertTrue(fig.spec.held.any { it.kind == "dumbbell" })
        assertTrue(fig.spec.held.none { it.kind == "kettlebell" })
        val seq = fig.spec.sequence!!
        assertTrue("sequence $seq", seq.size >= 9)
        assertEquals(0, seq.first())
        assertEquals(0, seq.last())
        assertTrue(seq.contains(4))
    }

    @Test fun thoracicShowsSideLyingThenTwistNotHipFlexionProxy() {
        val fig = load("thoracic")
        assertEquals("flank", fig.spec.frames[0].view)
        assertEquals("top", fig.spec.frames[1].view)
        assertTrue((fig.spec.frames[1].trunkTwist) != 0f ||
            ((fig.spec.frames[1].far?.shoulderHorizontal ?: 0f)) > 40f)
        assertTrue(fig.spec.held.isEmpty())
    }

    @Test fun hip90ShowsBilateralKneeRockWithVisibleYaw() {
        val fig = load("hip90")
        assertTrue((fig.spec.frames[0].yaw) >= 15f)
        val r1 = fig.spec.frames[1].near.hipRotation
        val r2 = fig.spec.frames[2].near.hipRotation
        assertTrue("rock $r1 $r2", r1 * r2 < 0f) // opposite sides
        assertTrue(fig.spec.held.isEmpty())
    }
}
