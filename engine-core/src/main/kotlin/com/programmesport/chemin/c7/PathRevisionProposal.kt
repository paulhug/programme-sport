package com.programmesport.chemin.c7

import com.programmesport.CapacitySelection
import com.programmesport.Pack
import com.programmesport.SelfJournal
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
        val beforeFingerprint = JournalFingerprint.of(before)
        val afterFingerprint = JournalFingerprint.of(after)
        val facts = RevisionFactsReader.read(pack, before, after, beforeAmbitions, afterAmbitions, now)
        val decision = PathRevisionDecider.decide(pack, facts, current, now)
        val recomposed = when (decision.kind) {
            PathRevisionKind.REVIEW, PathRevisionKind.RECOMPOSE, PathRevisionKind.SAFETY_HOLD ->
                CheminProjector.project(afterAmbitions,
                    PathFacts(pack, after, now, afterFingerprint, understandingConfirmed = true), selections)
            else -> null
        }
        val (sessionDiffs, unchanged) = sessionDiffs(current, recomposed, decision, facts)
        val chapters = chapterDiffs(current, recomposed)
        val milestones = milestoneDiffs(current, recomposed)
        val suspended = if (decision.kind == PathRevisionKind.SAFETY_HOLD)
            decision.causes.map { it.natureFr }.map { c -> "Séance suspendue jusqu'à reprise : $c" }
        else emptyList()
        val summary = summaryFr(decision, facts)
        return PathRevisionProposal(
            id = "revision:$afterFingerprint:${now}",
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
        )
    }

    private fun sessionKey(methodId: String, civilDay: String?) = "$methodId@$civilDay"

    private fun sessionDiffs(current: PathProject?, recomposed: PathProject?,
                             decision: PathRevisionDecision, facts: RevisionFacts): Pair<List<SessionDiff>, List<String>> {
        if (recomposed == null) return emptyList<SessionDiff>() to emptyList()
        val before = current?.sessions.orEmpty().associateBy { sessionKey(it.methodId, it.envelope?.civilDay) }
        val after = recomposed.sessions.associateBy { sessionKey(it.methodId, it.envelope?.civilDay) }
        val diffs = ArrayList<SessionDiff>()
        (after.keys - before.keys).forEach { key ->
            val s = after[key]!!
            diffs += SessionDiff(key, DiffKind.ADDED, s.methodId, causeFr(facts, "séance candidate nouvelle"))
        }
        (before.keys - after.keys).forEach { key ->
            val s = before[key]!!
            diffs += SessionDiff(key, DiffKind.REMOVED, s.methodId,
                if (decision.kind == PathRevisionKind.SAFETY_HOLD) "suspendue : douleur active déclarée"
                else causeFr(facts, "séance candidate retirée par la recomposition"))
        }
        return diffs.sortedBy { it.id } to (before.keys intersect after.keys).sorted()
    }

    private fun causeFr(facts: RevisionFacts, fallback: String) =
        facts.changes.lastOrNull()?.natureFr ?: fallback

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
        val before = current?.milestones.orEmpty().map { it.id }.toSet()
        val after = recomposed.milestones.map { it.id }.toSet()
        return (after - before).map { "jalons nouveaux : $it" } + (before - after).map { "jalons retirés : $it" }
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

    private fun summaryFr(decision: PathRevisionDecision, facts: RevisionFacts): String = when (decision.kind) {
        PathRevisionKind.STABLE -> "Ton chemin reste inchangé : rien de nouveau ne justifie de le modifier."
        PathRevisionKind.REVIEW -> "Ton chemin pourrait évoluer : ${decision.causes.firstOrNull()?.natureFr?.replaceFirstChar { it.lowercase() } ?: "de nouvelles preuves"} — voici ce qui changerait."
        PathRevisionKind.RECOMPOSE -> "Ton chemin pourrait évoluer : ${decision.causes.firstOrNull()?.natureFr?.replaceFirstChar { it.lowercase() } ?: "une contrainte a changé"} — voici ce qui changerait."
        PathRevisionKind.SAFETY_HOLD -> "Une douleur active suspend les séances concernées : ton chemin est conservé, la reprise suivra ta guérison déclarée."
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
        if (now < proposal.createdAt)
            return RevisionAdoption.Refused("Proposition incohérente : son instant de création est postérieur à l'instant présent.")
        return RevisionAdoption.Admissible
    }
}
