package com.programmesport.chemin.c7

import com.programmesport.*
import java.security.MessageDigest

/**
 * Le Chemin — C7 « Apprendre : la boucle » (plan directeur §4.8).
 *
 * Lecture différentielle entre deux états canoniques du journal : chaque changement réel porte sa
 * cause (identifiants exacts), sa nature, sa date et ses références vérifiables. La détection
 * réutilise `SelfModel.revise` (preuves C3, re-calculs, tendances retirées) et les règles de
 * comparabilité existantes ; elle n'invente aucune progression : une mesure isolée reste un
 * changement isolé, une correction retire ce qu'elle rend injustifié.
 */

/** Nature d'un changement détecté entre deux états canoniques du journal. */
enum class RevisionChangeKind {
    /** Séance réellement réalisée (complète ou partielle) apparue dans le journal. */
    SESSION_COMPLETED,
    /** Résultat de test nouveau, comparable (protocole et conditions respectées). */
    TEST_RESULT_APPEARED,
    /** Résultat de test non comparable reçu : visible, jamais une preuve de progression. */
    TEST_RESULT_UNCOMPARABLE,
    /** Observation ponctuelle nouvelle (mesure déclarée isolée). */
    OBSERVATION_APPEARED,
    /** Résultat ou observation corrigé (même tentative, valeur ou conditions changées). */
    RESULT_CORRECTED,
    /** Résultat ou observation retiré/supprimé : ses conclusions deviennent injustifiées. */
    RESULT_WITHDRAWN,
    /** Douleur active ou restriction nouvelle. */
    PAIN_ACTIVE,
    /** Douleur résolue ou disparue : retour à une reprise normale. */
    PAIN_RESOLVED,
    /** Engagement récurrent ou ponctuel ajouté, modifié ou retiré. */
    ENGAGEMENT_CHANGED,
    /** Disponibilité hebdomadaire déclarée modifiée. */
    AVAILABILITY_CHANGED,
    /** Ambition ajoutée, retirée ou modifiée. */
    AMBITION_CHANGED,
    /** Informations devenues inconnues : retrait d'une source ou d'un consentement de lecture. */
    SOURCE_BECAME_UNKNOWN,
}

/** Un changement daté, causé et référencé ; jamais un résumé sans preuve. */
data class RevisionChange(
    val id: String,
    val kind: RevisionChangeKind,
    /** Ce que le changement est, en une phrase factuelle. */
    val natureFr: String,
    /** Identifiants exacts qui causent le changement (tentative, activité, douleur, engagement…). */
    val cause: String,
    val at: Long,
    val references: List<SourceRef>,
) {
    override fun toString() = "RevisionChange(REDACTED)"
}

/** État différentiel complet : changements structuraux + révision C3 entre les deux états. */
data class RevisionFacts(
    val at: Long,
    val beforeFingerprint: String,
    val afterFingerprint: String,
    val changes: List<RevisionChange>,
    /** Révision C3 calculée par `SelfModel.revise` : preuves valides, re-calculs, tendances retirées. */
    val revision: SelfRevision,
    val beforeReport: SelfReport,
    val afterReport: SelfReport,
) {
    val writes: Boolean get() = false
    override fun toString() = "RevisionFacts(REDACTED)"
}

/** Empreinte canonique du journal : tout fait, correction, suppression, douleur, engagement,
 *  disponibilité ou consentement change l'empreinte. Une proposition bâtie sur une empreinte
 *  passée ne peut pas être adoptée après un nouveau changement. */
