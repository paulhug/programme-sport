package com.programmesport.chemin.c7

import com.programmesport.CapacitySelection
import com.programmesport.Pack
import com.programmesport.SelfJournal
import com.programmesport.AssistantGateway
import com.programmesport.Codec
import com.programmesport.chemin.c4.PathMethods
import com.programmesport.chemin.c4.composition.PathPrescriptionCritic
import com.programmesport.chemin.c4.reception.PathStructureCritic
import kotlinx.serialization.encodeToString
import com.programmesport.chemin.AmbitionSpec
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathFacts
import com.programmesport.chemin.c4.PathProject

/**
 * Le Chemin — C7 : proposition de révision concrète. Le chemin actuel garde son identité de
 * révision ; le chemin recalculé vient des moteurs existants (`CheminProjector`) nourris des faits
 * actualisés. Chaque différence porte sa preuve ; les prescriptions inchangées sont dites telles ;
 * rien n'est écrit ni adopté sans validation explicite (raccord P4 par Codex).
 */

enum class DiffKind { ADDED, REMOVED, CHANGED }

data class SessionDiff(val id: String, val kind: DiffKind, val methodId: String, val reasonFr: String) {
    override fun toString() = "SessionDiff(REDACTED)"
}

data class ChapterDiff(val id: String, val titleFr: String, val kind: DiffKind, val reasonFr: String) {
    override fun toString() = "ChapterDiff(REDACTED)"
}

data class PathRevisionProposal(
    val id: String,
    val createdAt: Long,
    val decision: PathRevisionKind,
    val causes: List<RevisionChange>,
    val whyFr: List<String>,
    /** Le chemin détenu, tel que la personne le possède (identité de révision inchangée) ; null sans chemin adopté. */
    val current: PathProject?,
    /** Le chemin recalculé depuis les faits actualisés ; `null` quand la décision n'exige pas de recomposition. */
    val recomposed: PathProject?,
    /** Empreinte du journal sur laquelle le chemin actuel a été composé. */
    val currentFingerprint: String,
    /** Empreinte du journal au moment de la proposition : l'adoption exige qu'elle soit encore la sienne. */
    val proposedFingerprint: String,
    val changedSessions: List<SessionDiff>,
    /** Prescriptions candidates présentes à l'identique dans le chemin recalculé. */
    val unchangedSessionIds: List<String>,
    val changedChapters: List<ChapterDiff>,
    val changedMilestones: List<String>,
    val constraintsFr: List<String>,
    val limitsFr: List<String>,
    /** Une phrase, lisible, qui dit ce qui change et pourquoi — jamais une promesse de réussite. */
    val summaryFr: String,
    val proposedCanonicalRevision: String = "",
    val needsConfirmation: Boolean = true,
    val criticFindings: List<String> = emptyList(),
    val safetyHeldSessionIds: List<String> = emptyList(),
) {
    val writes: Boolean get() = false
    override fun toString() = "PathRevisionProposal(REDACTED)"
}

object PathRevisionComposer {

    /**
     * Compose la proposition entre deux états canoniques du journal. Le chemin détenu est fourni
     * par l'appelant (C6/P4 le connaissent) : il garde son identité de révision propre, plus
     * ancienne ou égale à l'état de référence — c'est la situation normale d'une révision.
     * Aucune écriture : l'adoption reste volontaire et validée par [PathRevisionAdoption].
     */
    fun propose(pack: Pack, before: SelfJournal, after: SelfJournal,
                beforeAmbitions: List<AmbitionSpec>, afterAmbitions: List<AmbitionSpec>,
                current: PathProject?, now: Long, selections: Map<String, CapacitySelection> = emptyMap()): PathRevisionProposal {
        return proposeFromFacts(pack, before, PathFacts(pack, after, now, JournalFingerprint.of(after), true),
            beforeAmbitions, afterAmbitions, current, selections)
    }

