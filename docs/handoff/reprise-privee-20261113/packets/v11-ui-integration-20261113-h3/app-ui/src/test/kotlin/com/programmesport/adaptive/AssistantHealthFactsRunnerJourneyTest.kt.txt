package com.programmesport.adaptive

import android.app.Application
import com.programmesport.*
import com.programmesport.healtharchive.*
import java.time.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Actual archive DTO/store → production HealthFactsTool → Toolbox → Runner; no device/SDK/provider. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],manifest=Config.NONE,application=Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class AssistantHealthFactsRunnerJourneyTest {
    private val day=LocalDate.of(2026,3,29)
    private val zone=ZoneId.of("Europe/Paris")
    private val now=day.atTime(14,0).atZone(zone).toInstant()
    private val pack=ContentPack.load()
    private fun world():AssistantWorld {
        val settings=Settings(assistantHealthAccess=true,timeZoneId="America/New_York")
        return AssistantWorld(pack,Input(emptyList(),emptyList(),emptyList(),pack.equipment,settings),emptyList(),settings=settings,now=now.toEpochMilli(),zone=ZoneId.of(settings.timeZoneId))
    }
    private suspend fun answer(tool:HealthFactsTool,metric:String,reply:String):AssistantTurnRunner.Outcome {
        val backend=object:LocalChatBackend {
            override val modelId="synthetic-capture"
            override val supportsTools=true
            override suspend fun chat(conversation:ChatConversation,message:String,onChunk:(String)->Unit):ChatReply {
                requireNotNull(conversation.toolbox).execute(tool.spec.name,buildJsonObject {put("mesure",metric);put("periode","aujourd_hui")}.toString())
                return ChatReply(reply)
            }
        }
        return AssistantTurnRunner.run("Explique mes mesures Santé reçues aujourd’hui",world(),emptyList(),"synthetic-thread",
            "Synthetic instructions",backend,true,externalTools=listOf(tool))
    }
    @Test fun unknownAndAbsentDailyValuesNeverBecomeZeroAcrossTheRealToolRunnerPath()=runBlocking {
        HealthFactDatabase().use { db ->
            db.data.putHealthConnectDailyTotals(listOf(HealthConnectDailyTotal("DistanceRecord",day.toString(),zone.id,null,"m",now.toString())))
            val tool=HealthFactsTool(open={db.data},permitted={true},currentZone={zone},today={day})
            for((metric,claim) in listOf("pas" to "Tu as fait 0 pas aujourd’hui.","distance" to "Tu as parcouru 0 km aujourd’hui.","calories_actives" to "Tu as brûlé 0 calories aujourd’hui.")) {
                val result=answer(tool,metric,claim)
                assertFalse(result.answer,result.answer.contains(claim))
                assertTrue(result.answer,result.answer.contains("aucune",true)||result.answer.contains("absence",true))
                assertTrue(result.plan.facts.any {it.contains("Santé —")})
            }
        }
    }
    @Test fun actualZeroIsPreservedAndAnOldReadIsNotPromotedToCurrent()=runBlocking {
        HealthFactDatabase().use { db ->
            val readAt=day.atStartOfDay(zone).toInstant().plusSeconds(60)
            db.data.putHealthConnectDailyTotals(listOf(HealthConnectDailyTotal("StepsRecord",day.toString(),zone.id,0.0,"count",readAt.toString())))
            val result=answer(HealthFactsTool(open={db.data},permitted={true},currentZone={zone},today={day}),"pas",
                "Tu n’as pas marché aujourd’hui.")
            assertTrue(result.answer,result.answer.contains("0 pas reçus"))
            assertTrue(result.answer,result.answer.contains("journée incomplète"))
            assertTrue(result.answer,result.answer.contains(readAt.toString()))
            assertFalse(result.answer.contains("Tu n’as pas marché"))
        }
    }
    @Test fun consentEpochRevokedAndRegrantedDuringDailyAwaitWithdrawsValuesBeforeNarration()=runBlocking {
        HealthFactDatabase().use { db ->
            db.data.putHealthConnectDailyTotals(listOf(HealthConnectDailyTotal("DistanceRecord",day.toString(),zone.id,5432.0,"m",now.toString())))
            var epoch=Any()
            val tool=HealthFactsTool(open={db.data},permitted={true},currentZone={zone},today={day},accessRevision={epoch},sportPort={data->
                val original=HealthSportFacts.archive(data)
                object:HealthSportFacts.Port by original {
                    override suspend fun daily(window:HealthFacts.Window,zone:ZoneId):List<HealthConnectDailyTotal> {
                        val rows=original.daily(window,zone);epoch=Any();return rows
                    }
                }
            })
            val result=answer(tool,"distance","Tu as parcouru 5432 m aujourd’hui.")
            assertTrue(result.answer,result.answer.contains("désactivé"))
            assertFalse(result.answer.contains("5432"));assertFalse(result.answer.contains("0 km"))
        }
    }
    @Test fun allThirtyOneFamiliesRemainAvailableWithinTheRealToolBudget()=runBlocking {
        HealthFactDatabase().use { db ->
            val tool=HealthFactsTool(open={db.data},permitted={true},currentZone={zone},today={day})
            val result=answer(tool,"catalogue",AssistantHealthExplanation.paragraphs[1])
            assertEquals(31,HealthSportFacts.catalog.size)
            HealthSportFacts.catalog.forEach {assertTrue(it.type,result.answer.contains("[${it.type}]"))}
            assertFalse(result.answer.contains("trop volumineuse"))
        }
    }
}
