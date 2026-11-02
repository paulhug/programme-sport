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
