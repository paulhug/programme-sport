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
        val beforeIds = trainingIds(before)
        val afterIds = trainingIds(after)
        val disappeared = (beforeIds - afterIds).sorted()
        val appeared = (afterIds - beforeIds).sorted()
        val modified = beforeIds.intersect(afterIds).filter { canonical(before, it) != canonical(after, it) }.sorted()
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
            beforeFingerprint = fingerprint(before),
            afterFingerprint = fingerprint(after),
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

    private fun rank(status: EvidenceStatus): Int = when (status) {
        EvidenceStatus.INSUFFISANT -> 0
        EvidenceStatus.HYPOTHESE -> 1
        EvidenceStatus.TENDANCE_CONDITIONNELLE -> 2
        EvidenceStatus.CONSTAT -> 3
    }

    private fun trainingIds(journal: SelfJournal): Set<String> {
        val gate = HealthGate.gate(journal)
        return (gate.activities.map { it.id } +
            gate.observations.map { it.id } +
            journal.tests.map { it.id } +
            journal.input.goals.map { it.id } +
            journal.input.pain.map { it.id }).toSet()
    }

    private fun canonical(journal: SelfJournal, id: String): String {
        val gate = HealthGate.gate(journal)
        val activity = gate.activities.find { it.id == id }
        if (activity != null) {
            val sets = activity.sets.sortedBy { it.id }.joinToString(",") { set ->
                "${set.id}:${set.exercise}:${set.load.kind}:${set.load.kg?.let(::canonicalNumber) ?: "absent"}:${set.reps ?: "absent"}:${set.distanceM?.let(::canonicalNumber) ?: "absent"}:${set.context}"
            }
            return "activity|${activity.sport}|${activity.at}|${activity.duration ?: "absent"}|${activity.distanceM?.let(::canonicalNumber) ?: "absent"}|${activity.state}|${activity.corrected}|$sets"
        }
        val observation = gate.observations.find { it.id == id }
        if (observation != null) {
            return "observation|${observation.metric}|${canonicalNumber(observation.value)}|${observation.unit}|${observation.at}"
        }
        val test = journal.tests.find { it.id == id }
        if (test != null) {
            return "test|${test.protocol}|${canonicalNumber(test.value)}|${test.at}|${test.respected}|${test.warmupDone}|${test.distanceM?.let(::canonicalNumber) ?: "absent"}"
        }
        val goal = journal.input.goals.find { it.id == id }
        if (goal != null) {
            return "goal|${goal.quality}|${goal.metric}|${goal.target?.let(::canonicalNumber) ?: "absent"}|${goal.deadline ?: "absent"}|${goal.priority}|${goal.status}|${goal.modified}"
        }
        val pain = journal.input.pain.find { it.id == id }
        if (pain != null) {
            return "pain|${pain.zone}|${pain.side}|${pain.at}|${pain.until ?: "absent"}|${pain.status}|${pain.rules.sorted().joinToString(",")}"
        }
        return "absent"
    }

    fun fingerprint(journal: SelfJournal): String {
        val lines = trainingIds(journal).sorted().map { canonical(journal, it) }
        return sha256(lines.joinToString("\n"))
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

internal fun fixedClock(now: Long): Clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
