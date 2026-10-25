package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * Contrôle de compatibilité au pixel près sur des postures HORS dépôt (livraisons d'une autre branche, par exemple les
 * neuf postures L-CL-36 de Grokbot avant leur intégration par Codex). Sans `AUTHORED_COMPAT_DIR`, ce test ne fait rien.
 *
 *   AUTHORED_COMPAT_DIR=<dossier de specs> [AUTHORED_COMPAT_WRITE=1] ./gradlew :exercise-visual-2027:test --tests '*AuthoredCompatProbe2027Test*'
 *
 * Écrit (ou compare) `<dossier>/pixel-baseline.txt` : SHA-256 du SVG de chaque étape et vignette, thèmes clair et sombre.
 */
class AuthoredCompatProbe2027Test {
    @Test fun externalPosturesRenderByteForByteAsTheirBaseline() {
        val dir = System.getenv("AUTHORED_COMPAT_DIR")?.let(::File) ?: return
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val sha = { s: String -> MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) } }
        val now = sortedMapOf<String, String>()
        for (theme in AnatomyTheme.entries) {
            val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(theme))
            dir.listFiles { f -> f.extension == "json" }.orEmpty().sortedBy { it.name }.forEach { file ->
                val spec = AuthoredPose2027.parse(file.readText()) { File(dir, AuthoredPose2027.specPath(it)).takeIf { f -> f.exists() }?.readText() }
                val figure = AuthoredPose2027.build(spec)
                val steps = spec.sequence?.size ?: spec.frames.size
                for (i in 0 until steps) {
                    val s = AuthoredPose2027.scene(visual, painter, figure, spec.id, theme, i, thumbnail = false)
                    now["${spec.id}/${theme.name.lowercase()}/step-$i"] = sha(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 640, 480, spec.id))
                }
                val s = AuthoredPose2027.scene(visual, painter, figure, spec.id, theme, 1.coerceAtMost(steps - 1), thumbnail = true)
                now["${spec.id}/${theme.name.lowercase()}/thumb"] = sha(AnatomySvg2027.ops(listOf(s.ops), listOf(0f to 0f), s.viewBox, s.background, 320, 320, spec.id))
            }
        }
        val file = File(dir, "pixel-baseline.txt")
        if (System.getenv("AUTHORED_COMPAT_WRITE") == "1") file.writeText(now.entries.joinToString("\n") { "${it.key} ${it.value}" } + "\n")
        val baseline = file.readLines().filter { it.isNotBlank() }.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        val changed = (baseline.keys + now.keys).filter { baseline[it] != now[it] }.sorted()
        assertTrue("images différentes de la référence : $changed", changed.isEmpty())
    }
}
