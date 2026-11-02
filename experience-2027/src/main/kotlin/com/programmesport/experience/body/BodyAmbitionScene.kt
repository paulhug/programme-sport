package com.programmesport.experience.body

import com.programmesport.*
import com.programmesport.anatomy.AnatomyTaxonomy
import com.programmesport.anatomy.LegacyBodyBridge

/** Presentation metadata only. No transfer of a measurement between capacities or regions. */
object BodyAmbitionLocations {
    const val authority = "C0 ontology 1.1 approved · blob 6056ec5ac0599c63aee3e42230d9717b1790d33e"
    private val locations = mapOf(
        "muscle.pull_strength" to listOf("epaule", "coude"),
        "muscle.push_strength" to listOf("epaule", "coude"),
        "muscle.squat_strength" to listOf("hanche", "genou"),
        "muscle.hinge_strength" to listOf("hanche", "dos"),
        "muscle.carry_strength" to listOf("poignet", "epaule"),
        "muscle.core_stability" to listOf("dos", "hanche"),
        "muscle.grip_strength" to listOf("poignet"),
        "muscle.grip_endurance" to listOf("poignet"),
        "mechanics.hip_mobility" to listOf("hanche"),
        "mechanics.shoulder_mobility" to listOf("epaule"),
        "mechanics.ankle_mobility" to listOf("cheville"),
        "mechanics.thoracic_mobility" to listOf("dos"),
        "mechanics.joint_stability" to listOf("cheville", "genou", "hanche", "epaule", "coude", "poignet"),
        "mechanics.balance" to listOf("cheville", "hanche"),
        "mechanics.proprioception" to listOf("cheville", "genou", "hanche", "epaule", "coude", "poignet"),
    )

    fun regions(capacityId: String, taxonomy: AnatomyTaxonomy): Set<String> = locations[capacityId].orEmpty()
        .flatMap { LegacyBodyBridge.fromLegacy(taxonomy, it, "central").selection.sites }
        .map { taxonomy.broadRegionOf(it.structure).value }.toSet()
}

enum class BodyAmbitionMark { DEMONSTRATED, ESTIMATED, UNKNOWN }

data class BodyAmbitionDemand(
    val id: String,
    val labelFr: String,
    val selection: CapacitySelection,
    val regions: Set<String>,
    /** The entire original C3 reading, including sources, conditions and undecided validity. */
    val proof: CandidateCapacityState?,
) {
    val displayLabelFr: String get() = labelFr + when (selection.capacityId to selection.facets["axis"]) {
        ("mechanics.hip_mobility" to "abduction") -> " · Facial"
        ("mechanics.hip_mobility" to "flexion") -> " · Antéro-postérieur"
        else -> ""
    }
    val mark: BodyAmbitionMark get() = when {
        proof?.comparison != CapacityComparison.EXACT || proof.freshness != CapacityFreshness.CURRENT_BY_RULE -> BodyAmbitionMark.UNKNOWN
        proof.nature == CapacityNature.MEASUREMENT && proof.value != null -> BodyAmbitionMark.DEMONSTRATED
        proof.nature == CapacityNature.ESTIMATION && proof.value != null -> BodyAmbitionMark.ESTIMATED
        else -> BodyAmbitionMark.UNKNOWN
    }
}

data class BodyAmbitionGoal(val id: String, val nameFr: String, val tintOrdinal: Int?,
    val demands: List<BodyAmbitionDemand>, val unavailableFr: String? = null)

data class BodyAmbitionScene(val canonicalRevision: String, val at: Long, val zoneId: String,
    val goals: List<BodyAmbitionGoal>) {
    val titleFr: String get() = "Exigences de tes ambitions · ce n'est pas une mesure de ton corps"
    fun filtered(goalId: String?): List<BodyAmbitionGoal> = if (goalId == null) goals else goals.filter { it.id == goalId }
    fun inRegion(region: String, goalId: String?): List<Pair<BodyAmbitionGoal, BodyAmbitionDemand>> =
        filtered(goalId).flatMap { goal -> goal.demands.filter { region in it.regions }.map { goal to it } }
    /** No weighted body score: all requirements currently have the same importance. */
    fun regionMarks(goalId: String?): Map<String, BodyAmbitionMark> = filtered(goalId).flatMap { it.demands }
        .flatMap { demand -> demand.regions.map { it to demand.mark } }.groupBy({ it.first }, { it.second })
        .mapValues { (_, marks) -> when {
            marks.all { it == BodyAmbitionMark.DEMONSTRATED } -> BodyAmbitionMark.DEMONSTRATED
            marks.all { it != BodyAmbitionMark.UNKNOWN } -> BodyAmbitionMark.ESTIMATED
            else -> BodyAmbitionMark.UNKNOWN
        } }
}
