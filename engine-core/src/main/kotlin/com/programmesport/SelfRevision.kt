package com.programmesport

import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

internal object SelfDedup {
    /**
     * Réutilise [Deduplication.sameSource] et [Deduplication.candidates].
     * Un même `recordId` de source est le même entraînement.
     * Une saisie manuelle et un import ne sont rapprochés que s'ils satisfont
     * aussi la fenêtre existante (sport, début à 120 s, durée à 120 s).
     * Deux saisies manuelles voisines restent distinctes.
     * On garde une fiche : la corrigée s'il y en a une seule, sinon la saisie
     * manuelle s'il y en a une seule, sinon le plus petit identifiant.
     * L'autre fiche n'est pas fusionnée. Elle est citée comme écartée.
     */
    fun keep(activities: List<Activity>): Deduped {
        if (activities.isEmpty()) return Deduped(emptyList(), emptyList())
        val index = activities.distinctBy { it.id }.sortedBy { it.id }
        val parent = index.indices.toMutableList()
        fun find(i: Int): Int {
            var x = i
            while (parent[x] != x) x = parent[x]
            var y = i
            while (parent[y] != y) {
                val next = parent[y]
                parent[y] = x
                y = next
            }
            return x
        }
        fun link(a: Int, b: Int) {
            val pa = find(a)
            val pb = find(b)
            if (pa != pb) parent[pb] = pa
        }
        val byRecord = linkedMapOf<Pair<String, String>, MutableList<Int>>()
        index.forEachIndexed { i, activity ->
            activity.sources.forEach { source ->
                val record = source.recordId ?: return@forEach
                byRecord.getOrPut(source.name to record) { mutableListOf() }.add(i)
            }
        }
        byRecord.values.forEach { group -> group.zipWithNext().forEach { (a, b) -> link(a, b) } }
        val sortedByTime = index.withIndex().sortedBy { it.value.at }
        for (i in sortedByTime.indices) {
            val left = sortedByTime[i]
            var j = i + 1
            while (j < sortedByTime.size && sortedByTime[j].value.at - left.value.at <= SelfCriteria.DEDUP_START_MS) {
                val right = sortedByTime[j]
                val close = Deduplication.candidates(left.value, listOf(right.value)).isNotEmpty()
                if (close && mixedManualImport(left.value, right.value)) link(left.index, right.index)
                j += 1
            }
        }
        val clusters = index.indices.groupBy { find(it) }
        val dropped = mutableListOf<DuplicateRecord>()
        val kept = mutableListOf<Activity>()
        clusters.values.forEach { members ->
            val rows = members.map { index[it] }.sortedBy { it.id }
            if (rows.size == 1) {
                kept += rows.first()
                return@forEach
            }
            val corrected = rows.filter { it.corrected }
            val manuals = rows.filter { it.sources.any { source -> source.origin == Origin.MANUAL } }
            val winner = when {
                corrected.size == 1 -> corrected.first()
                manuals.size == 1 -> manuals.first()
                else -> rows.first()
            }
            kept += winner
            dropped += DuplicateRecord(
                winner.id,
                rows.filter { it.id != winner.id }.map { it.id }.sorted(),
                if (rows.any { left -> rows.any { right -> left.id != right.id && Deduplication.sameSource(left, right) } })
                    "SAME_SOURCE"
                else
                    "MANUAL_IMPORT_WINDOW",
            )
        }
        return Deduped(kept.sortedBy { it.id }, dropped.sortedBy { it.keptId })
    }

    private fun mixedManualImport(a: Activity, b: Activity): Boolean {
        val ao = a.sources.map { it.origin }.toSet()
        val bo = b.sources.map { it.origin }.toSet()
        return (Origin.IMPORTED in ao && Origin.MANUAL in bo) || (Origin.MANUAL in ao && Origin.IMPORTED in bo)
    }
}

internal data class Deduped(val kept: List<Activity>, val duplicates: List<DuplicateRecord>)

internal object SelfDiff {
    fun graph(findings: List<SelfFinding>): List<FindingDependency> =
        findings
            .flatMap { finding -> finding.sources.map { it.id to finding.id } }
            .groupBy({ it.first }, { it.second })
            .map { (source, ids) -> FindingDependency(source, ids.distinct().sorted()) }
            .sortedBy { it.sourceId }

