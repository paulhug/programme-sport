package com.programmesport.chemin.c4.reception

import com.programmesport.chemin.Qualification.Disposition
import com.programmesport.chemin.c4.*

/** Selective reception of Claude 62e5f5bc's independent structural verifier.
 * Coverage is checked against the admitted D12 methods, never Claude's prefix table.
 * This read-only critic complements PathPrescriptionCritic; it neither places nor repairs plans.
 */
object PathStructureCritic {
    data class Finding(val code: String, val textFr: String)

    fun check(project: PathProject, facts: PathFacts): List<Finding> = buildList {
        fun reject(code: String, reason: String) { add(Finding(code, reason)) }
        if (project.at != facts.at || project.canonicalRevision != facts.canonicalRevision ||
            project.capacities.at != facts.at || project.capacities.canonicalRevision != facts.canonicalRevision)
            reject("SNAPSHOT", "Projet, capacités et faits doivent porter le même instantané canonique.")
        val requirements = project.requirements
        val ids = requirements.map { it.id }.toSet()
        if (ids.size != requirements.size) reject("REQUIREMENT_DUPLICATE", "Les exigences doivent avoir des identifiants uniques.")
        if (requirements.any { it.ambitionIndex !in project.ambitions.indices })
            reject("REQUIREMENT_AMBITION", "Une exigence ne désigne aucune ambition du projet.")
        val canonicalRequirements = runCatching { CheminProjector.requirements(project.ambitions, facts.pack,
            requirements.associate { it.id to it.selection }) }.getOrNull()
        if (canonicalRequirements == null || canonicalRequirements.toSet() != requirements.toSet())
            reject("REQUIREMENT_SET", "Les exigences C2, leurs cibles et leur importance doivent être conservées intégralement.")
        val offers = if ("RECORD_BOUND_EXCEEDED" in project.capacities.limits) emptyList()
            else PathMethods.evaluate(requirements, facts)
        val allowed = requirements.map { req ->
            val matching = CheminProjector.coverageOffers(req, offers.filter { it.method?.let(PathMethods::admits) == true }, requirements)
            val expectedSeal = if (CheminProjector.componentSupervision(req, project.ambitions)) PathSeal.ACCOMPANIED else
                matching.minByOrNull { rank(it.seal) }?.seal ?: PathSeal.OUT_OF_SCOPE
            val rows = project.coverage.filter { it.requirement.id == req.id }
            if (rows.isEmpty()) reject("COVERAGE_MISSING", "${req.id} : aucune couverture déclarée, même hors champ.")
            if (rows.size > 1) reject("COVERAGE_DUPLICATE", "${req.id} : plusieurs couvertures concurrentes.")
            for (row in rows) {
                if (row.requirement != req) reject("COVERAGE_REQUIREMENT", "${req.id} : exigence modifiée dans la couverture.")
                if (rank(row.seal) < rank(expectedSeal)) reject("COVERAGE_SEAL", "${req.id} : sceau supérieur à la couverture autorisée.")
                val methods = matching.mapNotNull { it.method?.id }.toSet()
                if (row.methodIds.toSet() != methods || row.methodIds.distinct().size != row.methodIds.size)
                    reject("COVERAGE_METHOD", "${req.id} : méthodes différentes du registre qualifié.")
            }
            req to (rows.map { it.seal } + expectedSeal).maxBy { rank(it) }
        }
        if (project.coverage.any { it.requirement.id !in ids })
            reject("COVERAGE_UNKNOWN", "Une couverture désigne une exigence absente du projet.")
        val determining = allowed.filter { it.first.importance == RequirementImportance.DETERMINING }.ifEmpty { allowed }
        var ceiling = determining.maxByOrNull { rank(it.second) }?.second ?: PathSeal.OUT_OF_SCOPE
        ceiling = CheminProjector.supervisionCeiling(ceiling, project.ambitions)
        if (project.ambitions.any { it.qualification.disposition == Disposition.REFUSE }) ceiling = PathSeal.REFUSED
        else if (project.ambitions.isEmpty() || project.ambitions.any { !it.qualification.proceeds } || !facts.understandingConfirmed)
            ceiling = PathSeal.OUT_OF_SCOPE
        if (rank(project.seal) < rank(ceiling)) reject("PROJECT_SEAL", "Le sceau global dépasse celui des exigences déterminantes ou de la garde.")
        for (chapter in project.chapters) {
            if (chapter.requirementIds.isEmpty() || chapter.requirementIds.any { it !in ids })
                reject("CHAPTER_REQUIREMENT", "${chapter.id} : chapitre sans exigences connues.")
            if (chapter.entryCriteriaFr.isEmpty() || chapter.exitCriteriaFr.isEmpty())
                reject("CHAPTER_CRITERIA", "${chapter.id} : critères d’entrée ou de sortie absents.")
        }
        for (milestone in project.milestones) {
            if (milestone.requirementIds.isEmpty() || milestone.requirementIds.any { it !in ids })
                reject("MILESTONE_REQUIREMENT", "${milestone.id} : jalon sans exigences connues.")
            if (milestone.criterionFr.isBlank()) reject("MILESTONE_CRITERION", "${milestone.id} : critère de vérification absent.")
        }
    }.distinct()

    private fun rank(seal: PathSeal): Int = when (seal) {
        PathSeal.BUILT -> 0
        PathSeal.ADAPTED -> 1
        PathSeal.ACCOMPANIED -> 2
        PathSeal.OUT_OF_SCOPE -> 3
        PathSeal.REFUSED -> 4
    }
}
