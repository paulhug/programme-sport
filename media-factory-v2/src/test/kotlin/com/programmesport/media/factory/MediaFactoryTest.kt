package com.programmesport.media.factory

import com.programmesport.ContentPack
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.Point
import com.programmesport.media.IssueSeverity
import com.programmesport.media.MediaBudgets
import com.programmesport.media.MediaCatalog
import com.programmesport.media.MediaRole
import com.programmesport.media.PedagogicalReview
import com.programmesport.media.ThemeVariant
import com.programmesport.media.figure.Pose2D
import com.programmesport.media.figure.PosedFigure
import com.programmesport.media.figure.Segment
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La fabrique est jugée sur les 201 séquences RÉELLES de Work (`work-poses.json`, extraites de
 * `3d66b68` par tools/v2/media/extract_poses.sh), pas sur des cas construits.
 */
class MediaFactoryTest {
    private val json get() = JSON
    private val outcome get() = OUTCOME
    private val set get() = SET

    companion object {
        // JUnit crée une instance par test : la production complète n'est faite qu'une fois.
        private val JSON = MediaFactoryTest::class.java.getResource("/work-poses.json")!!.readText()
        private val OUTCOME by lazy { FactoryRun.run(JSON, "2026-10-07") }
        private val SET by lazy { WorkStoryboards.parse(JSON) }
    }

    @Test
    fun theSnapshotComesFromWorkAndCoversTheCatalogue() {
        assertEquals("3d66b681f01cb44d570c127db0481a0135fc1479", set.sourceCommit)
        assertEquals(ContentPack.load().exercises.map { it.id }.toSet(), set.boards.keys)
    }

    @Test
    fun everyExerciseIsProducedAndTheManifestValidates() {
        assertEquals(201, outcome.bundles.size)
        assertEquals(emptyList<Any>(), outcome.issues.filter { it.severity == IssueSeverity.ERROR })
        // Les seuls avertissements sont les poses à reprendre, annoncées comme telles.
        assertTrue(outcome.issues.filter { it.severity == IssueSeverity.WARNING }.all { it.code == "POSES_TO_REWORK" })
        val back = MediaCatalog.parseManifest(MediaCatalog.json.encodeToString(com.programmesport.media.MediaManifest.serializer(), outcome.manifest))
        assertEquals(outcome.manifest.assets.size, back.assets.size)
    }

    @Test
    fun nothingClaimsToBePedagogicallyValidated() {
        val assets = outcome.manifest.assets
        assertTrue(assets.none { it.review == PedagogicalReview.APPROVED })
        assertTrue(assets.all { it.accessibility.captionFr!!.contains("non relue") })
        outcome.bundles.forEach { b ->
            val expected = if (b.quality.level == PoseQuality.Level.INCONSISTENT) PedagogicalReview.POSES_TO_REWORK else PedagogicalReview.NOT_REVIEWED
            assertTrue(b.exerciseId, b.assets.all { it.review == expected })
        }
    }

    @Test
    fun budgetsThemesAndAccessibility() {
        val names = ContentPack.load().exercises.associate { it.id to it.fr }
        outcome.bundles.forEach { b ->
            b.assets.forEach { a ->
                assertEquals(setOf(ThemeVariant.LIGHT, ThemeVariant.DARK), a.renditions.map { it.theme }.toSet())
                val budget = if (a.role == MediaRole.THUMBNAIL) MediaBudgets.THUMBNAIL_BYTES else MediaBudgets.VECTOR_BYTES
                assertTrue("${a.id} ${a.renditions.maxOf { it.bytes!! }}", a.renditions.all { it.bytes!! <= budget })
                assertTrue(a.id, names.getValue(b.exerciseId) in a.accessibility.altFr)
            }
            assertTrue(b.files.all { "role=\"img\"" in it.svg && "<title>" in it.svg })
        }
        // Une vignette tient dans 16 Ko : elle s'affiche par dizaines dans une liste.
        assertTrue(outcome.bundles.flatMap { it.files }.filter { "/thumb-" in it.path }.all { it.bytes.size <= 16 * 1024 })
    }

    @Test
    fun figuresAreVolumetricNeverStickFigures() {
        // Chaque membre est une surface fermée dont la largeur moyenne dépasse 4 % du tronc.
        set.boards.values.flatMap { it.frames }.forEach { f ->
            val scene = PosedFigure.build(f.pose)
            scene.parts.filter { it.segment in setOf(Segment.UPPER_ARM, Segment.FOREARM, Segment.THIGH, Segment.SHANK) }.forEach { part ->
                val poly = part.path.polygons.first()
                val area = kotlin.math.abs(poly.indices.sumOf { i -> val a = poly[i]; val b = poly[(i + 1) % poly.size]; (a.x * b.y - b.x * a.y).toDouble() } / 2)
                val length = kotlin.math.hypot((poly.maxOf { it.x } - poly.minOf { it.x }).toDouble(), (poly.maxOf { it.y } - poly.minOf { it.y }).toDouble())
                if (length > scene.torsoLength * 0.15) assertTrue("${part.segment} trop fin", area / length > scene.torsoLength * 0.04 / 2)
            }
        }
        // Et le SVG ne trace aucun membre au trait : les seules lignes sont le matériel.
        outcome.bundles.filter { b -> set.boards.getValue(b.exerciseId).equipment.none { Equipment.kind(it) != null } }
            .flatMap { it.files }.forEach { assertFalse(it.path, "<line" in it.svg) }
    }