    fun proposeFromFacts(pack: Pack, before: SelfJournal, after: PathFacts,
        beforeAmbitions: List<AmbitionSpec>, afterAmbitions: List<AmbitionSpec>, current: PathProject?,
        selections: Map<String, CapacitySelection> = emptyMap()): PathRevisionProposal {
        val now = after.at
        val beforeFingerprint = JournalFingerprint.of(before)
        val afterFingerprint = JournalFingerprint.of(after.journal)
        val original = RevisionFactsReader.read(pack, before, after.journal, beforeAmbitions, afterAmbitions, now)
        val requirements = CheminProjector.requirements(afterAmbitions, pack, selections)
        val newlyQualified = PathMethods.evaluate(requirements, after).mapNotNull { offer ->
            val method = offer.method?.takeIf(PathMethods::admits) ?: return@mapNotNull null
            val oldMethods = current?.coverage.orEmpty().filter { it.requirement.id in offer.requirementIds }.flatMap { it.methodIds }
            val oldVersions = current?.sessions.orEmpty().filter { it.methodId == method.id }.map { it.methodVersion }
            val sameDemand = current?.requirements.orEmpty().any { old -> old.id in offer.requirementIds &&
                requirements.any { it.id == old.id && it.selection == old.selection } }
            if (current != null && sameDemand && (method.id !in oldMethods || oldVersions.any { it != method.version }))
                RevisionChange("method:${method.id}:${method.version}", RevisionChangeKind.METHOD_QUALIFIED,
                    "Une méthode du moteur courant est désormais qualifiée pour ce périmètre ; son effet reste à examiner.",
                    method.id, now, listOf(com.programmesport.SourceRef("method", method.id, method.version, null)))
            else null
        }
        val facts = original.copy(changes = (original.changes + newlyQualified).distinctBy { it.id })
        var decision = PathRevisionDecider.decide(pack, facts, current, now)
        var freshForReview: PathProject? = null
        val observed = facts.changes.filter { it.kind == RevisionChangeKind.SESSION_COMPLETED }
        if (decision.kind == PathRevisionKind.STABLE && current != null && observed.isNotEmpty()) {
            val fresh = CheminProjector.project(afterAmbitions, after, selections)
            // Counterfactual read at the SAME instant isolates the effect of actual journal facts.
            // This is never substituted for, or persisted as, the exact historical held document.
            val baselineAtNow = CheminProjector.project(beforeAmbitions,
                after.copy(journal = before, canonicalRevision = com.programmesport.chemin.c6.AmbitionAdoption.revision(before.entries)), selections)
            if (!sameContent(current, fresh) && !sameContent(baselineAtNow, fresh)) {
                decision = PathRevisionDecision(PathRevisionKind.REVIEW, observed,
                    observed.map { it.natureFr } + "Le contenu produit par C4 a changé après ces faits ; aucune progression de capacité n’est déduite. Comparaison et validation volontaires requises.")
                freshForReview = fresh
            }
        }
        val recomposed = when (decision.kind) {
            PathRevisionKind.REVIEW, PathRevisionKind.RECOMPOSE, PathRevisionKind.SAFETY_HOLD ->
                freshForReview ?: CheminProjector.project(afterAmbitions, after, selections)
            else -> null
        }
        val critic = recomposed?.let { p -> PathPrescriptionCritic.violations(p, after) +
            PathStructureCritic.check(p, after).map { it.textFr } }.orEmpty().distinct()
        val (sessionDiffs, unchanged) = sessionDiffs(current, recomposed, decision)
        val chapters = chapterDiffs(current, recomposed)
        val milestones = milestoneDiffs(current, recomposed)
        val suspended = if (decision.kind == PathRevisionKind.SAFETY_HOLD)
            decision.causes.map { it.natureFr }.map { c -> "Séance suspendue jusqu'à reprise : $c" }
        else emptyList()
        val summary = summaryFr(decision)
        return PathRevisionProposal(
            id = "revision:" + AssistantGateway.digest(Codec.json.encodeToString(listOf(
                current?.canonicalRevision, beforeFingerprint, afterFingerprint,
                Codec.json.encodeToString(afterAmbitions.map { it.phrase }),
                AssistantGateway.digest(Codec.json.encodeToString(pack).toByteArray(Charsets.UTF_8)), PathMethods.VERSION
            )).toByteArray(Charsets.UTF_8)),
            createdAt = now,
            decision = decision.kind,
            causes = decision.causes,
            whyFr = decision.whyFr,
            current = current,
            recomposed = recomposed,
            currentFingerprint = current?.canonicalRevision ?: beforeFingerprint,
            proposedFingerprint = afterFingerprint,
            changedSessions = sessionDiffs,
            unchangedSessionIds = unchanged,
            changedChapters = chapters,
            changedMilestones = milestones,
            constraintsFr = suspended + constraintsOf(decision, recomposed),
            limitsFr = listOf(
                "Proposition sans écriture : l'ancien chemin reste le tien jusqu'à adoption explicite.",
                "Aucune réussite, aucun niveau et aucune date de réussite ne sont inventés : seules les preuves réelles déplacent le chemin.",
            ) + (recomposed?.limitsFr?.take(6) ?: emptyList()),
            summaryFr = summary,
            proposedCanonicalRevision = after.canonicalRevision,
            criticFindings = critic,
            safetyHeldSessionIds = if (decision.kind == PathRevisionKind.SAFETY_HOLD)
                current?.sessions.orEmpty().filter { old -> recomposed?.sessions.orEmpty().none { PathRevisionIdentity.samePrescription(old, it) } }.map { it.id }
            else emptyList(),
        )
    }

