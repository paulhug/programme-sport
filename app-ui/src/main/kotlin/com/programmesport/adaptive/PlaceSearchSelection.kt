package com.programmesport.adaptive

import com.programmesport.PlaceResult
import java.security.MessageDigest

/** Exact received-place identity; deliberately separate from fuzzy recent-place presentation grouping. */
internal object PlaceSearchSelection {
    fun key(place: PlaceResult): String {
        val fields = listOf(place.label, place.point.lat.toBits().toString(), place.point.lon.toBits().toString(),
            place.city, place.kind, place.ignType) + place.categories
        val canonical = fields.joinToString("") { it?.let { value -> "${value.length}:$value" } ?: "-1:" }
        return MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
    }
    /** A row removed by a later response cannot pick the replacement now occupying its former index. */
    fun resolve(identity: String, displayed: List<PlaceResult>): PlaceResult? =
        displayed.firstOrNull { key(it) == identity }
}
