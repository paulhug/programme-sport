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
    @Test fun everyCanonicalIdResolvesToItsActualVisualAndExportsFiniteAccessibleFacts() {
        val pack = ContentPack.load()
        val ids = pack.exercises.map { it.id }.toSet()
        val unillustrated = com.programmesport.visual.IllustrationCoverage2027.unillustrated.entries.keys
        val authoredWithoutLegacySketch = ids.filter {
            ExerciseSketches[it] == null && ExerciseIllustration2027.kind(it) == IllustrationKind.AUTHORED
        }.toSet()
        assertTrue(unillustrated.isEmpty())
        assertEquals(setOf("swim_freestyle", "combat_shadow", "hamstring_stretch", "adductor_straddle_stretch", "couch_stretch", "downhill_walk"), authoredWithoutLegacySketch)
        assertEquals(ids - authoredWithoutLegacySketch, ExerciseSketches.keys)
        val rows = pack.exercises.sortedBy { it.id }.map { e ->
            val sketch = ExerciseSketches[e.id]
            if (sketch == null) {
                val authored = requireNotNull(com.programmesport.visual.IllustrationReview2027.authored(e.id))
                assertEquals(IllustrationKind.AUTHORED, ExerciseIllustration2027.kind(e.id))
                val frameCount = authored.spec.sequence?.size ?: authored.spec.frames.size
                assertTrue(e.id, frameCount > 0)
                val labels = com.programmesport.visual.MovementRhythm2027.labelsFr(
                    com.programmesport.visual.MovementRhythm2027.of(e.id, e.type), frameCount,
                )
                assertEquals(frameCount, labels.size)
                assertTrue(labels.all { it.isNotBlank() })
                return@map buildJsonObject {
                    put("exercise_id", e.id); put("legacy_sketch", false); put("authored_figure", true)
                    put("frame_count", frameCount)
                    put("accessible_fallback", labels.all { it.isNotBlank() }); put("explorer_authoritative", false)
                    put("view_label", authored.spec.view)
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
