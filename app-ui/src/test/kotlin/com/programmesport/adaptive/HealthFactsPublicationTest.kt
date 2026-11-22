package com.programmesport.adaptive

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.math.BigDecimal
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthFactsPublicationTest {
    private val day=LocalDate.of(2026,3,29)
    private val paris=ZoneId.of("Europe/Paris")
    private val measured=Instant.parse("2026-03-28T23:30:00Z")
    private val arguments=buildJsonObject { put("mesure","poids");put("periode","aujourd_hui") }
    private fun weight(version:Int=1)=HealthFactFixture.record(id="SYNTHETIC-weight",a=measured,b=measured,
        type="WeightRecord",version=version,fields=buildJsonObject {
            put("weight",buildJsonObject { put("value",if(version==1)73.4 else 74.8);put("unit","kg") })
        })

    @Test fun revocationWhileOpeningNeverPublishesFacts()=runBlocking {
        HealthFactDatabase().use { db ->
            HealthFactFixture.put(db.data,listOf(weight()))
            var allowed=true
            val answer=HealthFactsTool(open={allowed=false;db.data},permitted={allowed},zone=paris,today={day}).run(arguments)
            assertTrue(answer.text,answer.text.contains("désactivé"));assertFalse(answer.text.contains("73,4"))
        }
    }

    @Test fun finalSuspendedConsentCheckCannotPublishSourcesReplacedDuringThatCheck()=runBlocking {
        HealthFactDatabase().use { db ->
            HealthFactFixture.put(db.data,listOf(weight()))
            var checks=0
            val answer=HealthFactsTool(open={db.data},permitted={
                checks++;if(checks==3)HealthFactFixture.put(db.data,listOf(weight(2)));true
            },zone=paris,today={day}).run(arguments)
            assertEquals(3,checks)
            assertTrue(answer.text,answer.text.contains("ont changé"));assertFalse(answer.text.contains("73,4"))
        }
    }

    @Test fun revokedAndRegrantedAuthorizationStillRetiresTheOldRead()=runBlocking {
        HealthFactDatabase().use { db ->
            HealthFactFixture.put(db.data,listOf(weight()))
            var epoch=Any()
            val answer=HealthFactsTool(open={epoch=Any();db.data},permitted={true},accessRevision={epoch},zone=paris,today={day}).run(arguments)
            assertTrue(answer.text,answer.text.contains("désactivé"));assertFalse(answer.text.contains("73,4"))
        }
    }

    @Test fun configuredCivilDayIncludesTheUtcPreviousDayAcrossDst()=runBlocking {
        HealthFactDatabase().use { db ->
            HealthFactFixture.put(db.data,listOf(weight()))
            val answer=HealthFactsTool(open={db.data},permitted={true},currentZone={paris},today={day}).run(arguments)
            assertTrue(answer.text,answer.text.contains("73,4 kg"))
            assertTrue(answer.text,answer.text.contains("2026-03-29"))
        }
    }

    @Test fun zoneChangeDuringReadWithdrawsTheOldCivilWindow()=runBlocking {
        HealthFactDatabase().use { db ->
            HealthFactFixture.put(db.data,listOf(weight()))
            var zone=paris
            val answer=HealthFactsTool(open={zone=ZoneOffset.UTC;db.data},permitted={true},currentZone={zone},today={day}).run(arguments)
            assertTrue(answer.text,answer.text.contains("fuseau"));assertFalse(answer.text.contains("73,4"))
        }
    }

    @Test fun invalidPeriodDoesNotSilentlyReadSevenDays()=runBlocking {
        var opened=false
        val answer=HealthFactsTool(open={opened=true;error("SYNTHETIC forbidden open")},permitted={true})
            .run(buildJsonObject { put("mesure","poids");put("periode","invalid") })
        assertFalse(opened);assertTrue(answer.text.contains("Période attendue"))
    }

    @Test fun metricEarlyReturnRevalidatesSourcesAfterFinalConsentSuspension()=runBlocking {
        HealthFactDatabase().use { db ->
            val original=weight()
            HealthFactFixture.put(db.data,listOf(original))
            val context=AssistantHealthMetricContext("weight",HealthMetricExplorer.sourceKey(original),"kg",
                day.atStartOfDay(paris).toInstant().toEpochMilli(),day.plusDays(1).atStartOfDay(paris).toInstant().toEpochMilli())
            var checks=0
            val answer=AssistantHealthArchive(open={db.data},permitted={
                checks++;if(checks==2)HealthFactFixture.put(db.data,listOf(weight(2)));true
            }).read(AssistantHealthScope(AssistantHealthNeed.METRIC,Instant.ofEpochMilli(context.from),
                Instant.ofEpochMilli(context.until),paris,true,metric=context))
            assertEquals(2,checks)
            assertTrue(answer.text,answer.text.contains("ont changé"));assertFalse(answer.text.contains("73,4"))
        }
    }

    @Test fun dailyCacheKeepsRealZeroUnknownAbsentAndDstCurrentDayIncomplete()=runBlocking {
        HealthFactDatabase().use { db ->
            fun total(day:LocalDate,value:Double?,readAt:Instant)=HealthConnectDailyTotal("StepsRecord",day.toString(),paris.id,value,"count",readAt.toString())
            db.data.putHealthConnectDailyTotals(listOf(
                total(day.minusDays(2),null,measured),
                total(day.minusDays(1),0.0,day.atStartOfDay(paris).toInstant()),
                total(day,1200.0,Instant.parse("2026-03-29T12:00:00Z"))))
            val read=HealthFacts.steps(db.data,HealthFacts.Window.lastDays(3,day),paris)
            assertFalse(read.limited)
            val days=read.data!!.single().days
            assertEquals(listOf(day.minusDays(1),day),days.map { it.day })
            assertEquals(BigDecimal.ZERO,days.first().receivedTotal)
            assertTrue(days.first().covered);assertFalse(days.last().covered)
            assertTrue(HealthFactsText.steps(read).contains("journée incomplète"))
        }
    }

    @Test fun archiveEpochRetiresAReadEvenWhenConsentWasRegranted()=runBlocking {
        HealthFactDatabase().use { db ->
            var epoch=Any()
            val answer=AssistantHealthArchive(open={epoch=Any();db.data},permitted={true},accessRevision={epoch})
                .read(AssistantHealthScope(AssistantHealthNeed.RUN_DISTANCE,measured,measured.plusSeconds(86400),ZoneOffset.UTC))
            assertTrue(answer.text,answer.text.contains("désactivé"))
            assertFalse(answer.text.contains("Distance de course enregistrée"))
        }
    }

    @Test fun healthToolParsesMonthInSelectedZoneInsteadOfDeviceZone()=runBlocking {
        val zone=ZoneId.of("Pacific/Kiritimati")
        var observed:AssistantHealthScope?=null
        val tool=HealthTool(AssistantHealthPort { scope ->
            observed=scope;AssistantHealthAnswer("SYNTHETIC",emptyList())
        },currentZone={zone},now={Instant.parse("2026-03-31T12:00:00Z")})
        tool.run(buildJsonObject { put("question","Combien ai-je couru ce mois ?") })
        assertEquals(zone,observed!!.zone)
        assertEquals(LocalDate.of(2026,4,1).atStartOfDay(zone).toInstant(),observed!!.from)
        assertEquals(LocalDate.of(2026,5,1).atStartOfDay(zone).toInstant(),observed!!.until)
    }

    @Test fun healthToolWithdrawsPortAnswerIfZoneChangedDuringSuspension()=runBlocking {
        var zone=paris
        val tool=HealthTool(AssistantHealthPort {
            zone=ZoneOffset.UTC;AssistantHealthAnswer("SYNTHETIC PRIVATE 73,4",emptyList())
        },currentZone={zone},now={measured})
        val answer=tool.run(buildJsonObject { put("question","Combien ai-je couru ce mois ?") })
        assertTrue(answer.text.contains("fuseau"));assertFalse(answer.text.contains("73,4"))
    }

    @Test fun canonicalConsentRevisionCannotBeConflatedByRevokeAndRegrant()=runBlocking {
        val journal=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(journal)
            repo.updateSettings {it.copy(assistantHealthAccess=true)}
            val expected=repo.currentKinds(setOf("settings")).single().id
            assertTrue(healthAssistantReadAllowed(expected,repo.currentKinds(setOf("settings"))))
            HealthFactDatabase().use { db ->
                HealthFactFixture.put(db.data,listOf(weight()))
                var checks=0
                val answer=HealthFactsTool(open={db.data},permitted={
                    checks++
                    if(checks==3) {
                        // No StateFlow collection between these two committed changes.
                        repo.updateSettings {it.copy(assistantHealthAccess=false)}
                        repo.updateSettings {it.copy(assistantHealthAccess=true)}
                    }
                    healthAssistantReadAllowed(expected,repo.currentKinds(setOf("settings")))
                },zone=paris,today={day}).run(arguments)
                assertEquals(3,checks)
                assertTrue(answer.text,answer.text.contains("désactivé"));assertFalse(answer.text.contains("73,4"))
                assertTrue(Snapshot(repo.currentKinds(setOf("settings")),true).settings.assistantHealthAccess)
            }
        } finally {journal.close()}
    }
}