object JournalFingerprint {
    fun of(journal: SelfJournal): String {
        val digest = MessageDigest.getInstance("SHA-256")
        fun feed(part: String) = digest.update((part + "\u001F").toByteArray(Charsets.UTF_8))
        journal.entries.sortedBy { it.id }.forEach {
            feed("entry|${it.id}|${it.entity}|${it.kind}|${it.at}|${it.recorded}|${it.supersedes}|${it.deleted}|${it.source}|${it.sourceId}|${it.payload.hashCode()}")
        }
        journal.tests.sortedBy { it.attempt }.forEach {
            feed("test|${it.attempt}|${it.protocol}|${it.value}|${it.at}|${it.respected}|${it.warmupDone}|${it.version}|${it.context}")
        }
        journal.observations.sortedBy { it.id }.forEach {
            feed("obs|${it.id}|${it.metric}|${it.value}|${it.unit}|${it.at}|${it.source.origin}|${it.source.dataDomain}|${it.source.recordId}")
        }
        journal.input.activities.sortedBy { it.id }.forEach {
            feed("activity|${it.id}|${it.state}|${it.at}|${it.duration}|${it.distanceM}")
        }
        journal.input.pain.sortedBy { it.id }.forEach {
            feed("pain|${it.id}|${it.zone}|${it.side}|${it.status}|${it.at}|${it.until}|${it.rules.hashCode()}")
        }
        journal.engagements.sortedBy { it.id }.forEach {
            feed("engagement|${it.id}|${it.recurrence}|${it.dayIso}|${it.dayAt}|${it.startMinute}|${it.minutes}|${it.fromAt}|${it.untilAt}|${it.status}")
        }
        feed("settings|${journal.input.settings.weeklyMinutes.hashCode()}|${journal.input.settings.timeZoneId}")
        feed("health|${journal.health.granted}|${journal.health.fromInclusive}|${journal.health.untilExclusive}")
        feed("guides|${journal.admittedGuides.hashCode()}")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/** Détecteur de changements : jamais de seuil physiologique, seulement des faits datés. */
object RevisionFactsReader {

    fun read(pack: Pack, before: SelfJournal, after: SelfJournal,
             beforeAmbitions: List<com.programmesport.chemin.AmbitionSpec>,
             afterAmbitions: List<com.programmesport.chemin.AmbitionSpec>, now: Long): RevisionFacts {
        val changes = ArrayList<RevisionChange>()
        fun sessions() {
            val beforeIds = before.input.activities.map { it.id }.toSet()
            after.input.activities.sortedBy { it.at }.filter { it.id !in beforeIds }.forEach { a ->
                val partial = a.state == ActivityState.PARTIAL
                changes += RevisionChange("session:${a.id}", RevisionChangeKind.SESSION_COMPLETED,
                    if (partial) "Séance partiellement réalisée enregistrée (${a.sport})."
                    else "Séance réalisée enregistrée (${a.sport}).",
                    a.id, a.at, a.sources.map { SourceRef("activity", a.id, null, a.at) })
            }
        }
        fun testResults() {
            val beforeAttempts = before.tests.groupBy { it.attempt ?: it.id }
            val afterAttempts = after.tests.groupBy { it.attempt ?: it.id }
            (afterAttempts.keys - beforeAttempts.keys).forEach { attempt ->
                val t = afterAttempts[attempt]!!.maxBy { it.at }
                val comparable = t.respected && t.warmupDone
                changes += RevisionChange("test:$attempt",
                    if (comparable) RevisionChangeKind.TEST_RESULT_APPEARED else RevisionChangeKind.TEST_RESULT_UNCOMPARABLE,
                    if (comparable) "Résultat comparable nouveau au protocole ${t.protocol} (version ${t.version})."
                    else "Résultat reçu au protocole ${t.protocol} sans conditions comparables : visible, jamais une preuve de progression.",
                    attempt, t.at, listOf(SourceRef("test", attempt, t.version, t.at)))
            }
            beforeAttempts.keys.intersect(afterAttempts.keys).forEach { attempt ->
                val left = beforeAttempts[attempt]!!.maxBy { it.at }
                val right = afterAttempts[attempt]!!.maxBy { it.at }
                if (left != right) changes += RevisionChange("corrected:$attempt", RevisionChangeKind.RESULT_CORRECTED,
                    "Résultat corrigé au protocole ${right.protocol} : la conclusion antérieure n'est plus affirmée.",
                    attempt, right.at, listOf(SourceRef("test", attempt, right.version, right.at)))
            }
            (beforeAttempts.keys - afterAttempts.keys).forEach { attempt ->
                val t = beforeAttempts[attempt]!!.maxBy { it.at }
                changes += RevisionChange("withdrawn:$attempt", RevisionChangeKind.RESULT_WITHDRAWN,
                    "Résultat retiré au protocole ${t.protocol} : ses conclusions deviennent injustifiées.",
                    attempt, now, listOf(SourceRef("test", attempt, t.version, t.at)))
            }
        }
        fun observations() {
            val beforeIds = before.observations.associateBy { it.id }
            val afterIds = after.observations.associateBy { it.id }
            (afterIds.keys - beforeIds.keys).forEach { id ->
                val o = afterIds[id]!!
                changes += RevisionChange("obs:$id", RevisionChangeKind.OBSERVATION_APPEARED,
                    "Mesure déclarée nouvelle (${o.metric} ${o.value} ${o.unit}) : isolée, elle ne démontre aucune progression.",
                    id, o.at, listOf(SourceRef("observation", id, null, o.at)))
            }
            beforeIds.keys.intersect(afterIds.keys).forEach { id ->
                if (beforeIds[id] != afterIds[id]) changes += RevisionChange("obs-corrected:$id", RevisionChangeKind.RESULT_CORRECTED,
                    "Mesure déclarée corrigée (${afterIds[id]!!.metric}).", id, afterIds[id]!!.at, listOf(SourceRef("observation", id, null, afterIds[id]!!.at)))
            }
            (beforeIds.keys - afterIds.keys).forEach { id ->
                val o = beforeIds[id]!!
                val wasHealth = o.source.dataDomain == SourceDataDomain.HEALTH
                changes += RevisionChange("obs-withdrawn:$id",
                    if (wasHealth) RevisionChangeKind.SOURCE_BECAME_UNKNOWN else RevisionChangeKind.RESULT_WITHDRAWN,
                    if (wasHealth) "Mesure de santé retirée : l'information redevient inconnue."
                    else "Mesure déclarée supprimée : sa conclusion devient injustifiée.",
                    id, now, listOf(SourceRef("observation", id, null, o.at)))
            }
        }
        fun pain() {
            fun active(p: Pain) = p.status != "resolved" && (p.until?.let { it > now } ?: true)
            val beforeActive = before.input.pain.filter(::active).associateBy { it.id }
            val afterActive = after.input.pain.filter(::active).associateBy { it.id }
            (afterActive.keys - beforeActive.keys).forEach { id ->
                val p = afterActive[id]!!
                changes += RevisionChange("pain:$id", RevisionChangeKind.PAIN_ACTIVE,
                    "Douleur active déclarée (${p.zone}${p.side.takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""})" +
                        (p.rules.takeIf { it.isNotEmpty() }?.let { " avec restriction : ${it.joinToString(", ")}" } ?: "") + ".",
                    id, p.at, listOf(SourceRef("pain", id, null, p.at)))
            }
            (beforeActive.keys - afterActive.keys).forEach { id ->
                val p = beforeActive[id]!!
                changes += RevisionChange("pain-resolved:$id", RevisionChangeKind.PAIN_RESOLVED,
                    "Douleur ${p.zone} résolue ou terminée : retour à une reprise normale.",
                    id, now, listOf(SourceRef("pain", id, null, p.at)))
            }
        }
        fun engagements() {
            val beforeIds = before.engagements.associateBy { it.id }
            val afterIds = after.engagements.associateBy { it.id }
            ((beforeIds.keys - afterIds.keys) + (afterIds.keys - beforeIds.keys) +
                beforeIds.keys.intersect(afterIds.keys).filter { beforeIds[it] != afterIds[it] })
                .sorted().forEach { id ->
                    val e = afterIds[id] ?: beforeIds[id]!!
                    changes += RevisionChange("engagement:$id", RevisionChangeKind.ENGAGEMENT_CHANGED,
                        "Engagement « ${e.label} » ajouté, modifié ou retiré : la contrainte de planification change.",
                        id, e.fromAt ?: now, listOf(SourceRef("engagement", id, null, e.fromAt)))
                }
        }
        fun availability() {
            val from = before.input.settings.weeklyMinutes ?: emptyMap()
            val to = after.input.settings.weeklyMinutes ?: emptyMap()
            if (from != to)
                changes += RevisionChange("availability", RevisionChangeKind.AVAILABILITY_CHANGED,
                    "Disponibilité hebdomadaire déclarée passée de ${from.values.sum()} à ${to.values.sum()} minutes.",
                    "settings.weeklyMinutes", now, emptyList())
        }
        fun ambitions() {
            if (beforeAmbitions != afterAmbitions) {
                val added = afterAmbitions.map { it.phrase } - beforeAmbitions.map { it.phrase }.toSet()
                val removed = beforeAmbitions.map { it.phrase } - afterAmbitions.map { it.phrase }.toSet()
                val nature = when {
                    added.isNotEmpty() && removed.isNotEmpty() -> "Ambition modifiée : « $removed » devient « $added »."
                    added.isNotEmpty() -> "Ambition nouvelle : « $added »."
                    removed.isNotEmpty() -> "Ambition retirée : « $removed »."
                    else -> "Ambitions modifiées (qualification, capacités, cible ou horizon)."
                }
                changes += RevisionChange("ambitions", RevisionChangeKind.AMBITION_CHANGED,
                    nature, beforeAmbitions.map { it.phrase }.hashCode().toString(), now, emptyList())
            }
        }
        fun healthGrant() {
            if (before.health.granted && !after.health.granted)
                changes += RevisionChange("health-revoked", RevisionChangeKind.SOURCE_BECAME_UNKNOWN,
                    "Accès de lecture Santé retiré : les informations qu'il alimentait redeviennent inconnues.",
                    "health", now, emptyList())
        }
        sessions(); testResults(); observations(); pain(); engagements(); availability(); ambitions(); healthGrant()
        val revision = SelfModel.revise(pack, before, after, now)
        // Empreintes C7 : la même échelle que celle qui identifie un chemin composé (JournalFingerprint) ;
        // les empreintes internes de la révision C3 restent disponibles dans `revision`.
        return RevisionFacts(now, JournalFingerprint.of(before), JournalFingerprint.of(after),
            changes.sortedWith(compareBy({ it.at }, { it.id })), revision,
            SelfModel.read(pack, before, now), SelfModel.read(pack, after, now))
    }
}
