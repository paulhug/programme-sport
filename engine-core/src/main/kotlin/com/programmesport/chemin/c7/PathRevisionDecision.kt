package com.programmesport.chemin.c7

import com.programmesport.EvidenceStatus
import com.programmesport.Pack
import com.programmesport.SelfModel
import com.programmesport.chemin.c4.PathProject
import com.programmesport.chemin.c4.PathSeal

/**
 * Le Chemin — C7 : décision déterministe de réexamen. Aucun seuil physiologique n'est inventé :
 * les règles sont celles du modèle de preuves C3 (un constat exige des signaux concordants), de
 * la comparabilité des tests, et des contraintes déclarées (douleur, engagement, disponibilité,
 * ambition). Une mesure isolée ne déclenche rien ; une correction retire ce qu'elle invalide.
 */
enum class PathRevisionKind {
    /** Aucune nouvelle preuve justifiant une modification. */
    STABLE,
    /** Nouvelles preuves pertinentes : comparaison ou décision de progression à examiner. */
    REVIEW,
    /** Changement réel de contrainte, d'engagement, de disponibilité ou d'ambition : recomposition. */
    RECOMPOSE,
    /** Douleur ou restriction incompatible avec une prescription en cours. */
    SAFETY_HOLD,
    /** Preuves insuffisantes, périmètre non qualifié ou source devenue inaccessible. */
    UNAVAILABLE,
}

data class PathRevisionDecision(
    val kind: PathRevisionKind,
    /** Changements qui causent exactement cette décision, avec leurs références. */
    val causes: List<RevisionChange>,
    val whyFr: List<String>,
) {
    override fun toString() = "PathRevisionDecision(REDACTED)"
}

object PathRevisionDecider {

    /**
     * @param current le chemin actuellement détenu par la personne (celui que C6 affiche et que
     * P4 a adopté) ; `null` s'il n'y a pas encore de chemin adopté. Un chemin détenu plus ancien
     * que l'état de référence est la situation NORMALE de révision : seules les preuves devenues
     * inaccessibles ou un périmètre non qualifié rendent la révision impossible — l'adoption
     * d'une proposition périmée est refusée séparément par [PathRevisionAdoption].
     */
    fun decide(pack: Pack, facts: RevisionFacts, current: PathProject?, now: Long): PathRevisionDecision {
        val byKind = facts.changes.groupBy { it.kind }

        // UNAVAILABLE — preuves insuffisantes, périmètre non qualifié, source devenue inaccessible.
        if (current == null || current.seal == PathSeal.REFUSED)
            return PathRevisionDecision(PathRevisionKind.UNAVAILABLE, facts.changes,
                listOfNotNull(current?.let { "Le chemin détenu n'est pas qualifié pour être révisé : recomposition nécessaire avant toute révision." }
                    ?: "Aucun chemin détenu : rien à réviser."))
        // SAFETY_HOLD — douleur active avec restriction incompatible d'une prescription en cours.
        val activePain = byKind[RevisionChangeKind.PAIN_ACTIVE].orEmpty()
        if (activePain.isNotEmpty() && current.sessions.isNotEmpty()) {
            val why = activePain.map { it.natureFr } + listOf(
                "Les prescriptions en cours restent affichées mais suspendues pour les séances concernées : aucune n'est exécutée silencieusement.")
            return PathRevisionDecision(PathRevisionKind.SAFETY_HOLD, activePain, why)
        }

        val unknown = byKind[RevisionChangeKind.SOURCE_BECAME_UNKNOWN].orEmpty()
        if (unknown.isNotEmpty())
            return PathRevisionDecision(PathRevisionKind.UNAVAILABLE, unknown,
                unknown.map { it.natureFr }.distinct() +
                    "Des preuves du chemin sont devenues inconnues ou inaccessibles : la proposition doit être recalculée avant tout examen.")


        // RECOMPOSE — contrainte, engagement, disponibilité ou ambition réellement modifiés.
        val recompose = byKind[RevisionChangeKind.AMBITION_CHANGED].orEmpty() +
            byKind[RevisionChangeKind.AVAILABILITY_CHANGED].orEmpty() +
            byKind[RevisionChangeKind.ENGAGEMENT_CHANGED].orEmpty() +
            byKind[RevisionChangeKind.METHOD_QUALIFIED].orEmpty()
        if (recompose.isNotEmpty())
            return PathRevisionDecision(PathRevisionKind.RECOMPOSE, recompose,
                recompose.map { it.natureFr } + listOf("Le chemin est recomposé depuis les faits actualisés ; l'ancien reste conservé jusqu'à adoption explicite."))

        // REVIEW — preuves nouvelles pertinentes, sans invention de progression.
        val reviewCauses = ArrayList<RevisionChange>()
        reviewCauses += byKind[RevisionChangeKind.TEST_RESULT_APPEARED].orEmpty()
        reviewCauses += byKind[RevisionChangeKind.PAIN_RESOLVED].orEmpty()
        // Une correction ou un retrait retire une conclusion : la progression affichée doit être réexaminée.
        if (facts.revision.recalculate.isNotEmpty() || facts.revision.unsupportedTrends.isNotEmpty() ||
            byKind[RevisionChangeKind.RESULT_CORRECTED].orEmpty().isNotEmpty() ||
            byKind[RevisionChangeKind.RESULT_WITHDRAWN].orEmpty().isNotEmpty())
            reviewCauses += (byKind[RevisionChangeKind.RESULT_CORRECTED].orEmpty() + byKind[RevisionChangeKind.RESULT_WITHDRAWN].orEmpty())
        // Signaux concordants : un constat C3 nouveau sur une capacité exigée par le chemin.
        reviewCauses += newlyEstablishedFindings(pack, facts, current, now)
        if (reviewCauses.isNotEmpty())
            return PathRevisionDecision(PathRevisionKind.REVIEW, reviewCauses.distinctBy { it.id },
                reviewCauses.map { it.natureFr }.distinct() + listOf(
                    "Nouvelles preuves à examiner : la comparaison et la décision de progression restent à la personne."))

        // STABLE also applies to an honestly incomplete adopted document with no new fact.
        // Its OUT_OF_SCOPE seal and absent prescriptions remain unchanged; no method is qualified here.
        // Séances isolées, mesures déclarées isolées, résultats non comparables : rien ne déclenche.
        return PathRevisionDecision(PathRevisionKind.STABLE, emptyList(),
            listOf("Rien de nouveau ne justifie de modifier le chemin : les faits isolés restent des faits, pas des décisions."))
    }

    /**
     * Constats C3 nouveaux (statut CONSTAT apparu entre les deux états) sur une capacité exigée
     * par le chemin : c'est la règle documentée « des signaux concordants », pas un seuil inventé.
     */
    private fun newlyEstablishedFindings(pack: Pack, facts: RevisionFacts, current: PathProject, now: Long): List<RevisionChange> {
        val required = current.requirements.map { it.selection.capacityId }.toSet()
        val before = facts.beforeReport.findings.associateBy { it.method to it.subject }
        return facts.afterReport.findings
            .filter { finding -> finding.status == EvidenceStatus.CONSTAT }
            .filter { finding -> finding.subject in required }
            .filter { finding -> before[finding.method to finding.subject]?.status != finding.status }
            .map { finding ->
                RevisionChange("constat:${finding.method}:${finding.subject}", RevisionChangeKind.TEST_RESULT_APPEARED,
                    "Constat établi sur ${finding.subject} (${finding.method}) : des signaux concordants justifient un réexamen.",
                    finding.id, finding.periodUntil, finding.sources)
            }
    }
}
