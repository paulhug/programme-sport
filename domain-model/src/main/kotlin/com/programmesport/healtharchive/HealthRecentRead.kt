package com.programmesport.healtharchive

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.serialization.json.*

/** Exception étroite au staging unique : récent automatique, même sélection, anciennes lectures automatiques disjointes.
 * Aucun abandon des pages en attente, aucun consentement créé. HC récent garde des snapshots seuls si une ancienne attente réserve des jetons de changements. */
object HealthRecentRead {
    private fun choice(r: JsonObject) = r["hcChoice"] as? JsonObject ?: r
    private fun text(c: JsonObject, key: String) = (c[key] as? JsonPrimitive)?.contentOrNull
    fun sameSelection(a: JsonObject, b: JsonObject): Boolean = runCatching {
        require(HealthImportIdentity.source(a) == HealthImportIdentity.source(b))
        val before = choice(a); val after = choice(b)
        require(text(before, "zone") == text(after, "zone"))
        val key = if ("hcChoice" in b) "types" else "families"
        require((before[key] as JsonArray).map { it.jsonPrimitive.content }.sorted() == (after[key] as JsonArray).map { it.jsonPrimitive.content }.sorted())
        require((text(before, "route") ?: "false") == (text(after, "route") ?: "false"))
        true
    }.getOrDefault(false)
    fun allowed(old: HealthImportRun, request: JsonObject, now: Instant = Instant.now()): Boolean = runCatching {
        val before = choice(old.request); val after = choice(request)
        require(text(before, "automatic") == "true" && text(after, "automatic") == "true")
        require(HealthImportIdentity.source(old.request) == HealthImportIdentity.source(request))
        require(old.status in setOf(HealthImportStatus.PAUSED, HealthImportStatus.REVIEW))
        require(text(before, "zone") == text(after, "zone"))
        val key = if ("hcChoice" in request) "types" else "families"
        fun families(c: JsonObject) = (c[key] as JsonArray).map { it.jsonPrimitive.content }.sorted()
        require(families(before) == families(after) && (text(before, "route") ?: "false") == (text(after, "route") ?: "false"))
        val today = now.atZone(ZoneId.of(requireNotNull(text(after, "zone")))).toLocalDate()
        val from = LocalDate.parse(text(after, "from")); val until = LocalDate.parse(text(after, "until"))
        require(from >= today.minusDays(2) && until <= today.plusDays(1) && from < until)
        require(LocalDate.parse(text(before, "until")) <= from)
        true
    }.getOrDefault(false)
}
