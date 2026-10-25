package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest
import kotlin.math.abs

/**
 * Verrou de rendu (L-CL-24). L'app dessine chaque posture rédigée en direct depuis sa spec : un changement du peintre,
 * du matériel, du résolveur ou de la scène peut donc modifier une image déjà admise sans que personne ne la revoie. Ce
 * test compare chaque étape et la vignette de chaque posture du dépôt (thème clair, comme les images relues) à leur
 * empreinte enregistrée dans `authored-render-lock.json` :
 * - la structure du SVG (ordre des tracés, couleurs), chiffres retirés, à l'identique ;
 * - les nombres (coordonnées, opacités) : même compte, somme à 0,5 près, somme des carrés à 10⁻⁶ près ; une différence
 *   d'arrondi d'une machine à l'autre passe, un membre déplacé d'une unité (≈ 2 mm) ne passe pas.
 * Une image qui change repasse en revue. Après une admission ou une relecture, régénérer :
 *   tools/v2/harness.sh run com.programmesport.visual.AuthoredRenderLock2027
 *
 * L-CL-34/36/39 (Grokbot) : verrous séparés, hors `effectiveEntries` tant que Code n'a pas ajouté
 * `CHAINED_ADMISSIONS`. L-CL-38 reste le reçu du hip90 de profil : il est revérifié sur
 * `lcl38-hip90-profile.json`, pas sur la spec vivante (relecture L-CL-39). Ne pas chaîner lcl38.
 */
class AuthoredRenderLock2027Test {
    @Test fun everyNewLcl25AdmissionHasItsOwnReviewedLockAndNoSpecEscapesEitherLock() {
        val historical = AuthoredRenderLock2027.read()
        val lcl25 = AuthoredRenderLock2027.read("authored-render-lock-lcl25.json")
        val lotC = AuthoredRenderLock2027.read("authored-render-lock-lcl30.json")
        val lot2 = AuthoredRenderLock2027.read("authored-render-lock-lcl31.json")
        val lotD1 = AuthoredRenderLock2027.read("authored-render-lock-lcl32.json")
        val lotD2 = AuthoredRenderLock2027.read("authored-render-lock-lcl33.json")
        val lotLcl34 = AuthoredRenderLock2027.read("authored-render-lock-lcl34.json")
        val lotLcl36 = AuthoredRenderLock2027.read("authored-render-lock-lcl36.json")
        val lotLcl38 = AuthoredRenderLock2027.read("authored-render-lock-lcl38.json")
        val lotLcl39 = AuthoredRenderLock2027.read("authored-render-lock-lcl39.json")
        val additional = lcl25 + lotC + lot2 + lotD1 + lotD2
        val now = AuthoredRenderLock2027.compute()
        assertEquals(80, historical.size)
        assertEquals(54, lcl25.size)
        assertEquals(5, lotC.size)
        assertEquals(11, lot2.size)
        assertEquals(8, lotD1.size)
        assertEquals(16, lotD2.size)
        assertEquals(2, lotLcl34.size)
        assertEquals(9, lotLcl36.size)
        assertEquals(1, lotLcl38.size)
        assertEquals(12, lotLcl39.size)
        val grokPending = lotLcl34.keys + lotLcl36.keys + lotLcl39.keys
        val liveLots = listOf(historical.keys, lcl25.keys, lotC.keys, lot2.keys, lotD1.keys, lotD2.keys, lotLcl34.keys, lotLcl36.keys, lotLcl39.keys)
        assertEquals("aucune posture dans deux verrous vivants", liveLots.sumOf { it.size }, liveLots.flatten().toSet().size)
        assertEquals(setOf("hip90"), lotLcl38.keys)
        assertEquals(historical.keys + additional.keys + grokPending, now.keys)
        (lotLcl34 + lotLcl36 + lotLcl39).forEach { (id, steps) ->
            assertEquals(id, steps.keys, now.getValue(id).keys)
            steps.forEach { (step, signature) ->
                assertTrue("$id/$step a changé depuis sa revue L-CL-34/36/39", AuthoredRenderLock2027.same(signature, now.getValue(id).getValue(step)))
            }
        }
        val profile = File("src/test/resources/lcl38-hip90-profile.json").takeIf { it.isFile }
            ?: File("exercise-visual-2027/src/test/resources/lcl38-hip90-profile.json")
        val archived = AuthoredRenderLock2027.signText(profile.readText())
        assertEquals(lotLcl38.getValue("hip90").keys, archived.keys)
        lotLcl38.getValue("hip90").forEach { (step, signature) ->
            assertTrue("profil L-CL-38 $step a changé depuis son reçu", AuthoredRenderLock2027.same(signature, archived.getValue(step)))
        }
        assertTrue(
            "la spec vivante de hip90 doit différer du profil L-CL-38",
            !AuthoredRenderLock2027.same(lotLcl38.getValue("hip90").getValue("step-1"), now.getValue("hip90").getValue("step-1")),
        )
        val admitted = IllustrationReview2027.effectiveEntries.filterValues { it.show == IllustrationShow.AUTHORED }.keys
        val pending = grokPending - admitted
        assertTrue(
            "L-CL-34/36/39 en attente du branchement Code CHAINED_ADMISSIONS, ou ids inattendus : $pending",
            pending.isEmpty() || pending == grokPending,
        )
        assertEquals(historical.keys + additional.keys, admitted)
        additional.forEach { (id, steps) ->
            assertEquals(id, steps.keys, now.getValue(id).keys)
            steps.forEach { (step, signature) -> assertTrue("$id/$step a changé depuis sa revue", AuthoredRenderLock2027.same(signature, now.getValue(id).getValue(step))) }
        }
    }

