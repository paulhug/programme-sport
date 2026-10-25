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

/**
 * Non-régression au pixel près des postures rédigées (vues et tronc courbé, 25 octobre 2026).
 *
 * Les champs ajoutés au format ([AuthoredSpec.view], [FrameSpec.lumbar], [FrameSpec.thoracic], [LimbSpec.hipAbduction]…)
 * sont tous optionnels : une posture qui ne les écrit pas doit se dessiner EXACTEMENT comme avant. Le verrou de rendu
 * ([AuthoredRenderLock2027Test]) tolère un arrondi ; celui-ci non : l'empreinte SHA-256 du SVG complet de chaque étape
 * et de chaque vignette, en thème clair et en thème sombre, est comparée octet pour octet à celle calculée avec le
 * moteur d'avant l'extension (`authored-pixel-baseline.txt`). Un SVG identique octet pour octet donne la même image
 * au pixel près, quel que soit le moteur de rendu.
 *
 * Régénérer seulement si une relecture admet un changement de rendu :
 *   WRITE_PIXEL_BASELINE=1 ./gradlew :exercise-visual-2027:test --tests '*AuthoredPixelLock2027Test*'
 */
class AuthoredPixelLock2027Test {

    @Test fun every174PostureRendersByteForByteAsBeforeTheExtension() {
        val now = AuthoredPixelLock2027.compute()
        if (System.getenv("WRITE_PIXEL_BASELINE") == "1") AuthoredPixelLock2027.write(now)
        val baseline = AuthoredPixelLock2027.read()
        assertEquals("174 postures", 174, baseline.keys.map { it.substringBefore('/') }.toSet().size)
        // L-CL-36 ajoute des postures (vues face/flanc) hors baseline historique ; elles sont verrouillées
        // par authored-render-lock-lcl36.json. Le pixel-lock ne compare que les 174 historiques.
        val nowBaseline = now.filterKeys { it in baseline }
        assertEquals("images historiques du dépôt et images de référence", baseline.keys, nowBaseline.keys)
        val changed = nowBaseline.filter { (k, v) -> baseline[k] != v }.keys.sorted()
        assertTrue("images historiques modifiées au pixel près : $changed", changed.isEmpty())
    }
}

object AuthoredPixelLock2027 {
    private fun dir(vararg path: String) = File(path.joinToString("/")).takeIf { it.exists() } ?: File("exercise-visual-2027/" + path.joinToString("/"))
    private fun sha(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** « id/thème/étape » → SHA-256 du SVG, pour chaque posture du dépôt. */
    fun compute(): Map<String, String> {
        val specs = dir("src", "main", "resources", "poses2027")
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val out = sortedMapOf<String, String>()
        for (theme in listOf(AnatomyTheme.LIGHT, AnatomyTheme.DARK)) {
            val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme))
            val t = theme.name.lowercase()
            specs.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.forEach { file ->
                val spec = AuthoredPose2027.parse(file.readText()) { File(specs, AuthoredPose2027.specPath(it)).takeIf { f -> f.exists() }?.readText() }
                val figure = AuthoredPose2027.build(spec)
                val steps = spec.sequence?.size ?: spec.frames.size
                for (i in 0 until steps) {
                    val s = AuthoredPose2027.scene(visual, painter, figure, spec.id, theme, i, thumbnail = false)
                    out["${spec.id}/$t/step-$i"] = sha(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, spec.id))
                }
                val s = AuthoredPose2027.scene(visual, painter, figure, spec.id, theme, 1.coerceAtMost(steps - 1), thumbnail = true)
                out["${spec.id}/$t/thumb"] = sha(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 320, 320, spec.id))
            }
        }
        return out
    }

    private fun file() = File(dir("src", "test", "resources"), "authored-pixel-baseline.txt")

    fun read(): Map<String, String> = file().readLines().filter { it.isNotBlank() && !it.startsWith("#") }
        .associate { it.substringBefore(' ') to it.substringAfter(' ') }

    fun write(sigs: Map<String, String>) = file().writeText(
        "# SHA-256 du SVG de chaque étape et vignette des postures rédigées, thèmes clair et sombre (AuthoredPixelLock2027Test).\n" +
            "# Calculé avec le moteur d'avant les vues de face, de dos, de flanc et le tronc courbé. Ne régénérer qu'après relecture.\n" +
            sigs.entries.joinToString("\n") { "${it.key} ${it.value}" } + "\n")
}