    /** Compare structured path content, excluding snapshot time/revision and civil-day refresh.
     * Plan ENTIRETY (including reasons/instructions), sources and all envelope budgets stay exact.
     */
    private fun sameContent(left: PathProject, right: PathProject): Boolean {
        if (left.ambitions != right.ambitions || left.requirements != right.requirements ||
            left.coverage != right.coverage || left.seal != right.seal || left.chapters != right.chapters ||
            left.milestones != right.milestones || left.sessions.size != right.sessions.size) return false
        val remaining = left.sessions.toMutableList()
        for (candidate in right.sessions) {
            val index = remaining.indexOfFirst { HeldPathPlacement.sameContentForFreshEnvelope(it, candidate, requireKnownBudget = false) }
            if (index < 0) return false
            remaining.removeAt(index)
        }
        return remaining.isEmpty()
    }

    private fun sessionDiffs(current: PathProject?, recomposed: PathProject?,
                             decision: PathRevisionDecision): Pair<List<SessionDiff>, List<String>> {
        if (recomposed == null) return emptyList<SessionDiff>() to emptyList()
        val remaining = recomposed.sessions.toMutableList()
        val diffs = ArrayList<SessionDiff>()
        val unchanged = ArrayList<String>()
        current?.sessions.orEmpty().forEach { old ->
            val exact = remaining.indexOfFirst { PathRevisionIdentity.samePrescription(old, it) }
            if (exact >= 0) { remaining.removeAt(exact); unchanged += old.id }
            else {
                val related = remaining.indexOfFirst { it.methodId == old.methodId && it.requirementIds == old.requirementIds && it.envelope?.civilDay == old.envelope?.civilDay }
                val key = PathRevisionIdentity.prescriptionFingerprint(old)
                if (related >= 0) {
                    remaining.removeAt(related)
                    diffs += SessionDiff(key, DiffKind.CHANGED, old.methodId, "Prescription, conditions, enveloppe ou provenance modifiées par le moteur ; aucune dose n'est remplacée silencieusement.")
                } else diffs += SessionDiff(key, DiffKind.REMOVED, old.methodId,
                    if (decision.kind == PathRevisionKind.SAFETY_HOLD) "suspendue : douleur active déclarée" else causeFr(decision, "séance candidate retirée par la recomposition"))
            }
        }
        remaining.forEach { candidate -> diffs += SessionDiff(PathRevisionIdentity.prescriptionFingerprint(candidate), DiffKind.ADDED, candidate.methodId, causeFr(decision, "séance candidate nouvelle")) }
        return diffs.sortedBy { it.id } to unchanged.sorted()
    }

    private fun causeFr(decision: PathRevisionDecision, fallback: String) =
        decision.causes.firstOrNull()?.natureFr ?: fallback

    private fun chapterDiffs(current: PathProject?, recomposed: PathProject?): List<ChapterDiff> {
        if (recomposed == null) return emptyList()
        val before = current?.chapters.orEmpty().associateBy { it.id }
        val after = recomposed.chapters.associateBy { it.id }
        val diffs = ArrayList<ChapterDiff>()
        (after.keys - before.keys).forEach { id -> diffs += ChapterDiff(id, after[id]!!.titleFr, DiffKind.ADDED, "chapitre nouveau de la recomposition") }
        (before.keys - after.keys).forEach { id -> diffs += ChapterDiff(id, before[id]!!.titleFr, DiffKind.REMOVED, "chapitre retiré de la recomposition") }
        before.keys.intersect(after.keys).forEach { id ->
            val left = before[id]!!; val right = after[id]!!
            if (left != right) diffs += ChapterDiff(id, right.titleFr, DiffKind.CHANGED, "critères d'entrée ou de sortie actualisés")
        }
        return diffs.sortedBy { it.id }
    }