    fun diff(pack: Pack, before: SelfJournal, after: SelfJournal, now: Long): SelfRevision {
        val left = SelfModel.read(pack, before, now)
        val right = SelfModel.read(pack, after, now)
        val beforeIndex = IndexedJournal(before)
        val afterIndex = IndexedJournal(after)
        val beforeIds = beforeIndex.ids
        val afterIds = afterIndex.ids
        val disappeared = (beforeIds - afterIds).sorted()
        val appeared = (afterIds - beforeIds).sorted()
        val modified = beforeIds.intersect(afterIds).filter { beforeIndex.line(it) != afterIndex.line(it) }.sorted()
        val rightById = right.findings.associateBy { it.id }
        val valid = left.findings.map { it.id }.filter { id -> rightById.containsKey(id) }.sorted()
        val touched = (disappeared + modified).toSet()
        val recalculate = left.findings
            .filter { finding -> finding.sources.any { it.id in touched } }
            .map { it.method }
            .distinct()
            .sorted()
        val unsupported = left.findings
            .filter { it.status == EvidenceStatus.CONSTAT || it.status == EvidenceStatus.TENDANCE_CONDITIONNELLE }
            .filter { finding ->
                val next = rightById[finding.id]
                next == null || rank(next.status) < rank(finding.status)
            }
            .map { it.id }
            .sorted()
        return SelfRevision(
            beforeFingerprint = beforeIndex.fingerprint(),
            afterFingerprint = afterIndex.fingerprint(),
            validProofs = valid,
            modified = modified,
            disappeared = disappeared,
            appeared = appeared,
            recalculate = recalculate,
            unsupportedTrends = unsupported,
            dependencies = right.dependencies,
            withheldHealthChanged = healthIdentity(before) != healthIdentity(after),
        )
    }

    fun knowledge(before: List<SelfFinding>, after: List<SelfFinding>, step: Int): List<KnowledgeTransition> {
        val left = before.associateBy { it.method to it.subject }
        val right = after.associateBy { it.method to it.subject }
        val keys = (left.keys + right.keys).sortedWith(compareBy({ it.first }, { it.second }))
        return keys.map { key -> transition(step, left[key], right[key]) }
    }

    private fun transition(step: Int, before: SelfFinding?, after: SelfFinding?): KnowledgeTransition {
        val method = after?.method ?: before?.method.orEmpty()
        val subject = after?.subject ?: before?.subject.orEmpty()
        val beforeSources = before?.sources?.map { it.id }?.distinct()?.sorted().orEmpty()
        val afterSources = after?.sources?.map { it.id }?.distinct()?.sorted().orEmpty()
        val kind = when {
            before == null && after != null -> TransitionKind.APPEARED
            before != null && after == null -> TransitionKind.BECAME_INSUFFICIENT
            after != null && before != null && after.status == EvidenceStatus.INSUFFISANT && before.status != EvidenceStatus.INSUFFISANT ->
                TransitionKind.BECAME_INSUFFICIENT
            after != null && before != null &&
                after.sample.coherence == CoherenceLevel.CONTRADICTORY &&
                before.sample.coherence != CoherenceLevel.CONTRADICTORY -> TransitionKind.CONTRADICTED
            after != null && before != null && (
                SelfCriteria.rank(after.status) > SelfCriteria.rank(before.status) ||
                    after.sample.comparable > before.sample.comparable
                ) -> TransitionKind.REINFORCED
            after != null && before != null && (
                SelfCriteria.rank(after.status) < SelfCriteria.rank(before.status) ||
                    after.sample.comparable < before.sample.comparable
                ) -> TransitionKind.WEAKENED
            after != null && before != null && before.id != after.id -> TransitionKind.RECALCULATED
            else -> TransitionKind.UNCHANGED
        }
        val motivated = when (kind) {
            TransitionKind.APPEARED -> afterSources
            TransitionKind.UNCHANGED -> emptyList()
            else -> {
                val changed = ((afterSources.toSet() - beforeSources.toSet()) + (beforeSources.toSet() - afterSources.toSet())).sorted()
                if (changed.isEmpty()) afterSources.ifEmpty { beforeSources } else changed
            }
        }
        val evidence = if (after != null) afterSources else beforeSources
        return KnowledgeTransition(
            step, method, subject, kind, before?.id, after?.id, before?.status, after?.status,
            before?.sample?.comparable ?: 0, after?.sample?.comparable ?: 0, motivated, evidence,
            explainTransition(kind, subject, before?.status, after?.status, before?.sample?.comparable ?: 0, after?.sample?.comparable ?: 0, motivated),
        )
    }

    private fun explainTransition(
        kind: TransitionKind,
        subject: String,
        before: EvidenceStatus?,
        after: EvidenceStatus?,
        beforeComparable: Int,
        afterComparable: Int,
        motivated: List<String>,
    ): String {
        val sources = if (motivated.isEmpty()) "aucune source nouvelle" else motivated.joinToString(", ")
        return when (kind) {
            TransitionKind.APPEARED ->
                "La connaissance $subject apparaît, portée par : $sources. Statut ${after ?: "absent"}. Ce n'est pas un score."
            TransitionKind.REINFORCED ->
                "La connaissance $subject se renforce : statut $before → $after, effectif comparable $beforeComparable → $afterComparable. Sources du changement : $sources. Le renforcement est un rang de statut plus haut ou un effectif plus grand. Ce n'est pas un score."
            TransitionKind.WEAKENED ->
                "La connaissance $subject s'affaiblit : statut $before → $after, effectif comparable $beforeComparable → $afterComparable. Sources du changement : $sources. Ce n'est pas un score."
            TransitionKind.CONTRADICTED ->
                "La connaissance $subject est contredite. Statut $before → $after. La contradiction est conservée. Sources : $sources. Ce n'est pas un score."
            TransitionKind.RECALCULATED ->
                "La connaissance $subject est recalculée : l'identifiant change parce que les valeurs ou les sources changent, sans changement de rang ($before → $after). Sources : $sources. Ce n'est pas un score."
            TransitionKind.BECAME_INSUFFICIENT ->
                "La connaissance $subject passe à insuffisant ou n'est plus produite. Elle n'est pas conservée pour rendre le bilan plus positif. Sources : $sources. Ce n'est pas un score."
            TransitionKind.UNCHANGED ->
                "La connaissance $subject est inchangée. Le même ensemble d'entrées produit le même résultat."
        }
    }

