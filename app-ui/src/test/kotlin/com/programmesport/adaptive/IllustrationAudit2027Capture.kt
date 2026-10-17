package com.programmesport.adaptive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.unit.dp
import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.anatomy.MuscleRole
import com.programmesport.visual.AuthoredPose2027
import com.programmesport.visual.ExerciseMotions
import com.programmesport.visual.IllustrationReview2027
import com.programmesport.visual.ExerciseVisual2027
import com.programmesport.visual.FigurePainter
import com.programmesport.visual.SketchRig2027
import com.programmesport.visual.VisualOptions
import com.programmesport.visual.guide.Guides
import java.io.File
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/*
 * Revue des illustrations (L-CL-22) : chaque exercice, chaque image de sa planche, telle que l'app la dessine.
 *   AUDIT_DIR=/chemin ./gradlew :app-ui:testDebugUnitTest --tests '*IllustrationAudit2027Capture*'
 * Écrit, par exercice : la planche d'origine (`legacy-<i>.png`), la figure 2027 que la conversion produit
 * (`rig-<i>.png`, même si l'exercice ne la montre pas), le guide (`guide-<i>.png`) s'il existe, la posture rédigée
 * (`authored-<i>.png`, chaque étape, même rendu natif que la fiche) s'il y en a une, et `meta.json` (vue, textes, points
 * de la planche, décor, posture, couverture, ce que le registre montre, muscles). Sans AUDIT_DIR : ignoré.
 * Données d'illustration synthétiques ; Robolectric, pas un téléphone.
 */
