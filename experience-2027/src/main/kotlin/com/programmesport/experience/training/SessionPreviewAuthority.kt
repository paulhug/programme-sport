package com.programmesport.experience.training

import com.programmesport.*
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

/** Process-memory review only; never serialized as a navigation argument or durable permission. */
data class SessionPreviewReview(val shown: Plan, val headIds: Set<String>, val day: String, val zoneId: String,
    val catalogueDigest: String, val epoch: Long)

object SessionPreviewAuthority {
    private fun digest(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
    /** Compute once per immutable Pack in the owner; a matching version string alone is insufficient. */
    fun catalogueDigest(pack: Pack): String = digest(Codec.json.encodeToString(pack))
    private fun day(now: Long, zone: ZoneId): String = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
    fun capture(shown: Plan, headIds: Set<String>, now: Long, zone: ZoneId, catalogueDigest: String, epoch: Long): SessionPreviewReview {
        require(now >= 0 && epoch >= 0 && catalogueDigest.matches(Regex("[0-9a-f]{64}")))
        // Freeze the shown payload, including nested prescriptions and provenance, before another caller can alter a list.
        val frozen = Codec.json.decodeFromString<Plan>(Codec.json.encodeToString(shown))
        return SessionPreviewReview(frozen, headIds.toSet(), day(now, zone), zone.id, catalogueDigest, epoch)
    }
    fun isCurrent(review: SessionPreviewReview?, shown: Plan, headIds: Set<String>, now: Long, zone: ZoneId,
        catalogueDigest: String, epoch: Long): Boolean = review != null && now >= 0 && review.shown == shown &&
        review.headIds == headIds && review.day == day(now, zone) && review.zoneId == zone.id &&
        review.catalogueDigest == catalogueDigest && review.epoch == epoch

    /** Generated identities may differ at acceptance; every prescription and dependency remains exact. */
    fun sameOnDemandPrescription(fresh: Plan, shown: Plan): Boolean {
        fun normalize(plan: Plan): Plan? {
            val ids = plan.steps.mapIndexed { index, step -> step.id to "preview-step-$index" }.toMap()
            if (ids.size != plan.steps.size || plan.steps.any { !ids.keys.containsAll(it.dependsOn) || it.prepares?.let { id -> id !in ids } == true }) return null
            fun identity(id: String) = if (id == plan.id) "preview-plan" else ids[id] ?: id
            return plan.copy(id = "preview-plan", steps = plan.steps.map { step -> step.copy(
                id = ids.getValue(step.id), dependsOn = step.dependsOn.map { ids.getValue(it) }.toSet(),
                prepares = step.prepares?.let { ids.getValue(it) },
                suggestion = step.suggestion?.let { it.copy(at = 0, sources = it.sources.map(::identity)) }) })
        }
        val first = normalize(fresh) ?: return false
        val second = normalize(shown) ?: return false
        return first == second
    }

    /** All canonical on-demand facts participate; no plain private values leave this RAM digest. */
    fun onDemandDigest(facts: OnDemandLocalFacts, bodyweightOnly: Boolean): String = digest(buildString {
        fun part(value: String) { append(value.length).append(':').append(value) }
        part(bodyweightOnly.toString()); part(facts.liveBenchmark.toString()); part(facts.declinedToday.toString())
        part(facts.sessionEquipmentIds?.sorted().toString())
        part(Codec.json.encodeToString(facts.activities.sortedBy { it.id }))
        part(Codec.json.encodeToString(facts.goals.sortedBy { it.id }))
        part(Codec.json.encodeToString(facts.programs.sortedBy { it.id }))
        part(Codec.json.encodeToString(facts.pain.sortedBy { it.id }))
        part(Codec.json.encodeToString(facts.storedEquipment.sortedBy { it.id }))
        part(Codec.json.encodeToString(facts.settings))
        part(Codec.json.encodeToString(facts.decisions.sortedBy { it.id }))
        part(Codec.json.encodeToString(facts.sessions.sortedBy { it.id }))
        part(Codec.json.encodeToString(facts.tests.sortedBy { it.id }))
    })
}
