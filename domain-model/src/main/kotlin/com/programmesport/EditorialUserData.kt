package com.programmesport

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.IsoFields
import kotlinx.serialization.Serializable

/** User metadata only. The immutable editorial corpus and text never enter the journal. */
@Serializable
enum class EditorialSlot { DAILY, WEEK_TITLE }

@Serializable
data class EditorialShown(
    val entryId: String, val day: String, val slot: EditorialSlot, val isoWeek: String,
    val programId: String? = null, val format: Int = 1,
) {
    val key: String get() = if (slot == EditorialSlot.DAILY) "daily-$day" else "week-$isoWeek"
}

@Serializable
data class EditorialFavorite(val entryId: String, val addedAt: String, val format: Int = 1)

data class EditorialUserState(val history: List<EditorialShown>, val favorites: List<EditorialFavorite>)

object EditorialUserData {
    private val id = Regex("^[a-z0-9]+(-[a-z0-9]+)*$")
    fun validId(value: String) = value.length in 1..200 && id.matches(value)
    fun week(day: LocalDate): String = "%04d-W%02d".format(java.util.Locale.ROOT,
        day.get(IsoFields.WEEK_BASED_YEAR), day.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))
    fun valid(shown: EditorialShown): Boolean = runCatching {
        val day = LocalDate.parse(shown.day)
        shown.format == 1 && validId(shown.entryId) && day.toString() == shown.day &&
            shown.isoWeek == week(day) && (shown.programId == null || shown.programId.length in 1..200) &&
            day.year in 1..9999
    }.getOrDefault(false)
    /** Claude currently uses ISO civil dates; accept ISO instants too, preserving the source string. */
    fun instant(at: String): Instant = if (at.length == 10)
        LocalDate.parse(at).atStartOfDay().toInstant(ZoneOffset.UTC) else Instant.parse(at)
    fun valid(favorite: EditorialFavorite): Boolean = runCatching {
        favorite.format == 1 && validId(favorite.entryId) && favorite.addedAt.length <= 40 &&
            instant(favorite.addedAt).toEpochMilli() in -62135596800000L..253402300799999L
    }.getOrDefault(false)
}
