package com.programmesport

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class TcxActivityImportTest {
    private val now=Instant.parse("2026-09-19T12:00:00Z").toEpochMilli()
    private fun xml(laps:String)="""<TrainingCenterDatabase xmlns="http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2"><Activities><Activity Sport="Running"><Id>2026-09-18T10:00:00Z</Id>$laps</Activity></Activities></TrainingCenterDatabase>""".toByteArray()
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
}
