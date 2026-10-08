package com.programmesport

import java.time.LocalDate
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class EditorialUserDataTest {
    @Test fun isoWeekKeysAndSourceDatesHaveOneStableMeaning() {
        val day=LocalDate.of(2027,1,1)
        assertEquals("2026-W53",EditorialUserData.week(day))
        val daily=EditorialShown("synthetic-a",day.toString(),EditorialSlot.DAILY,"2026-W53")
        assertTrue(EditorialUserData.valid(daily));assertEquals("daily-2027-01-01",daily.key)
        assertEquals("week-2026-W53",daily.copy(slot=EditorialSlot.WEEK_TITLE).key)
        assertFalse(EditorialUserData.valid(daily.copy(isoWeek="2027-W01")))
        assertFalse(EditorialUserData.valid(daily.copy(format=2)))
        assertFalse(EditorialUserData.valid(daily.copy(day="2027-02-30")))
        assertEquals(EditorialUserData.instant("2026-10-08"),EditorialUserData.instant("2026-10-08T00:00:00Z"))
    }
    @Test fun backupValidationRejectsFutureOrMismatchedMetadataBeforeRestoring() {
        val shown=EditorialShown("synthetic-a","2026-10-08",EditorialSlot.DAILY,"2026-W41")
        val at=EditorialUserData.instant(shown.day).toEpochMilli()
        val row=Entry("event",shown.key,"editorial_shown",at,1000,"UTC",Codec.json.encodeToString(shown))
        assertTrue(Journal.validate(listOf(row)).isEmpty())
        assertTrue(Journal.validate(listOf(row.copy(entity="different"))).isNotEmpty())
        assertTrue(Journal.validate(listOf(row.copy(at=1000))).isNotEmpty())
        assertTrue(Journal.validate(listOf(row.copy(payload=Codec.json.encodeToString(shown.copy(format=2))))).isNotEmpty())
        val fav=EditorialFavorite("synthetic-a","2026-10-08")
        val favorite=row.copy(id="favorite",entity=fav.entryId,kind="editorial_favorite",payload=Codec.json.encodeToString(fav))
        assertTrue(Journal.validate(listOf(favorite)).isEmpty())
        assertTrue(Journal.validate(listOf(favorite.copy(payload=Codec.json.encodeToString(fav.copy(addedAt="not-a-date"))))).isNotEmpty())
        assertTrue(Journal.validate(listOf(favorite.copy(deleted=true,payload="null"))).isEmpty())
    }
}
