package com.programmesport

import java.time.Instant
import java.time.ZoneId

/**
 * Lectures déterministes demandées pour les nouveautés de Claude.
 * Aucune présentation Android. Aucune interpolation. Un inconnu reste absent.
 *
 * DigitalBody2027 n'est pas fusionné. Les périodes ci-dessous sont des mois civils
 * qui ont une source. [DigitalBodyPeriods] les projette vers les fenêtres lues sur
 * #165, #207 et #209. Ce module ne dessine pas un corps et ne remplit pas un mois vide.
 */
object JournalNovelties {
    const val DIGITAL_BODY_NOTE =
        "DigitalBody2027 n'est pas fusionné : types dans experience/body/DigitalBody.kt " +
            "sur #165, #207 et #209, écran non copié. DigitalBodyPeriods projette chaque mois qui a une source " +
            "vers une fenêtre from inclus / until exclus. Ce n'est pas BodySpan.MONTH (30 jours). " +
            "Aucun mois vide n'est produit. Aucune valeur n'est interpolée. Aucune scène n'est dessinée."

    fun bodyYears(pack: Pack, journal: SelfJournal, now: Long): BodyYears =
        bodyYears(SelfCompute.prepare(pack, journal, now, coach = false))

    fun recordsWall(pack: Pack, journal: SelfJournal, now: Long): RecordsWall =
        recordsWall(SelfCompute.prepare(pack, journal, now, coach = false))

    fun tomorrow(pack: Pack, journal: SelfJournal, now: Long): TomorrowPreview =
        tomorrow(SelfCompute.prepare(pack, journal, now, coach = false), now)

    internal fun recordsWall(prepared: Prepared): RecordsWall {
        return recordsWall(prepared.activities, prepared.journal.input.sessions, prepared.tests, prepared.zone.id)
    }

    /** Shared record definition for P8 and its presentation; no reads, Coach call or writes. */
    fun recordsWall(activities: List<Activity>, sessions: List<Session>, tests: List<TestResult>, zone: ZoneId): RecordsWall {
        val closed = sessions.filter { it.finished != null }
        val facts = activities.filter(ActivityFacts::isObserved)
        val sessionFacts = closed.filter { session -> facts.none { it.id == session.id } }.map { session ->
            SessionReducer.activity(session, zone.id)
        }
        val observed = facts + sessionFacts
        val rows = strengthRecords(observed, zone) + runRecords(observed, zone) + distanceRecords(observed, zone) + testRecords(tests, zone)
        return RecordsWall(rows.sortedWith(compareBy({ it.exerciseOrDiscipline }, { it.protocol }, { it.at }, { it.sourceId })), false)
    }

    /** Distance families shared with the presentation; incomparable disciplines stay separate. */
    fun distanceFamily(sport: String): String = when (sport.trim().lowercase()) {
        "run", "trail", "course" -> "RUN"
        "walk", "hike", "ruck", "marche", "randonnee", "randonnée" -> "WALK"
        "bike", "mtb", "velo", "vélo", "cycling" -> "BIKE"
        "swim", "natation" -> "SWIM"
        else -> sport.trim().lowercase()
    }

    private fun distanceRecords(activities: List<Activity>, zone: ZoneId): List<RecordRow> = chain(
        activities.filter { it.distanceM?.let { d -> d.isFinite() && d > 0 } == true }.map { activity ->
            Mark("DISTANCE", distanceFamily(activity.sport), "distance|${distanceFamily(activity.sport)}", "m",
                activity.distanceM, activity.at, activity.id, held = false, comparable = true, higherIsBetter = true)
        }, zone)

    private fun testRecords(tests: List<TestResult>, zone: ZoneId): List<RecordRow> = chain(
        tests.filterNot { PersonalBenchmarkRecords.excludes(it.protocol) }.map { test ->
            val admitted = test.respected && test.warmupDone && test.value.isFinite()
            Mark("TEST", test.protocol, "test|${test.protocol}|${test.version}|lower:${test.lowerIsBetter}", "",
                test.value.takeIf { admitted }, test.at, test.id, held = !admitted, comparable = admitted,
                higherIsBetter = !test.lowerIsBetter)
        }, zone)

