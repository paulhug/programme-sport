package com.programmesport.adaptive

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.dp
import com.programmesport.Codec
import com.programmesport.GeoPoint
import com.programmesport.PlaceResult
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import com.programmesport.RouteMath
import java.text.Normalizer
import java.util.Locale

/** Presentation of received places only: never changes coordinates, precision or admission. */
@Serializable
private data class RecentPlaceUi(val label: String, val point: GeoPoint, val city: String?, val kind: String?, val categories: List<String>, val ignType: String?) {
    fun place() = PlaceResult(label, point, city, kind, categories, ignType)
}

internal object PlaceSearchPresentation {
    fun readRecent(text: String): List<PlaceResult> = Codec.json.decodeFromString<List<RecentPlaceUi>>(text).map { it.place() }
    fun writeRecent(places: List<PlaceResult>): String = Codec.json.encodeToString(places.map { RecentPlaceUi(it.label, it.point, it.city, it.kind, it.categories, it.ignType) })
    private fun normalized(text: String) = Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), " ").trim()
    fun name(place: PlaceResult) = place.label.substringBefore(" — ").substringBefore(',').trim()
    private val TOWNS = setOf("commune", "municipality", "ville", "city", "town", "village")
    private fun town(place: PlaceResult) = place.ignType?.lowercase(Locale.ROOT) in TOWNS ||
        place.categories.any { it.lowercase(Locale.ROOT) in TOWNS } || place.kind?.lowercase(Locale.ROOT) in TOWNS
    private fun street(place: PlaceResult) = place.ignType?.lowercase(Locale.ROOT) in setOf("street", "housenumber") ||
        place.kind?.lowercase(Locale.ROOT) in setOf("rue", "street", "adresse")
    fun icon(place: PlaceResult): ImageVector = when {
        town(place) -> PlaceTypeIcons.Town
        street(place) -> PlaceTypeIcons.Street
        place.categories.any { it in setOf("sommet", "pic", "col") } -> PlaceTypeIcons.Peak
        else -> PlaceTypeIcons.Feature
    }
    private fun basicDetail(place: PlaceResult): String {
        val ignored = setOf(normalized(name(place)), normalized(place.city.orEmpty()))
        val context = place.label.split(" — ", ",").map(String::trim).filter {
            it.isNotEmpty() && normalized(it) !in ignored && !Regex("^\\d{4,6}(?:\\s+.*)?$").matches(it)
        }.distinct()
        val area = context.firstOrNull { normalized(it) != "france" } ?: context.lastOrNull()
        return listOfNotNull(place.city?.takeIf { it.isNotBlank() }, area).distinct().joinToString(" · ")
    }
    fun detail(place: PlaceResult, displayed: List<PlaceResult> = emptyList()): String {
        val base = basicDetail(place)
        val postal = Regex("\\b\\d{5}\\b").find(place.label)?.value
        val distinguishes = postal != null && displayed.any { other ->
            normalized(name(other)) == normalized(name(place)) && basicDetail(other) == base &&
                Regex("\\b\\d{5}\\b").find(other.label)?.value?.let { it != postal } == true
        }
        return if (distinguishes) listOf(base, postal).joinToString(" · ") else base
    }
    fun samePlace(a: PlaceResult, b: PlaceResult): Boolean =
        normalized(name(a)) == normalized(name(b)) && town(a) == town(b) && street(a) == street(b) &&
            normalized(a.city.orEmpty()) == normalized(b.city.orEmpty()) && RouteMath.distance(a.point, b.point) < (if (town(a)) 1500.0 else 150.0)

    fun results(received: List<PlaceResult>, recent: List<PlaceResult> = emptyList(), query: String = ""): List<PlaceResult> {
        val matchingRecent = recent.filter { query.isBlank() || normalized(it.label).contains(normalized(query)) }
        val unique = mutableListOf<PlaceResult>()
        // Recency changes rank, never replaces freshly received coordinates/precision.
        // Group the provider response first, then fill only missing groups from history.
        received.forEach { place ->
            val index = unique.indexOfFirst { samePlace(it, place) }
            if (index < 0) unique += place
            else if (detail(place).length > detail(unique[index]).length) unique[index] = place
        }
        matchingRecent.forEach { place -> if(unique.none {samePlace(it,place)})unique+=place }
        return unique.sortedWith(compareBy<PlaceResult> { p -> matchingRecent.indexOfFirst { samePlace(it, p) }.takeIf { it >= 0 } ?: Int.MAX_VALUE }
            .thenBy { if (town(it)) 0 else if (street(it)) 2 else 1 }).take(5)
    }
}

private object PlaceTypeIcons {
    private fun draw(name: String, shape: PathBuilder.() -> Unit) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        path(fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = shape)
    }.build()
    val Town by lazy { draw("place-town") {
        moveTo(3f, 21f); lineTo(3f, 10f); lineTo(9f, 10f); lineTo(9f, 21f)
        moveTo(9f, 21f); lineTo(9f, 4f); lineTo(16f, 4f); lineTo(16f, 21f)
        moveTo(16f, 12f); lineTo(21f, 12f); lineTo(21f, 21f)
        moveTo(2f, 21f); lineTo(22f, 21f)
        moveTo(12f, 8f); lineTo(13f, 8f); moveTo(12f, 12f); lineTo(13f, 12f)
        moveTo(12f, 16f); lineTo(13f, 16f); moveTo(6f, 14f); lineTo(6f, 17f)
    } }
    val Street by lazy { draw("place-street") {
        moveTo(4f, 21f); lineTo(8f, 3f); moveTo(20f, 21f); lineTo(16f, 3f)
        moveTo(12f, 4f); lineTo(12f, 7f); moveTo(12f, 10f); lineTo(12f, 13f); moveTo(12f, 16f); lineTo(12f, 20f)
    } }
    val Peak by lazy { draw("place-peak") {
        moveTo(2f, 21f); lineTo(10f, 4f); lineTo(16f, 15f); lineTo(19f, 10f); lineTo(23f, 21f); close()
        moveTo(7f, 10f); lineTo(10f, 12f); lineTo(12.5f, 9f)
    } }
    val Feature by lazy { draw("place-feature") {
        moveTo(12f, 22f); curveTo(9f, 18f, 5f, 13f, 5f, 9f)
        curveTo(5f, 0f, 19f, 0f, 19f, 9f); curveTo(19f, 13f, 15f, 18f, 12f, 22f); close()
        moveTo(9f, 9f); arcTo(3f, 3f, 0f, true, true, 15f, 9f); arcTo(3f, 3f, 0f, true, true, 9f, 9f); close()
    } }
}
