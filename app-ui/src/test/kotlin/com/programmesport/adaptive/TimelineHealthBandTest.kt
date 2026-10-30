package com.programmesport.adaptive

import com.programmesport.experience.health.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class TimelineHealthBandTest {
    private val zone=ZoneId.of("Europe/Paris")
    private val day=LocalDate.parse("2026-10-09")
    @Test fun boundedDailyReadKeepsSourcesHolesIntervalsAndCanonicalRevisions()=runBlocking {
        HealthFactDatabase().use { db ->
            val from=day.atStartOfDay(zone).toInstant();val until=day.plusDays(1).atStartOfDay(zone).toInstant()
            HealthFactFixture.put(db.data,listOf(
                HealthFactFixture.record("a",from,until,100,producer="SYNTHETIC.A"),
                HealthFactFixture.record("b",from,until,200,producer="SYNTHETIC.B"),
                HealthFactFixture.record("old",from.minusSeconds(86400*300),until.minusSeconds(86400*300),999)))
            val before=db.data.current(from,until)
            val result=readTimelineHealth(db.data,day,zone,until.plusSeconds(1))
            assertEquals(day.minusDays(6),result.from);assertEquals(day,result.through)
            assertEquals(2,result.scenes.size)
            assertEquals(setOf("100","200"),result.scenes.flatMap { it.slots }.filterIsInstance<DaySlot.Present>().map {it.value.stripTrailingZeros().toPlainString()}.toSet())
            assertTrue(result.scenes.all { it.slots.filterIsInstance<DaySlot.Absent>().size==6 })
            assertTrue(result.scenes.flatMap {it.slots}.filterIsInstance<DaySlot.Present>().all {it.evidenceRevision.isNotBlank()})
            assertEquals(before,db.data.current(from,until))
        }
    }
    @Test fun passiveReaderDoesNotCreateAnArchiveOrKey() {
        val base=androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir=java.io.File(base.cacheDir,"synthetic-passive-${java.util.UUID.randomUUID()}").apply {mkdirs()}
        val context=object:android.content.ContextWrapper(base) {
            override fun getApplicationContext():android.content.Context=this
            override fun getNoBackupFilesDir():java.io.File=dir
        }
        com.programmesport.healtharchive.HealthDataFiles.close()
        try {
            assertNull(com.programmesport.healtharchive.HealthDataFiles.openExisting(context))
            assertTrue(dir.listFiles().orEmpty().isEmpty())
        } finally {dir.delete()}
    }
    @Test fun deniedReadNeverOpensArchiveQueries()=runBlocking {
        HealthFactDatabase().use { db ->
            db.reset()
            val result=readTimelineHealth(db.data,day,zone,day.atStartOfDay(zone).toInstant(),allowed=false)
            assertEquals(0,db.queries);assertTrue(result.scenes.isEmpty());assertTrue(result.status.contains("désactivée"))
        }
    }
    @Test fun emptyWindowNeverInventsDailyZeros()=runBlocking {
        HealthFactDatabase().use { db ->
            val result=readTimelineHealth(db.data,day,zone,day.atStartOfDay(zone).toInstant())
            assertTrue(result.scenes.isEmpty());assertTrue(result.status.contains("Aucune mesure"))
        }
    }

    /** La bande ne relit pas l'archive à chaque minute : la clé change au jour civil seulement. */
    @Test fun bandKeyFollowsTheCivilDayNotTheMinute() {
        val revision=Any()
        val morning=day.atTime(9,0).atZone(zone).toInstant()
        val later=day.atTime(23,58).atZone(zone).toInstant()
        assertEquals(timelineHealthBandKey(true,day,day,zone,revision,morning),
            timelineHealthBandKey(true,day,day,zone,revision,later))
        assertNotEquals("le jour suivant est un autre livre (cases à venir décalées)",
            timelineHealthBandKey(true,day,day,zone,revision,morning),
            timelineHealthBandKey(true,day,day,zone,revision,later.plusSeconds(180)))
        // Fuseau respecté : minuit civil de Paris passe avant minuit UTC.
        val parisNewDay=day.plusDays(1).atStartOfDay(zone).toInstant()
        val stillSameUtcDay=parisNewDay.atZone(ZoneId.of("UTC")).toLocalDate()
        assertEquals(day,stillSameUtcDay)
        assertNotEquals(timelineHealthBandKey(true,day,day,zone,revision,parisNewDay.minusSeconds(1)),
            timelineHealthBandKey(true,day,day,zone,revision,parisNewDay))
        // Le consentement et la fenêtre restent des invalidations immédiates.
        assertNotEquals(timelineHealthBandKey(true,day,day,zone,revision,morning),
            timelineHealthBandKey(false,day,day,zone,revision,morning))
        assertNotEquals(timelineHealthBandKey(true,day,day,zone,revision,morning),
            timelineHealthBandKey(true,day.minusDays(1),day,zone,revision,morning))
    }

    /** Deux instants du même jour civil produisent le même livre : la clé au jour ne cache aucune différence. */
    @Test fun readsWithinTheSameCivilDayAreIdentical()=runBlocking {
        HealthFactDatabase().use { db ->
            val from=day.atStartOfDay(zone).toInstant();val until=day.plusDays(1).atStartOfDay(zone).toInstant()
            HealthFactFixture.put(db.data,listOf(
                HealthFactFixture.record("a",from.plusSeconds(3600),until.minusSeconds(3600),101,producer="SYNTHETIC.A")))
            val morning=day.atTime(8,12).atZone(zone).toInstant()
            val evening=day.atTime(22,41).atZone(zone).toInstant()
            assertEquals(readTimelineHealth(db.data,day,zone,morning),
                readTimelineHealth(db.data,day,zone,evening))
        }
    }
    @Test fun archiveRevisionZoneAndCivilDstDayRemainImmediateInvalidations() {
        val a=Instant.parse("2026-10-25T00:30:00Z")
        val b=Instant.parse("2026-10-25T01:30:00Z")
        val key=timelineHealthBandKey(true,day,day,zone,"revision-1",a)
        assertEquals(key,timelineHealthBandKey(true,day,day,zone,"revision-1",b))
        assertNotEquals(key,timelineHealthBandKey(true,day,day,zone,"revision-2",a))
        assertNotEquals(key,timelineHealthBandKey(true,day,day,ZoneId.of("UTC"),"revision-1",a))
        assertNotEquals(key,timelineHealthBandKey(false,day,day,zone,"revision-1",a))
        assertNotEquals(key,timelineHealthBandKey(true,day,day.plusDays(1),zone,"revision-1",a))
    }

}
