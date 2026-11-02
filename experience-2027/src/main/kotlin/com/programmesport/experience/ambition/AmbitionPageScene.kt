package com.programmesport.experience.ambition

import com.programmesport.Goal
import com.programmesport.GoalStatus
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c6.AmbitionAdoption
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId

/** The exact canonical goal captured when the host recomputed and qualified this read-only project. */
data class AmbitionPageProjection(val goal: Goal, val project: PathProject)

data class AmbitionCapScene(val chapterTitleFr: String?, val chapterPositionFr: String,
    val nextMilestoneFr: String?, val trajectoryFr: String, val gapFr: String,
    val nextSession: SessionScene?)

/** No entries are inferred from Goal.modified or from prose saved at adoption. */
data class RevisionEntry(val at: Long, val causeFr: String, val decisionFr: String)

data class AmbitionPageScene(val goal: Goal, val titleFr: String, val statusFr: String,
    val destinationFr: String, val targetFr: String?, val isCurrent: Boolean,
    val seal: CoverageSeal?, val sealExplanationFr: String, val sealProvenanceFr: String?,
    val sharedProjectSeal: CoverageSeal?, val cap: AmbitionCapScene,
    val demands: DemandsScene, val state: StateScene, val path: PathScene,
    val savedNotesFr: String?, val notesLabelFr: String, val revisions: List<RevisionEntry>,
    val revisionsNoticeFr: String, val limitsFr: List<String>,
    val canRequestPause: Boolean, val canRequestAbandon: Boolean,
    val revision: AmbitionRevisionScene? = null) {
    val goalId: String get() = goal.id
    val proofs: List<ProofRow> get() = state.rows
    val writes: Boolean get() = false
}