    private fun milestoneDiffs(current: PathProject?, recomposed: PathProject?): List<String> {
        if (recomposed == null) return emptyList()
        val before = current?.milestones.orEmpty().associateBy { it.id }
        val after = recomposed.milestones.associateBy { it.id }
        return (after.keys - before.keys).map { "Jalon proposé nouveau : $it" } +
            (before.keys - after.keys).map { "Jalon retiré : $it" } +
            before.keys.intersect(after.keys).filter { before[it] != after[it] }.map { "Critère ou provenance de jalon modifié : $it" }
    }

    private fun constraintsOf(decision: PathRevisionDecision, recomposed: PathProject?): List<String> =
        when (decision.kind) {
            PathRevisionKind.SAFETY_HOLD -> listOf(
                "Aucune séance suspendue n'est exécutée : la reprise suit la résolution déclarée de la douleur.")
            PathRevisionKind.RECOMPOSE -> listOfNotNull(
                "Contraintes actualisées : ${decision.causes.joinToString(" ; ") { it.natureFr }}",
                recomposed?.let { "Enveloppe de temps recalculée depuis la disponibilité et les engagements déclarés." })
            PathRevisionKind.REVIEW -> listOf(
                "La comparaison reste à examiner : aucune décision de progression n'est prise automatiquement.")
            else -> emptyList()
        }

    private fun summaryFr(decision: PathRevisionDecision): String = when (decision.kind) {
        PathRevisionKind.STABLE -> "Ton chemin reste inchangé : rien de nouveau ne justifie de le modifier."
        PathRevisionKind.REVIEW -> "Ton chemin pourrait évoluer : ${decision.causes.firstOrNull()?.natureFr?.replaceFirstChar { it.lowercase() } ?: "de nouvelles preuves"} — voici ce qui changerait."
        PathRevisionKind.RECOMPOSE -> "Ton chemin pourrait évoluer : ${decision.causes.firstOrNull()?.natureFr?.replaceFirstChar { it.lowercase() } ?: "une contrainte a changé"} — voici ce qui changerait."
        PathRevisionKind.SAFETY_HOLD -> "Une douleur active suspend les séances concernées : ton chemin est conservé, toute reprise demandera une relecture des faits et une décision explicite."
        PathRevisionKind.UNAVAILABLE -> "Ton chemin doit être recalculé : des preuves sont devenues inconnues ou périmées."
    }
}

/** Contrat d'adoption volontaire (raccord P4 par Codex) : ce moteur ne valide jamais à la place
 *  de la personne et n'écrit jamais dans le journal ni dans un chemin adopté. */
sealed class RevisionAdoption {
    /** La proposition peut être présentée pour adoption : le journal n'a pas changé depuis sa création. */
    object Admissible : RevisionAdoption()
    /** Refusée : le journal a changé (correction, suppression, nouvelle preuve) ; il faut recalculer. */
    data class Refused(val whyFr: String) : RevisionAdoption()
}

object PathRevisionAdoption {

    fun review(proposal: PathRevisionProposal, journal: SelfJournal, now: Long): RevisionAdoption {
        val fingerprint = JournalFingerprint.of(journal)
        if (fingerprint != proposal.proposedFingerprint)
            return RevisionAdoption.Refused(
                "Le journal a changé depuis cette proposition (correction, suppression ou nouvelle preuve) : elle doit être recalculée avant toute adoption.")
        if (proposal.createdAt < 0 || now < proposal.createdAt)
            return RevisionAdoption.Refused("Proposition incohérente : son instant de création est postérieur à l'instant présent.")
        if (now - proposal.createdAt > com.programmesport.chemin.c6.AmbitionAdoption.REVIEW_MILLIS)
            return RevisionAdoption.Refused("La fenêtre de revue est dépassée ; la proposition doit être recalculée avant adoption.")
        if (proposal.recomposed == null || proposal.criticFindings.isNotEmpty())
            return RevisionAdoption.Refused("Aucune proposition de chemin qualifiée n'est disponible pour adoption.")
        return RevisionAdoption.Admissible
    }
}