    @Test
    fun proportionChecksFindTheRealDefects() {
        fun level(id: String) = outcome.bundles.single { it.exerciseId == id }.quality.level
        assertEquals("cuisse d'appui 2,8 fois plus courte que l'autre", PoseQuality.Level.INCONSISTENT, level("bird_dog"))
        assertEquals(PoseQuality.Level.INCONSISTENT, level("pike_pushup"))
        assertEquals("recette squat partagée : cuisse × 1,93", PoseQuality.Level.VARIABLE, level("back_squat"))
        assertEquals(PoseQuality.Level.CONSISTENT, level("pullup"))
        assertEquals(mapOf(PoseQuality.Level.CONSISTENT to 123, PoseQuality.Level.VARIABLE to 57, PoseQuality.Level.INCONSISTENT to 21),
            outcome.bundles.groupingBy { it.quality.level }.eachCount())
    }

    @Test
    fun syntheticPosesExerciseEachRule() {
        val base = Pose2D.percent(50, 15, 50, 28, 50, 55, 50, 40, 50, 55, 50, 72, 50, 88)
        val bent = Pose2D.percent(50, 30, 52, 42, 45, 66, 60, 45, 66, 58, 64, 74, 50, 88)
        fun board(vararg poses: Pose2D, view: String = "Vue de profil") = Storyboard("x", view, "floor", "", true, poses.map { StoryFrame(it, "t", null) })
        assertEquals(PoseQuality.Level.CONSISTENT, PoseQuality.assess(board(base, bent), "x").level)
        val shortThigh = base.copy(knee = Point(0.5f, 0.6f), otherKnee = Point(0.5f, 0.6f))
        assertEquals(PoseQuality.Level.INCONSISTENT, PoseQuality.assess(board(base, shortThigh), "x").level)
        assertTrue("de face, la perspective raccourcit : pas d'alarme de longueur",
            PoseQuality.assess(board(base, shortThigh, view = "Vue de face"), "x").issues.none { it.code.startsWith("LENGTH") || it.code.startsWith("SIDE") })
        val oneShortArm = base.copy(otherElbow = Point(0.5f, 0.31f))
        assertTrue(PoseQuality.assess(board(base, oneShortArm), "x").issues.any { it.code == "SIDE_INCONSISTENT" })
        assertTrue(PoseQuality.assess(board(base, base), "x").issues.any { it.code == "STATIC" })
        val outside = base.copy(head = Point(0.5f, -0.2f))
        assertEquals(PoseQuality.Level.INSUFFICIENT, PoseQuality.assess(board(base, outside), "x").level)
        assertEquals(PoseQuality.Level.INSUFFICIENT, PoseQuality.assess(null, "absent").level)
        assertThrows(IllegalArgumentException::class.java) {
            IllustrationFactory(AnatomyV2.default).produce(IllustrationFactory.Input(board(base, outside), "X", "s", "2026-10-07"))
        }
    }

    @Test
    fun equipmentIsDrawnOnlyWhereItsPositionIsKnown() {
        fun hero(id: String) = outcome.bundles.single { it.exerciseId == id }.files.first { "hero-light" in it.path }.svg
        assertTrue("disque de barre aux mains", "<circle" in hero("deadlift"))
        assertTrue("barre fixe au-dessus des mains", "<line" in hero("pullup"))
        val bench = outcome.bundles.single { it.exerciseId == "bench" }
        assertTrue("banc", "banc" in bench.assets.first().accessibility.altFr)
        assertTrue(bench.assets.first().accessibility.altFr.contains("appui non dessiné"))
        assertEquals(48, outcome.bundles.count { it.supportNotDrawn.isNotEmpty() })
        assertTrue("un repère d'annotation n'est pas du matériel", outcome.bundles.none { "supination" in it.equipmentNotDrawn })
    }

    @Test
    fun productionIsDeterministic() {
        val factory = IllustrationFactory(AnatomyV2.default)
        set.boards.values.take(10).forEach { b ->
            val x = factory.produce(IllustrationFactory.Input(b, b.exerciseId, set.sourceCommit, "2026-10-07"))
            val y = outcome.bundles.single { it.exerciseId == b.exerciseId }
            // Même entrée → mêmes octets (le nom affiché diffère ici : seules les figures sont comparées).
            x.files.zip(y.files).filter { "/step-" in it.first.path }.forEach { (p, q) ->
                assertArrayEquals(p.path, p.svg.substringAfter("</title>").encodeToByteArray(), q.svg.substringAfter("</title>").encodeToByteArray())
            }
        }
    }
}
