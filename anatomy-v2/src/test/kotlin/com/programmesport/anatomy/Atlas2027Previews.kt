package com.programmesport.anatomy

import java.io.File

/**
 * Planches d'aperçu de l'atlas 2027, écrites par le moteur Kotlin lui-même (ce que Compose
 * dessinerait) : `tools/v2/harness.sh run com.programmesport.anatomy.Atlas2027Previews <dossier>`,
 * puis `node tools/v2/render_svg.js` pour les PNG. JVM de développement.
 */
object Atlas2027Previews {
    @JvmStatic
    fun main(args: Array<String>) {
        val out = File(args.getOrElse(0) { "tools/v2/.out/atlas2027" }).apply { mkdirs() }
        val anatomy = AnatomyV2.default
        val t0 = System.nanoTime()
        val atlas = AnatomyAtlas2027.load(anatomy.taxonomy)
        val loadMs = (System.nanoTime() - t0) / 1e6
        val r = AnatomyRenderer2027(anatomy.taxonomy, atlas)
        fun m(id: String) = StructureId.muscle(id)
        val bench = listOf(
            Highlight(m("pectoralis_major"), role = HighlightRole.PRIMARY),
            Highlight(m("deltoid_anterior"), role = HighlightRole.SECONDARY, intensity = 0.75f),
            Highlight(m("triceps_brachii"), role = HighlightRole.SECONDARY, intensity = 0.75f),
            Highlight(m("serratus_anterior"), role = HighlightRole.STABILIZER, intensity = 0.5f),
        )
        val pull = listOf(
            Highlight(m("latissimus_dorsi"), role = HighlightRole.PRIMARY),
            Highlight(m("teres_major"), role = HighlightRole.SECONDARY, intensity = 0.8f),
            Highlight(m("trapezius_lower"), role = HighlightRole.SECONDARY, intensity = 0.7f),
            Highlight(m("trapezius_middle"), role = HighlightRole.SECONDARY, intensity = 0.7f),
            Highlight(m("rhomboids"), role = HighlightRole.SECONDARY, intensity = 0.7f),
            Highlight(m("deltoid_posterior"), role = HighlightRole.SECONDARY, intensity = 0.6f),
            Highlight(m("forearm_extensors"), role = HighlightRole.STABILIZER, intensity = 0.5f),
        )
        val pain = listOf(
            Highlight(StructureId.region("knee_front"), setOf(BodySide.RIGHT), HighlightRole.SYMPTOM_ACTIVE),
            Highlight(m("vastus_lateralis"), setOf(BodySide.RIGHT), HighlightRole.SELECTED),
        )
        fun sheet(name: String, scenes: List<AnatomyScene>, title: String) {
            val offsets = scenes.indices.map { (it * 420f) to 0f }
            File(out, "$name.svg").writeText(AnatomySvg2027.group(scenes, offsets, 420 * scenes.size - 20, 1000, title))
        }
        var renders = 0
        val t1 = System.nanoTime()
        for (theme in AnatomyTheme.entries) {
            val k = theme.name.lowercase()
            sheet("body-$k", listOf(r.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, theme), r.render(BodyView.POSTERIOR, AnatomyLayerMode.MUSCLES, theme)), "Carte musculaire face et dos")
            sheet("exercise-$k", listOf(r.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, theme, bench), r.render(BodyView.POSTERIOR, AnatomyLayerMode.MUSCLES, theme, pull)), "Développé couché et traction")
            sheet("modes-$k", listOf(
                r.render(BodyView.ANTERIOR, AnatomyLayerMode.BODY, theme, pain),
                r.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, theme, pain),
                r.render(BodyView.POSTERIOR, AnatomyLayerMode.JOINTS, theme, listOf(Highlight(StructureId.joint("lumbar_spine"), role = HighlightRole.SELECTED))),
            ), "Corps, muscles, articulations")
            renders += 7
        }
        val renderMs = (System.nanoTime() - t1) / 1e6 / renders
        val ops = r.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, AnatomyTheme.DARK, bench).ops.size
        repeat(30) { r.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, AnatomyTheme.DARK, bench) }
        val t2 = System.nanoTime()
        repeat(100) { r.render(BodyView.ANTERIOR, AnatomyLayerMode.MUSCLES, AnatomyTheme.DARK, bench) }
        val warm = (System.nanoTime() - t2) / 1e6 / 100
        val hit = atlas.hitGeometry(AnatomyLayerMode.MUSCLES)
        val tester = AnatomyHitTester(anatomy.taxonomy, hit[BodyView.ANTERIOR])
        repeat(2000) { tester.hit(150f + it % 100, 300f + it % 400, Granularity.STRUCTURE, 8f) }
        val t3 = System.nanoTime()
        repeat(10_000) { tester.hit(150f + it % 100, 300f + it % 400, Granularity.STRUCTURE, 8f) }
        val hitUs = (System.nanoTime() - t3) / 1e3 / 10_000
        println("atlas ${atlas.version} : chargement %.0f ms (à froid), rendu %.1f ms/scène à froid, %.2f ms à chaud, toucher %.1f µs, %d opérations (face, développé couché)".format(loadMs, renderMs, warm, hitUs, ops))
    }
}
