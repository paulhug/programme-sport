package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class TcxActivityImportTest {
    private val now=Instant.parse("2026-09-19T12:00:00Z").toEpochMilli()
    private fun xml(laps:String)="""<TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2"><Activities><Activity Sport="Running"><Id>2026-09-18T10:00:00Z</Id>$laps</Activity></Activities></TrainingCenterDatabase>""".toByteArray()

    @Test fun extensionElementsCannotInjectActivityOrLapTotals() {
        val original=xml("<Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap>").decodeToString()
        val injected=original.replace("</Lap>", "<Extensions><Lap><DistanceMeters>900000</DistanceMeters><TotalTimeSeconds>99</TotalTimeSeconds></Lap></Extensions></Lap>")
        val foreign=original.replace("</Lap>", "<e:DistanceMeters xmlns:e=\"urn:untrusted\">900000</e:DistanceMeters></Lap>")
        for (text in listOf(injected, foreign)) {
            val a=TcxActivityImport.parse(text.toByteArray(),now).single().activity
            assertEquals(2000.0,a.distanceM!!,0.0);assertEquals(600L,a.duration)
        }
        val wrapped=original.replace("<Activities>","<Extensions><Activities>").replace("</Activities>","</Activities></Extensions>")
        assertThrows(IllegalArgumentException::class.java) { TcxActivityImport.parse(wrapped.toByteArray(),now) }
        val badNamespace=original.replace("http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2","urn:untrusted")
        assertThrows(IllegalArgumentException::class.java) { TcxActivityImport.parse(badNamespace.toByteArray(),now) }
    }

    @Test fun invalidReceptionTimestampCannotOverflowFutureDateGuard() {
        for(at in listOf(-1L,Long.MAX_VALUE,253402300800000L)) assertThrows(IllegalArgumentException::class.java) {TcxActivityImport.parse(xml("<Lap/>"),at)}
    }
    @Test fun duplicateLapMetricsCannotMakeAnIncompleteTotalAppearComplete() {
        for (metric in listOf("DistanceMeters", "TotalTimeSeconds")) {
            val bytes=xml("<Lap><$metric>10</$metric><$metric>20</$metric></Lap><Lap/>")
            assertThrows(IllegalArgumentException::class.java) {TcxActivityImport.parse(bytes,now)}
        }
    }
    @Test fun declaredSportIsNeverSilentlyTruncated() {
        val declared="SYNTHETIC sport " + "x".repeat(101)
        val bytes=xml("<Lap/>").decodeToString().replace("Sport=\"Running\"","Sport=\"$declared\"").toByteArray()
        assertThrows(IllegalArgumentException::class.java) {TcxActivityImport.parse(bytes,now)}
        val valid=xml("<Lap/>").decodeToString().replace("Sport=\"Running\"","Sport=\"Marche d’été\"").toByteArray()
        assertTrue(TcxActivityImport.parse(valid,now).single().activity.notes!!.contains("Marche d’été"))
    }
    @Test fun `lap totals are used once and trackpoint distances are not added`() {
        val bytes=xml("<Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters><Track><Trackpoint><DistanceMeters>1000</DistanceMeters></Trackpoint></Track></Lap><Lap><TotalTimeSeconds>300</TotalTimeSeconds><DistanceMeters>1000</DistanceMeters></Lap>")
        val first=TcxActivityImport.parse(bytes,now).single()
        assertEquals(900L,first.activity.duration)
        assertEquals(3000.0,first.activity.distanceM!!,0.0)
        assertNull(first.activity.rpe)
        assertEquals(first.id,TcxActivityImport.parse(bytes,now+1).single().id)
    }
    @Test fun `missing lap metrics remain unknown rather than reporting a partial total`() {
        val a=TcxActivityImport.parse(xml("<Lap><DistanceMeters>2000</DistanceMeters></Lap><Lap><TotalTimeSeconds>20</TotalTimeSeconds></Lap>"),now).single().activity
        assertNull(a.duration);assertNull(a.distanceM)
    }
    @Test fun `external entities and future timestamps are rejected`() {
        assertThrows(IllegalArgumentException::class.java) {TcxActivityImport.parse("<!DOCTYPE x SYSTEM 'file:///etc/passwd'><x/>".toByteArray(),now)}
        assertThrows(IllegalArgumentException::class.java) {TcxActivityImport.parse(xml("<Lap/>").decodeToString().replace("2026-09-18","2027-09-18").toByteArray(),now)}
    }

    @Test fun aRunIsAttachedToItsCivilDayInTheImportZoneNotUtc() {
        val bytes=xml("<Lap><TotalTimeSeconds>600</TotalTimeSeconds><DistanceMeters>2000</DistanceMeters></Lap>")
        assertEquals("Europe/Paris",TcxActivityImport.parse(bytes,now,"Europe/Paris") {}.single().activity.zone)
        assertEquals("America/New_York",TcxActivityImport.parse(bytes,now,"America/New_York") {}.single().activity.zone)
    }
}
