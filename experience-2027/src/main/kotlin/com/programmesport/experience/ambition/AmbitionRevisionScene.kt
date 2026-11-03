package com.programmesport.experience.ambition

/** A held path is a dated, explicitly adopted document. It is never relabelled as today's calculation. */
enum class AmbitionRevisionStage { NO_HELD_PATH, CURRENT, PROPOSAL, SAFETY_HOLD, UNAVAILABLE }

data class AmbitionRevisionCauseScene(val messageFr: String, val observedAtFr: String?,
    val sourceLabelsFr: List<String>)

data class AmbitionPathVersionScene(val labelFr: String, val calculatedAtFr: String,
    val sealFr: String, val chapters: List<ChapterBand>, val sessions: List<SessionScene>,
    val limitsFr: List<String>)

data class AmbitionRevisionHistoryScene(val at: Long, val atFr: String,
    val causeFr: String, val decisionFr: String, val sourceLabelsFr: List<String> = emptyList())

/** Immutable presentation only. Decision reviews, permits and canonical writes belong to the host/repository. */
data class AmbitionRevisionScene(val goalId: String, val titleFr: String,
    val stage: AmbitionRevisionStage, val statusFr: String,
    val held: AmbitionPathVersionScene?, val proposed: AmbitionPathVersionScene?,
    val causes: List<AmbitionRevisionCauseScene>, val changesFr: List<String>,
    val history: List<AmbitionRevisionHistoryScene>, val canPrepareAdoption: Boolean,
    val canPrepareKeep: Boolean, val noticeFr: String?, val limitsFr: List<String>,
    val canPrepareReconfirmation: Boolean = false) {
    val writes: Boolean get() = false
}

/** CW047 wording only; canonical decisions and historical scene content remain intact. */
object AmbitionRevisionPresentation {
    fun text(value: String): String = when (value) {
        "L'ambition est enregistrée ; aucun document de chemin n'a encore été adopté." -> "Tu n'as pas encore adopté de chemin pour cette ambition."
        "Le contenu du chemin reste inchangé ; une reconfirmation volontaire avec les faits relus est possible." -> "Ton chemin n'a pas besoin de changer. Tu peux le relire et le confirmer."
        "Le chemin adopté est conservé ; aucune nouvelle décision n'est proposée depuis les faits relus." -> "Ton chemin n'a pas besoin de changer : rien de nouveau ne le justifie."
        "De nouveaux faits justifient de comparer le chemin adopté à une proposition actuelle." -> "Ton chemin pourrait changer : compare-le à la proposition. Rien ne bouge sans ta validation."
        "Une douleur ou restriction active suspend immédiatement les candidates incompatibles." -> "Par sécurité, les séances concernées sont suspendues tant que la douleur est là."
        "Le moteur ne fournit pas de révision admissible depuis les références actuelles." -> "Je ne peux pas réviser ce chemin pour l'instant."
        "Chemin adopté · document conservé" -> "Ton chemin adopté"
        "Même contenu · contexte actuel à confirmer" -> "Même chemin, à confirmer"
        "Proposition calculée avec les faits actuels" -> "Proposition d'après ton journal actuel"
        else -> AmbitionDisplayText.text(value)
    }
}
