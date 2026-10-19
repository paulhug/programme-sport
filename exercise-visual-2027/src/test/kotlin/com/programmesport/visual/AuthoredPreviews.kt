package com.programmesport.visual

import com.programmesport.anatomy.AnatomyPalette2027
import com.programmesport.anatomy.AnatomySvg2027
import com.programmesport.anatomy.AnatomyTheme
import com.programmesport.anatomy.AnatomyV2
import java.io.File

/**
 * Aperçus des postures rédigées (L-CL-22), sans Android ni recompilation :
 *   tools/v2/harness.sh run com.programmesport.visual.AuthoredPreviews <dossier des specs> <sortie> [id…]
 * Écrit, par exercice, `step-<i>.svg` (chaque étape de la fiche, le départ en fantôme), `thumb.svg` (vignette) et
 * `report.json` (limites, appuis qui flottent, parties dans le sol, angles par image). Puis :
 *   node tools/v2/render_svgs.js <sortie>
 * Un rapport vide ne valide rien : la revue visuelle de chaque étape décide.
 */
object AuthoredPreviews {
    @JvmStatic fun main(args: Array<String>) {
        val specs = File(args[0]); val out = File(args[1]).apply { mkdirs() }
        val wanted = args.drop(2).toSet()
        val a = AnatomyV2.default
        val visual = ExerciseVisual2027(a.taxonomy, a.exercises)
        val painter = FigurePainter(a.taxonomy, AnatomyPalette2027.of(AnatomyTheme.LIGHT))
        val files = specs.listFiles { f -> f.extension == "json" && f.name != "index.json" }.orEmpty().sortedBy { it.name }
        var n = 0
        for (file in files) {
            val id = file.nameWithoutExtension
            if (wanted.isNotEmpty() && id !in wanted) continue
            val dir = File(out, id).apply { mkdirs() }
            val report = StringBuilder()
            try {
                val load = { parent: String -> File(specs, AuthoredPose2027.specPath(parent)).takeIf { f -> f.exists() }?.readText() }
                val resolved = AuthoredWorld2027.resolve(file.readText(), load)
                val spec = AuthoredWorld2027.decode(resolved)
                require(spec.id == id) { "id « ${spec.id} » ≠ nom de fichier « $id »" }
                val figure = AuthoredPose2027.build(spec)
                val steps = spec.sequence?.size ?: spec.frames.size
                for (i in 0 until steps) {
                    val scene = AuthoredPose2027.scene(visual, painter, figure, id, AnatomyTheme.LIGHT, i, thumbnail = false)
                    File(dir, "step-$i.svg").writeText(AnatomySvg2027.ops(listOf(scene.ops), listOf(0f to 0f), scene.viewBox, scene.background, 640, 480, id))
                }
                val thumb = AuthoredPose2027.scene(visual, painter, figure, id, AnatomyTheme.LIGHT, 1.coerceAtMost(steps - 1), thumbnail = true)
                File(dir, "thumb.svg").writeText(AnatomySvg2027.ops(listOf(thumb.ops), listOf(0f to 0f), thumb.viewBox, thumb.background, 320, 320, id))
                report.append("{\"id\":\"$id\",\"steps\":$steps,\"issues\":[")
                report.append(figure.issues.joinToString(",") { "{\"frame\":${it.frame},\"code\":\"${it.code}\",\"blocking\":${it.blocking},\"detail\":\"${AnatomySvg2027.escape(it.detailFr)}\"}" })
                val trunks = AuthoredPose2027.solvedTrunks(spec)
                report.append("],\"checks\":[")
                report.append(AuthoredChecks2027.measures(figure).joinToString(",") { (ch, i, v) -> "{\"frame\":$i,\"cue\":\"${AnatomySvg2027.escape(ch.cueFr)}\",\"kind\":\"${ch.kind}\",\"value\":${v ?: "null"},\"min\":${ch.min ?: "null"},\"max\":${ch.max ?: "null"}}" })
                report.append("],\"frames\":[")
                report.append(figure.poses.mapIndexed { i, p ->
                    val k = Near.entries.joinToString(",") { s -> "\"knee_${s.name.lowercase()}\":${p.jointAngle(Joint.KNEE, s).toInt()},\"elbow_${s.name.lowercase()}\":${p.jointAngle(Joint.ELBOW, s).toInt()}" }
                    "{\"frame\":$i,\"trunk\":${trunks[i]},$k}"
                }.joinToString(","))
                report.append("]}")
                val freeFr = spec.frames.indices.filter { spec.frames[it].free.isNotEmpty() }.joinToString("") { i ->
                    "\n  · image $i, angles ajustés : " + spec.frames[i].free.map { it.substringBefore(':') }.joinToString(", ") { n ->
                        "$n ${AuthoredWorld2027.specAngle(n, spec.frames[i])?.toInt()}→${figure.solved.getOrNull(i)?.let { AuthoredWorld2027.specAngle(n, it) }?.let { "%.1f".format(it) }}°" }
                }
                // Angles libres résolus : la spec à livrer, en angles explicites (aucune résolution dans l'app).
                if (spec.frames.any { it.free.isNotEmpty() || it.solveTrunk } || spec.family != null) File(dir, "solved.json").writeText(AuthoredSolved.write(resolved, figure))
                val checksFr = AuthoredChecks2027.measures(figure).joinToString("") { (ch, i, v) ->
                    "\n  ✓ image $i « ${ch.cueFr} » ${ch.kind} ${ch.subject}${ch.reference?.let { "/$it" } ?: ""} = ${v?.let { "%.1f".format(it) } ?: "non mesurable"} (bornes ${ch.min ?: "−∞"} ; ${ch.max ?: "+∞"})" }
                println("$id : ${steps} étapes, ${figure.issues.size} écart(s), tronc ${trunks.joinToString(" / ") { "${it}°" }}" + freeFr + checksFr + figure.issues.joinToString("") { "\n  - [${it.code}] image ${it.frame} : ${it.detailFr}" })
            } catch (e: Exception) {
                report.setLength(0)
                report.append("{\"id\":\"$id\",\"error\":\"${AnatomySvg2027.escape(e.message ?: e.toString())}\"}")
                println("$id : ERREUR ${e.message}")
            }
            File(dir, "report.json").writeText(report.toString())
            n++
        }
        println("$n spec(s) → ${out.absolutePath}")
    }
}
