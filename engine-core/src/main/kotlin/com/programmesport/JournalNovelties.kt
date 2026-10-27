package com.programmesport

import java.time.Instant
import java.time.ZoneId

/**
 * Lectures déterministes demandées pour les nouveautés de Claude.
 * Aucune présentation Android. Aucune interpolation. Un inconnu reste absent.
 *
 * DigitalBody2027 vit sur la PR #165, non fusionnée ici. Les périodes ci-dessous
 * sont des mois civils qui ont une source. Codex les rattache aux scènes P7 ;
 * ce module ne dessine pas un corps et ne remplit pas un mois vide.
 */
object JournalNovelties {
    const val DIGITAL_BODY_NOTE =
        "DigitalBody2027 n'est pas sur cette base (PR #165 non fusionnée). " +
            "Chaque mois présent a au moins une source. Aucun mois vide n'est produit. Aucune valeur n'est interpolée."

    fun bodyYears(pack: Pack, journal: SelfJournal, now: Long): BodyYears =
        bodyYears(SelfCompute.prepare(pack, journal, now, coach = false))

    fun recordsWall(pack: Pack, journal: SelfJournal, now: Long): RecordsWall =
        recordsWall(SelfCompute.prepare(pack, journal, now, coach = false))

    fun tomorrow(pack: Pack, journal: SelfJournal, now: Long): TomorrowPreview =
        tomorrow(SelfCompute.prepare(pack, journal, now, coach = false), now)

    internal fun recordsWall(prepared: Prepared): RecordsWall {
        val zone = prepared.zone.id
        val rows = mutableListOf<RecordRow>()
        rows += strengthRecords(prepared, zone)
        rows += runRecords(prepared, zone)
        return RecordsWall(rows.sortedWith(compareBy({ it.exerciseOrDiscipline }, { it.protocol }, { it.at }, { it.sourceId })), false)
    }

    private fun bodyYears(prepared: Prepared): BodyYears {
        val zone = prepared.zone.id
        val buckets = linkedMapOf<String, MutableList<BodySource>>()
        fun bucket(at: Long): MutableList<BodySource> {
            val month = Instant.ofEpochMilli(at).atZone(zone).toLocalDate().withDayOfMonth(1)
            val key = month.toString().take(7)
            return buckets.getOrPut(key) { mutableListOf() }
        }
        prepared.observations.sortedBy { it.id }.forEach { observation ->
            bucket(observation.at) += BodySource(
                "observation", observation.id, observation.at, civilDate(observation.at, zone),
                listOf(UsedValue(observation.metric, observation.value, observation.unit, observation.id, EpistemicNature.MEASUREMENT)),
            )
        }
        prepared.journal.input.pain.filter { it.at <= prepared.now }.sortedBy { it.id }.forEach { pain ->
            bucket(pain.at) += BodySource(
                "pain", pain.id, pain.at, civilDate(pain.at, zone),
                listOf(UsedValue("intensity", pain.intensity?.toDouble(), "declared", pain.id, EpistemicNature.DECLARATION)),
            )
        }
        val months = buckets.map { (key, sources) ->
            val month = java.time.YearMonth.parse(key)
            val from = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val until = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
            BodyMonth(key, zone.id, from, until, "period:$from/$until", sources.sortedBy { it.id }, sources.flatMap { it.figures })
        }.sortedBy { it.yearMonth }
        return BodyYears(zone.id, months, digitalBodyOnBase = false, interpolated = false, noteFr = DIGITAL_BODY_NOTE)
    }

    private data class Mark(
        val kind: String,
        val exercise: String,
        val protocol: String,
        val unit: String,
        val value: Double?,
        val at: Long,
        val sourceId: String,
        val held: Boolean,
        val comparable: Boolean,
        val higherIsBetter: Boolean,
    )

