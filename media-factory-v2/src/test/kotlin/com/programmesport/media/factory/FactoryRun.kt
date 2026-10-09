package com.programmesport.media.factory

import com.programmesport.ContentPack
import com.programmesport.anatomy.AnatomyV2
import com.programmesport.media.IssueSeverity
import com.programmesport.media.MediaCatalog
import com.programmesport.media.MediaIssue
import com.programmesport.media.MediaLocation
import com.programmesport.media.MediaManifest
import com.programmesport.media.MediaValidator
import com.programmesport.media.SvgSafety
import java.io.File

/**
 * Exécution complète de la fabrique sur les 201 exercices du catalogue :
 * `tools/v2/harness.sh run com.programmesport.media.factory.FactoryRun <poses.json> <sortie> <AAAA-MM-JJ>`.
 * Écrit les SVG, `manifest.json` (validé) et `report.md`. JVM de développement.
 */
object FactoryRun {
    data class Outcome(val bundles: List<IllustrationFactory.Bundle>, val refused: Map<String, PoseQuality.Report>, val issues: List<MediaIssue>, val manifest: MediaManifest, val millis: Long, val sourceCommit: String)

    fun run(posesJson: String, createdOn: String): Outcome {
        val set = WorkStoryboards.parse(posesJson)
        val anatomy = AnatomyV2.default
        val pack = ContentPack.load()
        val factory = IllustrationFactory(anatomy)
        val bundles = mutableListOf<IllustrationFactory.Bundle>()
        val refused = linkedMapOf<String, PoseQuality.Report>()
        val t0 = System.nanoTime()
        pack.exercises.sortedBy { it.id }.forEach { ex ->
            val board = set.boards[ex.id]
            val q = PoseQuality.assess(board, ex.id)
            if (q.level == PoseQuality.Level.INSUFFICIENT) refused[ex.id] = q
            else bundles += factory.produce(IllustrationFactory.Input(board!!, ex.fr, set.sourceCommit, createdOn))
        }
        val millis = (System.nanoTime() - t0) / 1_000_000
        val manifest = MediaManifest(version = "factory-${IllustrationFactory.VERSION}+${set.sourceCommit.take(7)}", assets = bundles.flatMap { it.assets })
        val bytes = bundles.flatMap { it.files }.associate { it.path to it.bytes }
        val validator = MediaValidator(anatomy.taxonomy, pack.exercises.map { it.id }.toSet())
        val issues = validator.validate(manifest) { loc: MediaLocation.Bundled -> bytes[loc.path] } +
            bundles.flatMap { b -> b.files.flatMap { f -> SvgSafety.problems(f.svg).map { MediaIssue(f.path, IssueSeverity.ERROR, "SVG_SAFETY", it) } } }
        return Outcome(bundles, refused, issues, manifest, millis, set.sourceCommit)
    }

    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args[1]); out.mkdirs()
        val o = run(File(args[0]).readText(), args.getOrElse(2) { "2026-10-07" })
        o.bundles.flatMap { it.files }.forEach { f -> File(out, f.path).apply { parentFile.mkdirs(); writeBytes(f.bytes) } }
        File(out, "manifest.json").writeText(MediaCatalog.json.encodeToString(MediaManifest.serializer(), o.manifest))
        File(out, "report.md").writeText(report(o))
        val files = o.bundles.flatMap { it.files }
        println("${o.bundles.size} exercices produits, ${o.refused.size} refusés, ${files.size} SVG, ${o.manifest.assets.size} médias, " +
            "${files.sumOf { it.bytes.size } / 1024} Ko, ${o.millis} ms ; erreurs ${o.issues.count { it.severity == IssueSeverity.ERROR }}, " +
            "avertissements ${o.issues.count { it.severity == IssueSeverity.WARNING }}")
        println(o.bundles.groupingBy { it.quality.level }.eachCount())
    }

    fun report(o: Outcome): String = buildString {
        val byLevel = o.bundles.groupBy { it.quality.level }
        appendLine("# Fabrique d'illustrations V2 — rapport (poses Work `${o.sourceCommit.take(7)}`)")
        appendLine()
        appendLine("Généré par `FactoryRun`. Illustrations **synthétiques, non relues** : aucune n'est présentée comme pédagogiquement validée.")
        appendLine()
        appendLine("| Niveau | Exercices |"); appendLine("| --- | --- |")
        PoseQuality.Level.entries.forEach { l -> appendLine("| ${l.labelFr} | ${if (l == PoseQuality.Level.INSUFFICIENT) o.refused.size else byLevel[l]?.size ?: 0} |") }
        appendLine()
        appendLine("## Poses à reprendre (relecture `POSES_TO_REWORK`)"); appendLine()
        appendLine("| Exercice | Constat mesuré |"); appendLine("| --- | --- |")
        byLevel[PoseQuality.Level.INCONSISTENT].orEmpty().sortedBy { it.exerciseId }.forEach { b ->
            appendLine("| `${b.exerciseId}` | ${b.quality.issues.filter { it.code in setOf("LENGTH_INCONSISTENT", "SIDE_INCONSISTENT", "PROPORTION") }.joinToString(" ; ") { it.messageFr }} |")
        }
        appendLine()
        appendLine("## Proportions variables (produites, à surveiller)"); appendLine()
        appendLine(byLevel[PoseQuality.Level.VARIABLE].orEmpty().sortedBy { it.exerciseId }.joinToString(", ") { "`${it.exerciseId}` (×${"%.2f".format(it.quality.worstRatio)})" })
        appendLine()
        appendLine("## Données insuffisantes (non produites)"); appendLine()
        if (o.refused.isEmpty()) appendLine("Aucune.") else o.refused.forEach { (id, r) -> appendLine("- `$id` : ${r.issues.joinToString { it.messageFr }}") }
        appendLine()
        appendLine("## Matériel cité mais non dessiné (position inconnue)"); appendLine()
        o.bundles.flatMap { b -> b.equipmentNotDrawn.map { it to b.exerciseId } }.groupBy({ it.first }, { it.second }).toSortedMap()
            .forEach { (gear, ids) -> appendLine("- `$gear` (${Equipment.labelFr(gear)}) : ${ids.size} exercice(s) — ${ids.sorted().joinToString(", ") { "`$it`" }}") }
        appendLine()
        appendLine("## Appui non dessiné : la figure peut sembler flotter"); appendLine()
        o.bundles.filter { it.supportNotDrawn.isNotEmpty() }.let { list ->
            appendLine("${list.size} exercices : " + list.joinToString(", ") { "`${it.exerciseId}`" })
        }
        appendLine()
        appendLine("## Maintien ou mouvement non représenté"); appendLine()
        appendLine(o.bundles.filter { b -> b.quality.issues.any { it.code == "STATIC" } }.joinToString(", ") { "`${it.exerciseId}`" }.ifBlank { "Aucun." })
    }
}
