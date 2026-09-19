package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
enum class TrajectoryAppreciation(val label: String) {
    EN_AVANCE("En avance"),
    CONFORME("Conforme"),
    MARGE_FAIBLE("Marge faible"),
    INSUFFISANTE("Trajectoire actuellement insuffisante"),
    DONNEES_INSUFFISANTES("Données insuffisantes");

    val isPositive: Boolean get() = this == EN_AVANCE || this == CONFORME
}

@Serializable
enum class RoadmapConfidence(val label: String) {
    HIGH("Forte"),
    MEDIUM("Moyenne"),
    INDICATIVE("Indicative")
}

@Serializable
enum class QualityStatus(val label: String) {
    PROGRESSING("En progression"),
    STAGNATING("En stagnation"),
    LIMITING("Facteur limitant")
}

@Serializable
data class RoadmapQualityImpact(
    val qualityId: String,
    val qualityName: String,
    val status: QualityStatus,
    val explanation: String,
)

@Serializable
data class RoadmapStartingPoint(
    val metric: String,
    val value: Double?,
    val unit: String,
    val at: Long?,
    val fresh: Boolean,
    val sourceLabel: String,
    val notes: String? = null,
)

@Serializable
data class RoadmapTarget(
    val metric: String,
    val value: Double?,
    val unit: String,
    val description: String,
)

@Serializable
data class RoadmapMilestone(
    val id: String,
    val title: String,
    val targetValue: Double?,
    val unit: String,
    val targetDate: Long? = null,
    val achieved: Boolean = false,
    val achievedAt: Long? = null,
    val achievedValue: Double? = null,
    val benchmarkReference: String? = null,
    val criteria: String,
)

@Serializable
enum class ChapterStatus(val label: String) {
    COMPLETED("Validée"),
    CURRENT("Phase actuelle"),
    UPCOMING("À venir")
}

@Serializable
data class RoadmapChapter(
    val id: String,
    val order: Int,
    val title: String,
    val objective: String,
    val sessionFamilies: List<String>,
    val entryPrerequisites: List<String>,
    val exitCriteria: List<String>,
    val milestones: List<RoadmapMilestone>,
    val estimatedDurationRange: String,
    val confidence: RoadmapConfidence,
    val status: ChapterStatus = ChapterStatus.UPCOMING,
)

@Serializable
data class RoadmapProbableSession(
    val id: String,
    val planId: String,
    val title: String,
    val sport: String,
    val stability: String,
    val estimatedMinutes: Int,
    val reasons: List<String>,
    val primaryQualities: List<String>,
    val intensity: String,
)

@Serializable
data class RoadmapRevision(
    val recorded: Long,
    val reason: String,
    val changeDescription: String,
)

@Serializable
data class AdaptiveRoadmap(
    val id: String,
    val entityId: String,
    val kind: String,
    val title: String,
    val startingPoint: RoadmapStartingPoint,
    val target: RoadmapTarget,
    val deadline: Long?,
    val priority: ProgrammingPriority,
    val missingOrUnreliableData: List<String>,
    val chapters: List<RoadmapChapter>,
    val currentChapterIndex: Int,
    val nextMilestone: RoadmapMilestone?,
    val upcomingProbableSessions: List<RoadmapProbableSession>,
    val risksAndBlockers: List<String>,
    val trajectoryAppreciation: TrajectoryAppreciation,
    val trajectoryExplanation: String,
    val qualitiesStatus: List<RoadmapQualityImpact>,
    val revisions: List<RoadmapRevision> = emptyList(),
    val canAdvanceMilestone: Boolean = false,
    val generatedAt: Long,
)