    @Test fun everyAdmittedFigureRendersExactlyAsReviewed() {
        val lock = AuthoredRenderLock2027.read()
        val now = AuthoredRenderLock2027.compute().filterKeys { it in lock }
        assertEquals("postures verrouillées et postures du dépôt", lock.keys, now.keys)
        val changed = now.flatMap { (id, steps) ->
            steps.mapNotNull { (step, sig) ->
                val old = lock.getValue(id)[step]
                when {
                    old == null -> "$id/$step (absente du verrou)"
                    AuthoredRenderLock2027.same(old, sig) -> null
                    else -> "$id/$step"
                }
            }
        }
        assertTrue("images modifiées depuis leur relecture : $changed — à revoir, puis régénérer le verrou", changed.isEmpty())
    }
}

object AuthoredRenderLock2027 {
    data class Signature(val skeleton: String, val count: Int, val sum: Double, val squares: Double)

    private fun dir(vararg path: String) = File(path.joinToString("/")).takeIf { it.exists() } ?: File("exercise-visual-2027/" + path.joinToString("/"))
    private val color = Regex("#[0-9A-Fa-f]{6}\\b|#[0-9A-Fa-f]{3}\\b")
    private val number = Regex("-?\\d+(?:\\.\\d+)?")

    /** Couleurs gardées dans la structure (une teinte changée se voit) ; les autres nombres comptés à part. */
    fun signature(svg: String): Signature {
        val colors = color.findAll(svg).joinToString(",") { it.value }
        val plain = color.replace(svg, "§")
        val values = number.findAll(plain).map { it.value.toDouble() }.toList()
        val skeleton = MessageDigest.getInstance("SHA-256").digest((number.replace(plain, "#") + colors).toByteArray()).joinToString("") { "%02x".format(it) }.take(16)
        return Signature(skeleton, values.size, values.sum(), values.sumOf { it * it })
    }

    fun same(a: Signature, b: Signature) = a.skeleton == b.skeleton && a.count == b.count && abs(a.sum - b.sum) <= 0.5 &&
        abs(a.squares - b.squares) <= 1e-6 * maxOf(abs(a.squares), 1.0) + 1.0

    /** Empreinte d'une spec qui n'est plus le fichier vivant (reçu L-CL-38). Même peinture que [compute]. */
    fun signText(text: String): Map<String, Signature> {
        val spec = AuthoredPose2027.parse(text)
        val figure = AuthoredPose2027.build(spec)
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT))
        val steps = spec.sequence?.size ?: spec.frames.size
        return (0 until steps).associate { i ->
            val s = AuthoredPose2027.scene(visual, painter, figure, spec.id, AnatomyTheme.LIGHT, i, thumbnail = false)
            "step-$i" to signature(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, spec.id))
        } + AuthoredPose2027.scene(visual, painter, figure, spec.id, AnatomyTheme.LIGHT, 1.coerceAtMost(steps - 1), thumbnail = true).let { s ->
            mapOf("thumb" to signature(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 320, 320, spec.id)))
        }
    }

    /** Empreinte de chaque étape (`step-<i>`) et de la vignette (`thumb`) de chaque posture du dépôt. */
    fun compute(): Map<String, Map<String, Signature>> {
        val specs = dir("src", "main", "resources", "poses2027")
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT))
        return specs.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.associate { file ->
            val spec = AuthoredPose2027.parse(file.readText()) { File(specs, AuthoredPose2027.specPath(it)).takeIf { f -> f.exists() }?.readText() }
            val figure = AuthoredPose2027.build(spec)
            val steps = spec.sequence?.size ?: spec.frames.size
            val shots = (0 until steps).associate { i ->
                val s = AuthoredPose2027.scene(visual, painter, figure, spec.id, AnatomyTheme.LIGHT, i, thumbnail = false)
                "step-$i" to signature(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, spec.id))
            } + AuthoredPose2027.scene(visual, painter, figure, spec.id, AnatomyTheme.LIGHT, 1.coerceAtMost(steps - 1), thumbnail = true).let { s ->
                mapOf("thumb" to signature(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 320, 320, spec.id)))
            }
            spec.id to shots
        }
    }

    private fun lockFile() = dir("src", "test", "resources").let { File(it, "authored-render-lock.json") }

    fun read(name: String = "authored-render-lock.json"): Map<String, Map<String, Signature>> {
        val text = File(dir("src", "test", "resources"), name).readText()
        // Format ligne à ligne : « id step skeleton count sum squares ».
        return text.lines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split(' ') }
            .groupBy({ it[0] }, { it[1] to Signature(it[2], it[3].toInt(), it[4].toDouble(), it[5].toDouble()) })
            .mapValues { (_, v) -> v.toMap() }
    }

    /** Sans argument : le verrou historique. Avec `<fichier> <id…>` : un verrou séparé pour une admission nouvelle. */
    @JvmStatic fun main(args: Array<String>) {
        val sigs = compute().let { all -> if (args.size > 1) all.filterKeys { it in args.drop(1) } else all }
        val out = if (args.isNotEmpty()) File(dir("src", "test", "resources"), args[0]) else lockFile()
        out.writeText("# Verrou de rendu des postures rédigées admises (AuthoredRenderLock2027Test). Une ligne par image :\n" +
            "# id étape structure nombres somme carrés. Régénérer seulement après une relecture qui admet les images.\n" +
            sigs.flatMap { (id, steps) -> steps.map { (step, s) -> "$id $step ${s.skeleton} ${s.count} ${"%.4f".format(java.util.Locale.ROOT, s.sum)} ${"%.4f".format(java.util.Locale.ROOT, s.squares)}" } }.joinToString("\n") + "\n")
        println("${sigs.size} postures, ${sigs.values.sumOf { it.size }} images → ${out.absolutePath}")
    }
}