private val auditDir: String? = System.getenv("AUDIT_DIR")

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h900dp", application = TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IllustrationAudit2027Capture {
    @get:Rule val compose = createComposeRule()

    private fun png(file: File, bitmap: android.graphics.Bitmap) {
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun pt(o: androidx.compose.ui.geometry.Offset) = buildJsonArray { add(JsonPrimitive(o.x)); add(JsonPrimitive(o.y)) }

    private fun poseJson(p: SketchPose) = buildJsonObject {
        put("head", pt(p.head)); put("shoulder", pt(p.shoulder)); put("hip", pt(p.hip)); put("elbow", pt(p.elbow)); put("hand", pt(p.hand))
        put("knee", pt(p.knee)); put("foot", pt(p.foot)); put("otherElbow", pt(p.otherElbow)); put("otherHand", pt(p.otherHand))
        put("otherKnee", pt(p.otherKnee)); put("otherFoot", pt(p.otherFoot))
    }

    /** La figure 2027 que la conversion produit pour [focus], sans le filtre de couverture (pour la relire). */
    private fun rig(id: String, sketch: ExerciseSketch, focus: Int): android.graphics.Bitmap? {
        val setting = SketchRig2027.settingOf(sketch.backdrop) ?: return null
        val frames = sketch.distinctFrames().map { it.pose.points() }
        if (frames.size < 2) return null
        val posture = SketchFigureCache.posture(id) ?: return null
        val a = AnatomyV2.default
        val scene = runCatching {
            SketchRig2027.scene(ExerciseVisual2027(a.taxonomy, a.exercises), FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT)),
                id, id, frames, setting, AnatomyTheme.LIGHT, focus = focus.coerceIn(frames.indices), thumbnail = false, posture = posture)
        }.getOrNull() ?: return null
        val ops = NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox)
        val bmp = android.graphics.Bitmap.createBitmap(640, 480, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(scene.background.value.toInt())
        ops.draw(canvas, 640f, 480f)
        return bmp
    }

    /** Une étape de la posture rédigée de [id], telle que la fiche la dessine (même scène, même rendu natif). */
    private fun authored(id: String, nameFr: String, step: Int): android.graphics.Bitmap? {
        val figure = IllustrationReview2027.authored(id) ?: return null
        val a = AnatomyV2.default
        val scene = AuthoredPose2027.scene(ExerciseVisual2027(a.taxonomy, a.exercises), FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT)),
            figure, nameFr, AnatomyTheme.LIGHT, step, thumbnail = false)
        val ops = NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox)
        val bmp = android.graphics.Bitmap.createBitmap(640, 480, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(scene.background.value.toInt())
        ops.draw(canvas, 640f, 480f)
        return bmp
    }

    private fun guide(id: String, phase: Float): android.graphics.Bitmap? {
        val motion = ExerciseMotions.of(id) ?: return null
        val a = AnatomyV2.default
        val scene = ExerciseVisual2027(a.taxonomy, a.exercises).render(motion, AnatomyTheme.LIGHT,
            VisualOptions(focusPhase = phase, ghostPhases = emptyList(), trajectory = false, amplitude = false, joints = false))
        val ops = NativeDrawOps.compile(listOf(scene.ops), listOf(0f to 0f), scene.viewBox)
        val w = 640; val h = (640 * scene.viewBox.height / scene.viewBox.width).toInt().coerceIn(240, 900)
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        canvas.drawColor(scene.background.value.toInt())
        ops.draw(canvas, w.toFloat(), h.toFloat())
        return bmp
    }

    @Test fun captureAll() {
        assumeTrue("AUDIT_DIR absent : revue non demandée", auditDir != null)
        val out = File(auditDir!!)
        val ids = (System.getenv("AUDIT_IDS")?.split(',')?.filter { it.isNotBlank() } ?: ExerciseSketches.keys.sorted())
        val a = AnatomyV2.default
        // Planche d'origine : un seul contenu, l'exercice et l'image changent d'une capture à l'autre.
        var current by mutableStateOf(ids.first() to 0)
        compose.setContent {
            MaterialTheme(colorScheme = sportColors(false), typography = SportTypography, shapes = SportShapes) {
                Surface {
                    val (id, phase) = current
                    ExerciseSketches[id]?.let { s ->
                        Box(Modifier.size(320.dp).testTag("legacy")) { SketchDrawing(s, phase.coerceIn(s.sequence.indices), Modifier.size(320.dp)) }
                    }
                }
            }
        }
        ids.forEach { id ->
            val sketch = ExerciseSketches[id] ?: return@forEach
            val dir = File(out, id)
            sketch.sequence.indices.forEach { i ->
                compose.runOnIdle { current = id to i }
                compose.waitForIdle()
                png(File(dir, "legacy-$i.png"), compose.onNodeWithTag("legacy").captureToImage().asAndroidBitmap())
                rig(id, sketch, SketchFigureCache.focusOf(sketch, i))?.let { png(File(dir, "rig-$i.png"), it) }
            }
            IllustrationReview2027.authored(id)?.let { fig ->
                (0 until (fig.spec.sequence?.size ?: fig.spec.frames.size)).forEach { i -> authored(id, id, i)?.let { png(File(dir, "authored-$i.png"), it) } }
            }
            val motion = if (id in Guides.IDS) ExerciseMotions.of(id) else null
            // Dans l'ordre du geste (le soulevé de terre part du sol).
            motion?.phases?.forEachIndexed { i, ph -> guide(id, ph.at)?.let { png(File(dir, "guide-$i.png"), it) } }
            val anatomy = a.exercises[id]
            val meta = buildJsonObject {
                put("id", id)
                put("view", sketch.view)
                put("backdrop", sketch.backdrop)
                put("covered2027", SketchFigureCache.covers(id))
                put("guide", ExplorerGuides.has(id))
                put("authored", IllustrationReview2027.authored(id) != null)
                put("show", ExerciseIllustration2027.kind(id).name)
                put("setting", SketchRig2027.settingOf(sketch.backdrop)?.name)
                put("posture", runCatching { SketchFigureCache.posture(id)?.name }.getOrNull())
                put("supineDeclared", id in SketchFigureCache.SUPINE)
                put("reviewedOut", id in SketchFigureCache.REVIEWED_OUT)
                put("distinctFrames", sketch.distinctFrames().size)
                putJsonArray("frames") {
                    sketch.sequence.forEachIndexed { i, f ->
                        addJsonObject {
                            put("index", i)
                            put("text", f.text)
                            put("apparatus", f.apparatus)
                            put("focus", SketchFigureCache.focusOf(sketch, i))
                            put("pose", poseJson(f.pose))
                        }
                    }
                }
                putJsonObject("muscles") {
                    MuscleRole.entries.forEach { r ->
                        put(r.name, JsonArray(anatomy?.muscles?.filterValues { it == r }?.keys?.map { s ->
                            JsonPrimitive(a.taxonomy[s].let { it.commonFr ?: it.labelFr }) }.orEmpty()))
                    }
                }
                motion?.let { m ->
                    putJsonArray("guidePhases") { m.phases.forEach { ph -> addJsonObject { put("at", ph.at); put("label", ph.labelFr); put("cue", ph.cueFr) } } }
                    put("guideView", m.viewFr)
                }
            }
            File(dir, "meta.json").writeText(meta.toString())
        }
        println("AUDIT ${ids.size} exercices → ${out.absolutePath}")
    }
}