    private fun rank(status: EvidenceStatus): Int = SelfCriteria.rank(status)

    fun fingerprint(journal: SelfJournal): String = IndexedJournal(journal).fingerprint()

    /**
     * Index construit une fois. La ligne canonique reste celle de P8-A :
     * la première fiche de chaque identifiant, jamais une relecture du journal entier.
     */
    private class IndexedJournal(journal: SelfJournal) {
        private val gate = HealthGate.gate(journal)
        private val activities = firstById(gate.activities) { it.id }
        private val observations = firstById(gate.observations) { it.id }
        private val tests = firstById(journal.tests) { it.id }
        private val goals = firstById(journal.input.goals) { it.id }
        private val pains = firstById(journal.input.pain) { it.id }
        val ids: Set<String> = activities.keys + observations.keys + tests.keys + goals.keys + pains.keys

        fun line(id: String): String {
            activities[id]?.let { activity ->
                val sets = activity.sets.sortedBy { it.id }.joinToString(",") { set ->
                    "${set.id}:${set.exercise}:${set.load.kind}:${set.load.kg?.let(::canonicalNumber) ?: "absent"}:${set.reps ?: "absent"}:${set.distanceM?.let(::canonicalNumber) ?: "absent"}:${set.context}"
                }
                return "activity|${activity.sport}|${activity.at}|${activity.duration ?: "absent"}|${activity.distanceM?.let(::canonicalNumber) ?: "absent"}|${activity.state}|${activity.corrected}|$sets"
            }
            observations[id]?.let { observation ->
                return "observation|${observation.metric}|${canonicalNumber(observation.value)}|${observation.unit}|${observation.at}"
            }
            tests[id]?.let { test ->
                return "test|${test.protocol}|${canonicalNumber(test.value)}|${test.at}|${test.respected}|${test.warmupDone}|${test.distanceM?.let(::canonicalNumber) ?: "absent"}"
            }
            goals[id]?.let { goal ->
                return "goal|${goal.quality}|${goal.metric}|${goal.target?.let(::canonicalNumber) ?: "absent"}|${goal.deadline ?: "absent"}|${goal.priority}|${goal.status}|${goal.modified}"
            }
            pains[id]?.let { pain ->
                return "pain|${pain.zone}|${pain.side}|${pain.at}|${pain.until ?: "absent"}|${pain.status}|${pain.rules.sorted().joinToString(",")}"
            }
            return "absent"
        }

        fun fingerprint(): String = sha256(ids.sorted().joinToString("\n") { line(it) })
    }

    private fun <T> firstById(items: List<T>, id: (T) -> String): Map<String, T> {
        val map = LinkedHashMap<String, T>()
        items.forEach { item -> map.putIfAbsent(id(item), item) }
        return map
    }

    /** Identifiants et fenêtre seulement. Les valeurs Santé ne sont pas lues. */
    private fun healthIdentity(journal: SelfJournal): String {
        val activityIds = journal.input.activities.filter { HealthGate.isHealth(it) }.map { it.id }.sorted()
        val observationIds = journal.observations.filter { HealthGate.isHealth(it.source) }.map { it.id }.sorted()
        val grant = journal.health
        return sha256(
            listOf(
                activityIds.joinToString(","),
                observationIds.joinToString(","),
                journal.input.settings.assistantHealthAccess.toString(),
                grant.granted.toString(),
                grant.fromInclusive?.toString() ?: "absent",
                grant.untilExclusive?.toString() ?: "absent",
            ).joinToString("|"),
        )
    }
}

internal fun revisionOf(entries: List<Entry>, entity: String): String? =
    entries.filter { it.entity == entity }.maxWithOrNull(compareBy<Entry>({ it.recorded }, { it.id }))?.id

/** Même choix que [revisionOf] : révision la plus tardive, puis le plus grand identifiant. */
internal fun revisionIndex(entries: List<Entry>): Map<String, String> {
    val best = HashMap<String, Entry>(entries.size)
    for (entry in entries) {
        val current = best[entry.entity]
        if (current == null || entry.recorded > current.recorded || (entry.recorded == current.recorded && entry.id > current.id)) {
            best[entry.entity] = entry
        }
    }
    return best.mapValues { it.value.id }
}

internal fun fixedClock(now: Long): Clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
