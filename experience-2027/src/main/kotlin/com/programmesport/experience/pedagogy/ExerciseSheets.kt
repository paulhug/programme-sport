package com.programmesport.experience.pedagogy

import com.programmesport.Exercise

/**
 * La fiche d'exercice 2027, une seule structure pour tout le catalogue : le meilleur contenu
 * disponible (fiche essentielle, sinon technique du catalogue), toujours dans le même ordre, avec
 * son niveau et sa provenance dits. Le guide complet ajoute l'explorateur illustré au-dessus.
 */
data class SheetError(val errorFr: String, val fixFr: String?)

data class ExerciseSheetScene(
    val tier: PedagogyTier,
    val tierFr: String,
    val provenanceFr: String,
    val purposeFr: String?,
    val setup: List<String>,
    val execution: List<String>,
    val keyPoints: List<String>,
    val breathingFr: String,
    val countingFr: String?,
    val tempoFr: String?,
    val errors: List<SheetError>,
    val feelFr: String?,
    val stopFr: String,
    val easierFr: String,
    val harderFr: String?,
    /** Geste à apprendre accompagné : dit en tête de fiche, quel que soit le niveau. */
    val coachedFr: String? = null,
) {
    val doseNoteFr = "Séries, répétitions, charges, allures et repos : ceux de votre séance, jamais ceux d’une fiche."
}

object ExerciseSheets {
    private const val FULL_PROVENANCE =
        "Guide complet 2027 : consignes ancrées sur une posture dessinée et contrôlée ; synthèse non relue par un professionnel."
    private const val CATALOGUE_PROVENANCE = "Fiche du catalogue : repères généraux, en attente d’une fiche essentielle."
    const val COACHED_FR = "Geste technique : apprenez-le d’abord avec une personne qualifiée, à vide ou très léger, avant de le charger ou de le chronométrer."

    /** Le catalogue demande un apprentissage accompagné pour ce geste. */
    fun catalogueAsksCoaching(e: Exercise) = "accompagné" in e.technique.progression || "accompagné" in e.technique.easier

    fun of(e: Exercise, essential: EssentialGuide?, hasFullGuide: Boolean): ExerciseSheetScene {
        val tier = when { hasFullGuide -> PedagogyTier.FULL; essential != null -> PedagogyTier.ESSENTIAL; else -> PedagogyTier.CATALOGUE }
        val t = e.technique
        val provenance = when (tier) {
            PedagogyTier.FULL -> FULL_PROVENANCE
            PedagogyTier.ESSENTIAL -> essential!!.provenance
            PedagogyTier.CATALOGUE -> CATALOGUE_PROVENANCE
        }
        val coached = COACHED_FR.takeIf { essential?.coached == true || catalogueAsksCoaching(e) }
        if (essential != null) return ExerciseSheetScene(
            tier, tier.labelFr, provenance, essential.purposeFr, essential.setup, essential.execution, essential.keyPoints,
            essential.breathingFr, t.counting.takeIf { it.isNotBlank() }, essential.tempoFr,
            essential.errors.map { SheetError(it.errorFr, it.fixFr) }, essential.feelFr, essential.stopFr, essential.easierFr, essential.harderFr, coached,
        )
        return ExerciseSheetScene(
            tier, tier.labelFr, provenance, null,
            listOf(t.setup).filter { it.isNotBlank() },
            t.steps.ifEmpty { listOf(t.execution) }.filter { it.isNotBlank() },
            t.checks,
            t.breathing, t.counting.takeIf { it.isNotBlank() }, null,
            // Le catalogue dit l'erreur sans toujours la correction : on ne l'invente pas.
            sentences(t.errors).filterNot { it in t.checks }.ifEmpty { if (t.checks.isEmpty()) sentences(t.errors) else emptyList() }.map { SheetError(it, null) },
            null, t.safety, t.easier, t.progression.takeIf { it.isNotBlank() }, coached,
        )
    }

    private fun sentences(text: String): List<String> =
        text.split(Regex("(?<=[.!?])\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
}
