package com.programmesport

import java.util.Base64

/** Read-only origin of a new WeekActions occurrence; old events are never rewritten.
 * Source.recordId: planner:v1:<b64url(plan)>:<b64url(goal)>:<b64url(parent) or ->:<original-slot-ms>:<original-Plan-digest>.
 * IDs retain their exact UTF-8 spelling. The existing digest identifies source content, never an authorization.
 * Current doses/owners must still be reread; corrections preserve this original occurrence trace. */
object PlannedSessionProvenance {
    class Reading internal constructor(val planId: String, val goalId: String? = null,
        val programId: String? = null, val originalSlotAt: Long? = null, val originalPlanDigest: String? = null) {
        val attributed: Boolean get() = goalId != null
        override fun toString() = "PlannedSessionProvenance.Reading(REDACTED)"
    }
    private const val PREFIX = "planner:"
    private const val V1 = "planner:v1:"
    private fun token(value: String): String {
        require(value.isNotBlank()) { "Identité de proposition manquante." }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.encodeToByteArray(throwOnInvalidSequence = true))
    }
    private fun untoken(value: String): String {
        require(value.isNotEmpty() && value.all { it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' })
        val decoded = Base64.getUrlDecoder().decode(value).decodeToString(throwOnInvalidSequence = true)
        require(token(decoded) == value)
        return decoded
    }
    private fun decode(record: String): Reading? = runCatching {
        require(record.length <= InputLimits.BACKUP_BYTES && record.startsWith(PREFIX))
        if (record.startsWith(V1)) {
            val fields = record.split(':', limit = 8)
            require(fields.size == 7)
            val at = fields[5].toLong()
            require(at.toString() == fields[5] && at in -62135596800000L..253402300799999L)
            require(fields[6].length == 64 && fields[6].all { it in '0'..'9' || it in 'a'..'f' })
            Reading(untoken(fields[2]), untoken(fields[3]), fields[4].takeUnless { it == "-" }?.let(::untoken), at, fields[6])
        } else {
            val plan = record.removePrefix(PREFIX)
            require(plan.isNotBlank() && !Regex("v[0-9]+:.*").matches(plan))
            Reading(plan)
        }
    }.getOrNull()

    internal fun source(plan: Plan, goal: Goal, issuedAt: Long, slotAt: Long): Source {
        require(issuedAt <= slotAt)
        val digest = AssistantGateway.digest(Codec.json.encodeToString(Plan.serializer(), plan).toByteArray(Charsets.UTF_8))
        val record = V1 + listOf(token(plan.id), token(goal.id), goal.programId?.let(::token) ?: "-", slotAt.toString(), digest).joinToString(":")
        require(decode(record)?.attributed == true) { "Provenance de proposition non représentable." }
        return Source(Origin.MANUAL, plan.name, record, issuedAt)
    }
    /** Stable through a canonical correction/relocation, distinct for each original occurrence and owner. */
    internal fun activityId(record: String): String = "week-" + AssistantGateway.digest(record.toByteArray(Charsets.UTF_8)).take(32)

    fun read(activity: Activity): Reading? {
        val sources = activity.sources.filter { it.recordId?.startsWith(PREFIX) == true }
        if (sources.isEmpty()) return null
        val decoded = sources.map { source ->
            val record = source.recordId ?: return null
            val value = decode(record) ?: return null
            if (value.attributed && (source.origin != Origin.MANUAL || source.dataDomain != null ||
                    source.at > value.originalSlotAt!! || activity.id != activityId(record))) return null
            value
        }
        val first = decoded.first()
        if (first.attributed && (activity.rawObservationIds.isNotEmpty() ||
                (activity.sources + activity.fieldSources.values).any {
                    it.origin != Origin.MANUAL || it.dataDomain != null })) return null
        if (decoded.any { it.planId != first.planId || it.goalId != first.goalId ||
                it.programId != first.programId || it.originalSlotAt != first.originalSlotAt || it.originalPlanDigest != first.originalPlanDigest }) return null
        return first
    }
}