    private fun strengthRecords(prepared: Prepared, zone: ZoneId): List<RecordRow> {
        val seen = HashSet<String>()
        val marks = mutableListOf<Mark>()
        prepared.activities.filter { ActivityFacts.setsAreFacts(it) }.sortedBy { it.id }.forEach { activity ->
            activity.sets.sortedBy { it.id }.forEach { set ->
                val kg = set.load.kg
                val reps = set.reps
                val bodyweight = set.load.kind == LoadKind.BODYWEIGHT
                val unit = when {
                    bodyweight && reps != null -> "repetitions"
                    kg != null -> "kg"
                    else -> set.load.kind.name
                }
                val value = when {
                    bodyweight && reps != null -> reps.toDouble()
                    kg != null -> kg
                    else -> null
                }
                val incomparable = set.load.kind == LoadKind.BAND || set.load.kind == LoadKind.EQUIPMENT_UNKNOWN ||
                    set.load.kind == LoadKind.ADDED_UNKNOWN_TARE || value == null
                val withheld = set.techniqueOk != true || set.context != "normal"
                val protocol = "${set.exercise}|${set.load.kind.name}|reps:${set.reps ?: "absent"}|side:${set.perSide}|$unit"
                if (!seen.add("$protocol|${value ?: "absent"}|${set.at}")) return@forEach
                marks += Mark("STRENGTH", set.exercise, protocol, unit, value, set.at, set.id, withheld, !incomparable && !withheld, higherIsBetter = true)
            }
        }
        return chain(marks, zone)
    }

    private fun runRecords(prepared: Prepared, zone: ZoneId): List<RecordRow> {
        val marks = mutableListOf<Mark>()
        prepared.activities.filter { it.sport == "run" && ActivityFacts.isObserved(it) }.sortedBy { it.at }.forEach { activity ->
            val distance = activity.distanceM
            val duration = activity.duration
            val pace = if (distance != null && duration != null && distance > 0.0 && duration > 0L) duration.toDouble() / (distance / 1000.0) else null
            if (pace == null || distance == null) {
                marks += Mark("RUN", "run", "run|incomplete|${activity.id}", "s/km", null, activity.at, activity.id, held = false, comparable = false, higherIsBetter = false)
            } else {
                marks += Mark("RUN", "run", "run|distance_m:$distance", "s/km", pace, activity.at, activity.id, held = false, comparable = true, higherIsBetter = false)
            }
        }
        return chain(marks, zone)
    }

    private fun chain(marks: List<Mark>, zone: ZoneId): List<RecordRow> {
        val rows = mutableListOf<RecordRow>()
        marks.filter { !it.comparable }.forEach { mark ->
            rows += row(mark, zone, if (mark.held) RecordStatus.WITHHELD else RecordStatus.NOT_COMPARABLE, null, null)
        }
        marks.filter { it.comparable }.groupBy { it.protocol }.forEach { (_, group) ->
            val ordered = group.sortedWith(compareBy({ it.at }, { it.sourceId }))
            var best: Mark? = null
            ordered.forEach { mark ->
                val current = best
                if (current == null) {
                    rows += row(mark, zone, RecordStatus.FIRST_MARK, null, null)
                    best = mark
                } else if (improves(current, mark)) {
                    rows += row(mark, zone, RecordStatus.BEATEN, current.sourceId, current.value)
                    best = mark
                } else {
                    rows += row(mark, zone, RecordStatus.NOT_A_RECORD, current.sourceId, current.value)
                }
            }
        }
        return rows
    }

    private fun improves(best: Mark, candidate: Mark): Boolean {
        val left = best.value ?: return false
        val right = candidate.value ?: return false
        return if (candidate.higherIsBetter) right > left else right < left
    }

    private fun row(mark: Mark, zone: ZoneId, status: RecordStatus, previousId: String?, previousValue: Double?) = RecordRow(
        mark.kind, mark.exercise, mark.protocol, mark.value, mark.unit, mark.at, civilDate(mark.at, zone),
        mark.sourceId, previousId, previousValue, status, if (mark.held) "WITHHELD" else "ADMITTED",
    )

