package com.programmesport.adaptive

import com.programmesport.ContentPack
import java.io.File
import java.security.MessageDigest
import kotlin.collections.getValue
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Exports the actual Android registry; metadata only, no new tutorial or alternative renderer. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34, 36], application = TestSportApplication::class)
class PedagogyInventoryPlatformTest {
    @Test fun everyCanonicalIdResolvesToItsActualSketchAndExportsFiniteAccessibleFacts() {
        val pack = ContentPack.load()
        val unillustrated = com.programmesport.visual.IllustrationCoverage2027.unillustrated.entries.keys
        assertEquals(setOf("swim_freestyle", "combat_shadow"), unillustrated)
        assertEquals(pack.exercises.map { it.id }.toSet() - unillustrated, ExerciseSketches.keys)
        val rows = pack.exercises.sortedBy { it.id }.map { e ->
            val sketch = ExerciseSketches[e.id]
            if (sketch == null) {
                val coverage = com.programmesport.visual.IllustrationCoverage2027.resolve(e.id)
                assertEquals(com.programmesport.visual.IllustrationCoverageOrigin.DECLARED_WITHOUT_IMAGE, coverage.origin)
                assertEquals(com.programmesport.visual.IllustrationShow.NONE, coverage.show)
                assertTrue(e.technique.setup.isNotBlank() && e.technique.steps.isNotEmpty())
                assertEquals(IllustrationKind.NONE, ExerciseIllustration2027.kind(e.id))
                return@map buildJsonObject {
                    put("exercise_id", e.id); put("legacy_sketch", false); put("frame_count", 0)
                    put("accessible_fallback", true); put("explorer_authoritative", false)
                    put("absence_reason", coverage.reasonFr)
                }
            }
            val frames = sketch.sequence
            assertTrue(e.id, frames.isNotEmpty())
            assertTrue(e.id, frames.all { it.text.isNotBlank() })
            frames.forEach { f ->
                val p = f.pose
                listOf(p.head, p.shoulder, p.hip, p.elbow, p.hand, p.knee, p.foot,
                    p.otherElbow, p.otherHand, p.otherKnee, p.otherFoot).forEach {
                    assertTrue("${e.id} : coordonnées non finies", it.x.isFinite() && it.y.isFinite())
                }
            }
            buildJsonObject {
                put("exercise_id", e.id); put("legacy_sketch", true); put("frame_count", frames.size)
                put("accessible_fallback", frames.all { it.text.isNotBlank() })
                put("finite_coordinates", true); put("explorer_authoritative", ExplorerGuides.has(e.id))
                put("apparatus", JsonArray(frames.map { it.apparatus ?: sketch.backdrop }.distinct().sorted().map(::JsonPrimitive)))
                put("view_label", sketch.view)
            }
        }
        val root = File("..").canonicalFile
        val paths = listOf("ExerciseDetails.kt", "MoreSketches.kt", "CatalogueSketches.kt", "ExerciseExplorer2027.kt")
            .map { "app-ui/src/main/kotlin/com/programmesport/adaptive/$it" } + listOf(
                "content/src/main/resources/base-fr.json", "content/src/main/resources/base-fr.sha256",
                "content/src/main/kotlin/com/programmesport/ContentPack.kt",
                "app-ui/src/test/kotlin/com/programmesport/adaptive/PedagogyInventoryPlatformTest.kt")
        val output = buildJsonObject {
            put("schema", 1)
            put("source_sha256", buildJsonObject { paths.sorted().forEach { path ->
                put(path, MessageDigest.getInstance("SHA-256").digest(File(root, path).readBytes()).joinToString("") { "%02x".format(it) })
            } })
            put("exercises", JsonArray(rows))
        }
        val file = File("build/pedagogy/android-sketches.json")
        file.parentFile!!.mkdirs()
        file.writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), output) + "\n")
    }
}