    internal fun bodyYears(prepared: Prepared): BodyYears {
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
        val convertedKilograms: Double? = null,
        val conversionFactor: Double? = null,
    )

    private fun strengthRecords(activities: List<Activity>, zone: ZoneId): List<RecordRow> {
        val seen = HashSet<String>()
        val marks = mutableListOf<Mark>()
        activities.filter { ActivityFacts.setsAreFacts(it) }.sortedBy { it.id }.forEach { activity ->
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

    private fun runRecords(activities: List<Activity>, zone: ZoneId): List<RecordRow> {
        val marks = mutableListOf<Mark>()
        activities.filter { it.sport == "run" && ActivityFacts.isObserved(it) }.sortedBy { it.at }.forEach { activity ->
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
        originalUnit = mark.unit,
        convertedKilograms = mark.convertedKilograms ?: if (mark.unit == "kg") mark.value else null,
        conversionFactor = mark.conversionFactor,
    )

    /**
     * Repères déclarés hors journal, par exemple une phrase « 8 à 60 livres ».
     * Le protocole contient l'unité d'origine. Une livre et un kilogramme ne partagent pas une chaîne.
     * La comparaison entre unités passe par [compareInKilograms], qui exige le facteur documenté.
     */
    fun declaredRecords(marks: List<DeclaredMark>, zoneId: String): RecordsWall {
        val zone = ZoneId.of(zoneId)
        val built = marks.map { declared ->
            val unit = declared.unit
            val factor = if (unit == "lb") LoadUnits.POUND_TO_KILOGRAM else null
            val converted = when (unit) {
                "kg" -> declared.amount
                "lb" -> LoadUnits.poundsToKilograms(declared.amount)
                else -> null
            }
            val comparable = declared.techniqueOk && declared.context == "normal" && (unit == "kg" || unit == "lb")
            val protocol = "${declared.exerciseId}|${declared.loadKind}|reps:${declared.reps ?: "absent"}|side:${declared.perSide}|unit:$unit"
            Mark(
                "STRENGTH", declared.exerciseId, protocol, unit, declared.amount, declared.at, declared.sourceId,
                held = !declared.techniqueOk || declared.context != "normal",
                comparable = comparable,
                higherIsBetter = true,
                convertedKilograms = converted,
                conversionFactor = factor,
            )
        }
        return RecordsWall(chain(built, zone).sortedWith(compareBy({ it.exerciseOrDiscipline }, { it.protocol }, { it.at }, { it.sourceId })), false)
    }

    /** Même unité : on compare les montants d'origine. Unités différentes : refus, sans regarder les nombres. */
    fun compareWithoutConversion(left: RecordRow, right: RecordRow): KilogramComparison {
        if (left.unit != right.unit || left.protocol != right.protocol) {
            return KilogramComparison(left.sourceId, right.sourceId, null, null, factorApplied = false, RecordStatus.NOT_COMPARABLE, null)
        }
        val higher = when {
            left.value == null || right.value == null -> null
            left.value > right.value -> left.sourceId
            right.value > left.value -> right.sourceId
            else -> null
        }
        val status = when {
            left.value == null || right.value == null -> RecordStatus.NOT_COMPARABLE
            higher == null -> RecordStatus.NOT_A_RECORD
            higher == right.sourceId -> RecordStatus.BEATEN
            else -> RecordStatus.NOT_A_RECORD
        }
        return KilogramComparison(left.sourceId, right.sourceId, null, null, factorApplied = false, status, higher)
    }

    /**
     * Comparaison en kilogrammes. Une livre n'entre que si [RecordRow.conversionFactor]
     * est [LoadUnits.POUND_TO_KILOGRAM] et que les kilogrammes convertis sont présents.
     */
    fun compareInKilograms(left: RecordRow, right: RecordRow): KilogramComparison {
        val leftKg = kilogramValue(left)
        val rightKg = kilogramValue(right)
        val factorApplied = left.unit == "lb" || right.unit == "lb"
        if (leftKg == null || rightKg == null) {
            return KilogramComparison(left.sourceId, right.sourceId, leftKg, rightKg, factorApplied, RecordStatus.NOT_COMPARABLE, null)
        }
        val higher = when {
            leftKg > rightKg -> left.sourceId
            rightKg > leftKg -> right.sourceId
            else -> null
        }
        val status = if (higher == null) RecordStatus.NOT_A_RECORD else RecordStatus.BEATEN
        return KilogramComparison(left.sourceId, right.sourceId, leftKg, rightKg, factorApplied, status, higher)
    }

    private fun kilogramValue(row: RecordRow): Double? = when (row.unit) {
        "kg" -> row.value
        "lb" -> if (row.conversionFactor == LoadUnits.POUND_TO_KILOGRAM) row.convertedKilograms else null
        else -> null
    }

    internal fun tomorrow(prepared: Prepared, now: Long): TomorrowPreview {
        val zone = prepared.zone.id
        val activityHeads = prepared.journal.entries.filter { it.kind=="activity" }
        val canonicalIds = activityHeads.map { it.entity }.toSet()
        val canonical = activityHeads.filterNot { it.deleted }.map { Codec.json.decodeFromString<Activity>(it.payload) }
        val legacy = prepared.journal.input.activities.filterNot { it.id in canonicalIds }
        val intents = (canonical + legacy).filter { ActivityFacts.isIntent(it) && it.at >= now }.distinctBy { it.id }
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
            DatedIntent("ENGAGEMENT", occurrence.engagementId, occurrence.label, occurrence.sport, effective.startAt, effective.minutes * 60L, emptyList(), emptyList(), emptyList())
        }
        val planned = intents.map { activity ->
            val session = prepared.journal.input.sessions.find { it.id == activity.id }
            val fromTargets = activity.targets.isNotEmpty()
            val steps = if (fromTargets) activity.targets else session?.plan?.steps.orEmpty()
            val origin = if (fromTargets) "PLANNED_TARGET" else if (steps.isNotEmpty()) "EXISTING_SESSION" else "NONE"
            DatedIntent(
                "PLANNED_ACTIVITY",
                activity.id,
                activity.sport,
                activity.sport,
                activity.at,
                activity.duration,
                equipmentOf(steps, prepared.pack),
                steps.map { it.instruction }.filter { it.isNotBlank() },
                loadsOf(steps, prepared, origin),
            )
        }
        val next = (planned + engagements).minWithOrNull(compareBy({ it.at }, { it.kind }, { it.id }))
        val openRules = prepared.journal.input.pain.filter { RestrictionGate.isOpen(it, now) }.flatMap { it.rules }
        val unmapped = RestrictionGate.unmapped(openRules)
        val flag = RestrictionGate.redFlag(prepared.journal.input.pain, now)
        if (next == null) {
            return TomorrowPreview(
                empty = true, invented = false, kind = null, id = null, label = null, at = null, civil = null,
                durationSeconds = null, equipment = emptyList(), instructions = emptyList(),
                whyFr = "Aucune intention datée dans le planning. Rien n'est inventé.",
                loads = emptyList(),
                incompatibleRules = emptyList(),
                compatible = !flag,
                unmappedRules = unmapped,
                redFlag = flag,
            )
        }
        val loads = if (flag) next.loads.map { it.copy(incompatibleRules = (it.incompatibleRules + RestrictionGate.RED_FLAG).distinct().sorted()) } else next.loads
        val incompatible = loads.flatMap { it.incompatibleRules }.distinct().sorted()
        val why = buildString {
            append("Prochaine intention datée du planning. Aucune séance n'est ajoutée.")
            if (loads.isNotEmpty()) append(" Chaque charge porte son origine et n'est pas recopiée depuis la proposition.")
            if (incompatible.isNotEmpty()) append(" Incompatible avec ${incompatible.joinToString(", ")}.")
            if (flag) append(" Signal d'alerte actif. Aucune proposition d'effort n'est ajoutée.")
            if (unmapped.isNotEmpty()) append(" Règle non interprétée : ${unmapped.joinToString(", ")}. Elle n'écarte rien.")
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
            whyFr = why,
            loads = loads,
            incompatibleRules = incompatible,
            compatible = incompatible.isEmpty() && !flag,
            unmappedRules = unmapped,
            redFlag = flag,
        )
    }

    private fun loadsOf(steps: List<Step>, prepared: Prepared, origin: String): List<TomorrowLoad> =
        loadReadings(steps,prepared.pack,prepared.journal.input.pain,prepared.now,origin)

    /** Same typed load/provenance for analytical and Android tomorrow surfaces. */
    fun loadReadings(steps:List<Step>,pack:Pack?,pains:List<Pain>,now:Long,origin:String):List<TomorrowLoad> {
        val originFr = when (origin) {
            "PLANNED_TARGET" -> "Charge lue sur la cible déjà planifiée. Elle n'est pas recopiée depuis la proposition du Coach."
            "EXISTING_SESSION" -> "Charge lue sur la séance déjà liée au planning. Elle n'est pas recopiée depuis la proposition du Coach."
            "COACH_STEP" -> "Charge lue sur la proposition du Coach ; elle n’est pas encore engagée."
            else -> "Aucune charge sur cette intention."
        }
        return steps.map { step ->
            val exercise = pack?.exercises?.find { it.id == step.exercise }
            val rules = RestrictionGate.matching(step, exercise, pains, now)
            val bodyweight = step.load.kind == LoadKind.BODYWEIGHT
            TomorrowLoad(
                stepId = step.id,
                exerciseId = step.exercise,
                kilograms = if (bodyweight) null else step.load.kg,
                loadKind = step.load.kind.name,
                bodyweight = bodyweight,
                origin = origin,
                originFr = originFr,
                incompatibleRules = rules,
                sets = step.sets, reps = step.reps, restSeconds = step.rest,
                tempo = step.tempo, equipmentId = step.load.equipment,
            )
        }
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
        val loads: List<TomorrowLoad>,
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
    val originalUnit: String = "",
    val convertedKilograms: Double? = null,
    val conversionFactor: Double? = null,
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

data class TomorrowLoad(
    val stepId: String,
    val exerciseId: String,
    val kilograms: Double?,
    val loadKind: String,
    val bodyweight: Boolean,
    val origin: String,
    val originFr: String,
    val incompatibleRules: List<String>,
    val sets: Int? = null,
    val reps: Int? = null,
    val restSeconds: Int? = null,
    val tempo: String? = null,
    val equipmentId: String? = null,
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
    val loads: List<TomorrowLoad> = emptyList(),
    val incompatibleRules: List<String> = emptyList(),
    val compatible: Boolean = true,
    val unmappedRules: List<String> = emptyList(),
    val redFlag: Boolean = false,
)

data class DeclaredMark(
    val exerciseId: String,
    val loadKind: String,
    val reps: Int?,
    val perSide: Boolean,
    val amount: Double,
    val unit: String,
    val at: Long,
    val sourceId: String,
    val techniqueOk: Boolean = true,
    val context: String = "normal",
)

data class KilogramComparison(
    val leftSourceId: String,
    val rightSourceId: String,
    val leftKilograms: Double?,
    val rightKilograms: Double?,
    val factorApplied: Boolean,
    val status: RecordStatus,
    val higherSourceId: String?,
)
