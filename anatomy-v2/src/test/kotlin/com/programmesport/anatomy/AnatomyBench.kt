package com.programmesport.anatomy

import java.io.File

/**
 * Mesures et aperçus du moteur anatomique sur JVM (pas sur Galaxy) :
 *
 *     tools/v2/harness.sh run com.programmesport.anatomy.AnatomyBench <dossier de sortie>
 *
 * Écrit des SVG d'aperçu (surbrillances d'exercices, sélection multi-zone) et imprime les temps.
 */
object AnatomyBench {
    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.firstOrNull() ?: "anatomy-bench").apply { mkdirs() }
        val t0 = System.nanoTime()
        val anatomy = AnatomyV2.load()
        val loadMs = (System.nanoTime() - t0) / 1e6
        // Chargements suivants (classes chaudes) : ce que paie un processus déjà démarré.
        val warm = (1..5).map { val s = System.nanoTime(); AnatomyV2.load(); (System.nanoTime() - s) / 1e6 }

        val tester = anatomy.hitTester(BodyView.ANTERIOR)
        val rnd = java.util.Random(7)
        val points = (1..20_000).map { Point(rnd.nextFloat() * 400f, rnd.nextFloat() * 1000f) }
        repeat(2) { points.forEach { tester.hit(it.x, it.y, Granularity.REGION_FINE, 12f) } }
        val s = System.nanoTime()
        var hits = 0
        points.forEach { if (tester.hit(it.x, it.y, Granularity.REGION_FINE, 12f) != null) hits++ }
        val perHitUs = (System.nanoTime() - s) / 1e3 / points.size

        val samples = listOf("back_squat" to "Squat arrière", "bench" to "Développé couché", "pullup" to "Tractions", "deadlift" to "Soulevé de terre", "run" to "Course facile")
        samples.forEach { (id, label) ->
            val hl = anatomy.highlighter.forExercise(anatomy.exercises[id]!!)
            BodyView.entries.forEach { v ->
                File(out, "exercise-$id-${v.code}.svg").writeText(
                    AnatomySvg.render(anatomy.geometry[v], anatomy.highlighter.paint(v, hl), AnatomySvg.DARK, "$label : muscles sollicités (${v.labelFr})", 360),
                )
            }
        }
        val selection = AnatomySelection.EMPTY
            .toggle(BodySite(StructureId.region("lower_back"), BodySide.MIDLINE))
            .toggle(BodySite(StructureId.region("thigh_back"), BodySide.LEFT))
            .toggle(BodySite(StructureId.region("calf"), BodySide.LEFT))
        File(out, "selection-posterior.svg").writeText(
            AnatomySvg.render(anatomy.geometry[BodyView.POSTERIOR], anatomy.highlighter.paint(BodyView.POSTERIOR, anatomy.highlighter.forSelection(selection, HighlightRole.SYMPTOM_ACTIVE)), AnatomySvg.LIGHT, selection.describeFr(anatomy.taxonomy), 360),
        )
        println("chargement à froid : %.1f ms ; à chaud : %.1f ms (médiane)".format(loadMs, warm.sorted()[2]))
        println("test de toucher : %.1f µs par appel (%d touchers, %d sur le corps)".format(perHitUs, points.size, hits))
        println("formes : face ${anatomy.geometry[BodyView.ANTERIOR].shapes.size}, dos ${anatomy.geometry[BodyView.POSTERIOR].shapes.size}")
    }
}
