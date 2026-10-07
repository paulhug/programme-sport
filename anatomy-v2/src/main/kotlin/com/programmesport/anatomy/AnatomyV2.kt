package com.programmesport.anatomy

/**
 * Point d'entrée du moteur anatomique V2. Chargement unique, données immuables, thread-safe.
 *
 * ```
 * val anatomy = AnatomyV2.default                 // hors fil principal la première fois
 * val hit = anatomy.hitTester(BodyView.POSTERIOR).hit(x, y, Granularity.REGION_FINE, tolerance = 12f)
 * val selection = AnatomySelection.EMPTY.toggle(hit!!.site)
 * val paints = anatomy.highlighter.paint(BodyView.ANTERIOR, anatomy.highlighter.forSelection(selection))
 * ```
 */
class AnatomyV2(
    val taxonomy: AnatomyTaxonomy,
    val geometry: AnatomyGeometry,
    val exercises: ExerciseAnatomyCatalog,
) {
    val highlighter = AnatomyHighlighter(taxonomy, geometry)
    val lexicon by lazy { AnatomyLexicon(taxonomy) }
    private val testers = BodyView.entries.associateWith { AnatomyHitTester(taxonomy, geometry[it]) }

    fun hitTester(view: BodyView): AnatomyHitTester = testers.getValue(view)

    companion object {
        /** Chargé à la première demande ; quelques dizaines de millisecondes sur JVM. */
        val default: AnatomyV2 by lazy { load() }

        fun load(): AnatomyV2 {
            val taxonomy = AnatomyTaxonomy(AnatomyCatalogV2.structures)
            return AnatomyV2(taxonomy, AnatomyGeometry.load(taxonomy), ExerciseAnatomyCatalog(taxonomy, ExerciseAnatomyCatalogV2.entries))
        }
    }
}