    private fun tomorrow(prepared: Prepared, now: Long): TomorrowPreview {
        val zone = prepared.zone.id
        val intents = prepared.journal.input.activities.filter { ActivityFacts.isIntent(it) && it.at >= now }
        val engagements = if (prepared.journal.engagements.isEmpty()) emptyList() else runCatching {
            SportPlanner.plan(
                prepared.pack,
                prepared.journal.input.copy(activities = prepared.activities, settings = prepared.journal.input.settings.copy(timeZoneId = zone.id)),
                prepared.journal.engagements,
                now,
                14,
                commitmentsOnly = true,
            )
        }.getOrNull()?.occurrences.orEmpty().mapNotNull { occurrence ->
            if (occurrence.cancelled) return@mapNotNull null
            val effective = occurrence.movedTo ?: occurrence
            if (effective.startAt < now) return@mapNotNull null
            DatedIntent("ENGAGEMENT", occurrence.engagementId, occurrence.label, occurrence.sport, effective.startAt, effective.minutes * 60L, emptyList(), emptyList())
        }
        val planned = intents.map { activity ->
            val session = prepared.journal.input.sessions.find { it.id == activity.id }
            val steps = activity.targets.ifEmpty { session?.plan?.steps.orEmpty() }
            DatedIntent(
                "PLANNED_ACTIVITY",
                activity.id,
                activity.sport,
                activity.sport,
                activity.at,
                activity.duration,
                equipmentOf(steps, prepared.pack),
                steps.map { it.instruction }.filter { it.isNotBlank() },
            )
        }
        val next = (planned + engagements).minWithOrNull(compareBy({ it.at }, { it.kind }, { it.id }))
        if (next == null) {
            return TomorrowPreview(
                empty = true, invented = false, kind = null, id = null, label = null, at = null, civil = null,
                durationSeconds = null, equipment = emptyList(), instructions = emptyList(),
                whyFr = "Aucune intention datée dans le planning. Rien n'est inventé.",
            )
        }
        return TomorrowPreview(
            empty = false,
            invented = false,
            kind = next.kind,
            id = next.id,
            label = next.label,
            at = next.at,
            civil = civilDate(next.at, zone),
            durationSeconds = next.durationSeconds,
            equipment = next.equipment,
            instructions = next.instructions,
            whyFr = "Prochaine intention datée du planning. Aucune séance n'est ajoutée.",
        )
    }

    private fun equipmentOf(steps: List<Step>, pack: Pack): List<String> {
        val ids = mutableSetOf<String>()
        steps.forEach { step ->
            step.load.equipment?.let { ids += it }
            pack.exercises.find { it.id == step.exercise }?.equipment?.let { ids += it }
        }
        return ids.sorted()
    }

    private data class DatedIntent(
        val kind: String,
        val id: String,
        val label: String,
        val sport: String,
        val at: Long,
        val durationSeconds: Long?,
        val equipment: List<String>,
        val instructions: List<String>,
    )
}

enum class RecordStatus { FIRST_MARK, BEATEN, NOT_A_RECORD, NOT_COMPARABLE, WITHHELD }

data class RecordRow(
    val kind: String,
    val exerciseOrDiscipline: String,
    val protocol: String,
    val value: Double?,
    val unit: String,
    val at: Long,
    val civilDate: String,
    val sourceId: String,
    val previousSourceId: String?,
    val previousValue: Double?,
    val status: RecordStatus,
    val validation: String,
)

data class RecordsWall(val rows: List<RecordRow>, val writes: Boolean)

data class BodySource(val kind: String, val id: String, val at: Long, val civilDate: String, val figures: List<UsedValue>)

data class BodyMonth(
    val yearMonth: String,
    val zoneId: String,
    val from: Long,
    val until: Long,
    val sceneKey: String,
    val sources: List<BodySource>,
    val figures: List<UsedValue>,
)

data class BodyYears(
    val zoneId: String,
    val months: List<BodyMonth>,
    val digitalBodyOnBase: Boolean,
    val interpolated: Boolean,
    val noteFr: String,
)

data class TomorrowPreview(
    val empty: Boolean,
    val invented: Boolean,
    val kind: String?,
    val id: String?,
    val label: String?,
    val at: Long?,
    val civil: String?,
    val durationSeconds: Long?,
    val equipment: List<String>,
    val instructions: List<String>,
    val whyFr: String,
)
