package com.programmesport

import kotlinx.serialization.Serializable

@Serializable
enum class AquaticSkill { ENTRY, BREATHING, FLOATING, RECOVERY, ORIENTATION, CRAWL, ENDURANCE, SUPERVISED_COURSE, OBJECT_TRANSPORT }

/** These are human reports. Device observations remain in the canonical activity/source archive. */
@Serializable
enum class AquaticEvidence { DECLARED, PRACTICED, TEACHER_OBSERVED, TEACHER_VALIDATED }

@Serializable
data class AquaticObservation(
    val skill: AquaticSkill,
    val evidence: AquaticEvidence,
    val at: Long,
    val note: String,
    val teacher: String? = null,
)

/** A preparation is not an activity. Completing it links an existing canonical activity. */
@Serializable
data class AquaticLesson(
    val id: String,
    val skill: AquaticSkill,
    val preparedAt: Long,
    val goal: String,
    val teacherPlanned: Boolean = false,
    val activityId: String? = null,
    val observations: List<AquaticObservation> = emptyList(),
    val version: Int = 1,
)