/** Page presentation only: no parser, solver, revision trigger, persistence or placement. */
object AmbitionPageScenes {
    fun read(goal: Goal, factsRevision: String, factsAt: Long,
        projection: AmbitionPageProjection? = null, zone: ZoneId = ZoneId.of("UTC")): AmbitionPageScene {
        require(factsRevision.isNotBlank() && factsAt >= 0)
        val p = projection?.project
        val matching = p?.ambitions?.withIndex()?.filter { it.value.phrase == goal.name }.orEmpty()
        val unavailable = when {
            !AmbitionAdoption.isAmbition(goal) -> "Cet objectif n'est pas identifié comme une ambition adoptée."
            projection == null -> "Relire les faits pour afficher le chemin actuel de cette ambition."
            projection.goal != goal -> "L'ambition a changé depuis cette lecture ; recalculer son chemin."
            p!!.canonicalRevision != factsRevision || p.capacities.canonicalRevision != factsRevision ->
                "Les faits ont changé depuis cette lecture ; recalculer le chemin et les preuves."
            p.at != factsAt || p.capacities.at != factsAt ->
                "La lecture n'est pas celle de l'instant demandé ; actualiser les références et leur validité."
            matching.size != 1 -> "Ce projet ne correspond pas exactement à cette ambition ; relire son chemin."
            else -> null
        }
        val current = unavailable == null
        val spec = matching.singleOrNull()?.value?.takeIf { current }
        val index = matching.singleOrNull()?.index
        val atelier = spec?.let { AmbitionScenes.atelier(it, p, AtelierStep.PATH, understandingConfirmed = true) }
        val requirementIds = if (current) p!!.requirements.filter { it.ambitionIndex == index }.map { it.id }.toSet() else emptySet()
        val active = goal.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN)
        val commonProject = current && p!!.ambitions.size > 1
        val demands = atelier?.demands?.let { it.copy(rows = it.rows.filter { row -> row.id in requirementIds }) }
            ?: DemandsScene(emptyList(), "Les exigences actuelles ne sont pas encore relues.")
        val state = atelier?.state?.let { state ->
            val selections = p!!.requirements.filter { it.id in requirementIds }.map { it.selection }.toSet()
            val questionIds = p.capacities.questions.filter { it.selection in selections }.map { it.id }.toSet()
            state.copy(rows = state.rows.filter { it.id in requirementIds }, questions = state.questions.filter { it.id in questionIds },
                measurementsFr = p.capacities.measurements.filter { it.selection in selections }.map { proposal ->
                    val label = demands.rows.firstOrNull { it.capacityId == proposal.selection.capacityId }?.labelFr ?: "cette capacité"
                    "Mesure proposée pour $label. ${proposal.prerequisites.joinToString(" ")} Aucune séance de test n'est créée."
                }.distinct())
        } ?: StateScene(emptyList(), emptyList(), emptyList(), emptyList(), "Les preuves actuelles restent à relire.")
        val path = atelier?.path?.let { path ->
            val chapterIds = p!!.chapters.filter { it.requirementIds.any(requirementIds::contains) }.map { it.id }.toSet()
            val milestoneIds = p.milestones.filter { it.requirementIds.any(requirementIds::contains) }.map { it.id }.toSet()
            path.copy(seal = if (commonProject) null else path.seal,
                sealExplanationFr = if (commonProject) "Le moteur a calculé la couverture du projet commun ; aucun sceau distinct n'est fourni pour cette seule ambition." else path.sealExplanationFr,
                coverage = path.coverage.filter { it.requirementId in requirementIds },
                chapters = path.chapters.filter { it.id in chapterIds },
                milestones = path.milestones.filter { it.id in milestoneIds },
                sessions = if (active) path.sessions.filter { it.candidate.requirementIds.any(requirementIds::contains) } else emptyList(),
                notPreparedFr = path.coverage.filter { it.requirementId in requirementIds && it.seal in setOf(CoverageSeal.OUT_OF_SCOPE, CoverageSeal.ACCOMPANIED) }
                    .map { "${it.labelFr} : ${it.seal.labelFr}. ${it.reasonsFr.joinToString(" ")}" },
                canRequestAdoption = false)
        } ?: PathScene(null, "Couverture actuelle non relue.", null, emptyList(), emptyList(), emptyList(), emptyList(),
            emptyList(), emptyList(), listOfNotNull(unavailable), emptyList(), false, unavailable)
        val destination = goal.deadline?.let { "Échéance enregistrée : ${date(it, zone)}" }
            ?: spec?.horizon?.let { "Horizon exprimé : ${it.text} · aucune date enregistrée" }
            ?: "Sans date d'échéance enregistrée"
        val target = goal.target?.let { "Cible enregistrée : ${number(it)} ${goal.unit}".trimEnd() }
            ?: spec?.target?.let { "Cible exprimée : ${it.raw}" }
        return AmbitionPageScene(goal, goal.name, status(goal.status), destination, target, current,
            path.seal, path.sealExplanationFr, path.sealProvenanceFr,
            atelier?.path?.seal?.takeIf { commonProject },
            AmbitionCapScene(path.chapters.firstOrNull()?.titleFr,
                "Chapitres conditionnels proposés ; position dans le chapitre non mesurée.",
                path.milestones.firstOrNull()?.criterionFr,
                "Données insuffisantes pour situer la trajectoire.", "Écart à la cible non évalué.", path.sessions.firstOrNull()),
            demands, state, path, goal.notes,
            "Notes enregistrées de l'ambition · document conservé, pas le planning actuel",
            emptyList(), "Aucun historique de révision de chemin n'est fourni. La date de modification de l'objectif ne prouve pas une révision du chemin.",
            (listOfNotNull(unavailable) + path.limitsFr + listOf(
                "Les chapitres, jalons et séances affichés restent des propositions conditionnelles ; aucune activité n'est ajoutée par cette lecture.",
                "Les notes enregistrées ne sont jamais relues comme des preuves, un sceau actuel ou un planning.",
                "Aucune révision automatique ni progression vers la cible n'est calculée sur cette page.") +
                (if (!active) listOf("${status(goal.status)} : aucune séance n'est présentée comme la prochaine séance active.") else emptyList()) +
                (if (commonProject) listOf("Les chapitres et contraintes du projet commun restent partagés ; le sceau global n'est pas un sceau propre à cette ambition.") else emptyList())).distinct(),
            AmbitionAdoption.isAmbition(goal) && active,
            AmbitionAdoption.isAmbition(goal) && goal.status in setOf(GoalStatus.ACTIVE, GoalStatus.MAINTAIN, GoalStatus.PAUSED))
    }

    private fun date(at: Long, zone: ZoneId) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().toString()
    private fun number(value: Double) = if (value.isFinite()) BigDecimal.valueOf(value).stripTrailingZeros().toPlainString() else "à préciser"
    private fun status(value: GoalStatus) = when (value) {
        GoalStatus.ACTIVE -> "Active"
        GoalStatus.MAINTAIN -> "En entretien"
        GoalStatus.PAUSED -> "En pause"
        GoalStatus.COMPLETE -> "Terminée"
        GoalStatus.ABANDONED -> "Abandonnée"
        GoalStatus.ARCHIVED -> "Archivée"
    }
}
