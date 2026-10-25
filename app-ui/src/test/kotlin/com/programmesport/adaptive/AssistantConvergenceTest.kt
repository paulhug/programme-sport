package com.programmesport.adaptive

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class AssistantConvergenceTest {
    @Test fun currentSportEngagementsReachTheRealTurnAndDeletionIsNotReplayed() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load();val zone=ZoneId.systemDefault()
            val tomorrow=LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val engagement=SportEngagement("fixture-club","Natation club vérifiée","swim",SportEngagement.Recurrence.ONE_OFF,
                dayAt=tomorrow,startMinute=1080,minutes=60,zoneId=zone.id)
            repo.saveSportEngagement(engagement)
            var state=Snapshot(repo.current(),true)
            assertEquals(repo.sportSnapshot(pack).engagements,assistantWorld(state,pack,System.currentTimeMillis()).engagements)
            val before=repo.current().filter {it.kind!="assistant" && !it.kind.startsWith("assistant_")}
            val reply=interpretAssistant(repo,state,pack,null,"Mon planning ?","fixture-planning")
            assertTrue(reply.turn.answer,reply.turn.answer.contains(engagement.label))
            assertTrue(reply.proposal.intents.isEmpty())
            assertEquals(before,repo.current().filter {it.kind!="assistant" && !it.kind.startsWith("assistant_")})
            repo.delete("sport_engagement",engagement.id)
            state=Snapshot(repo.current(),true)
            assertTrue(assistantWorld(state,pack,System.currentTimeMillis()).engagements.isEmpty())
            val removed=interpretAssistant(repo,state,pack,null,"Mon planning ?","fixture-after-deletion")
            assertFalse(removed.turn.answer.contains(engagement.label))
        } finally {db.close()}
    }
    @Test fun actualSavedActivityIsReadableWithConsentAndOutdoorRemainsProtectedWhenRevoked() = runBlocking {
        val db=Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),LocalDatabase::class.java).build()
        try {
            val repo=Repository(db);val pack=ContentPack.load();val now=System.currentTimeMillis()
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=true)))
            repo.saveActivity(Activity("outdoor:fixture","run",now-60_000,"UTC",duration=1800,distanceM=6000.0,
                sources=listOf(Source(Origin.MEASURED,"Outdoor GPS","fixture-gps",now-60_000))))
            val allowed=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,"Ma dernière séance ?","fixture-allowed")
            assertTrue(allowed.turn.answer,allowed.turn.answer.contains("6 km"))
            assertTrue(allowed.proposal.intents.isEmpty())
            repo.put("settings","preferences",Codec.json.encodeToString(Settings(assistantHealthAccess=false)))
            val denied=interpretAssistant(repo,Snapshot(repo.current(),true),pack,null,"Mes sorties ?","fixture-denied")
            assertFalse(denied.turn.answer.contains("6 km"))
            assertFalse(denied.plan.facts.any {it.contains("6 km")})
            assertEquals(1,Snapshot(repo.current(),true).activities.size)
        } finally {db.close()}
    }
    @Test fun outputCeilingSurvivesProcessWireAndNeverExceedsTheProfile() {
        val c=ChatConversation("fixture","",emptyList(),0,outputTokens=192)
        val round=Codec.json.decodeFromString<ChatConversationWire>(Codec.json.encodeToString(ChatConversationWire.of(c))).toDomain()
        assertEquals(192,round.outputTokens)
        val budget=InferenceBudgets.PRUDENT
        assertEquals(minOf(192,budget.maxOutputToken),chatOutputLimit(round,budget,Int.MAX_VALUE))
        assertEquals(32,chatOutputLimit(round,budget,32))
        assertEquals(budget.maxOutputToken,chatOutputLimit(round.copy(outputTokens=null),budget,Int.MAX_VALUE))
        assertTrue(runCatching {chatOutputLimit(round.copy(outputTokens=0),budget,256)}.isFailure)
    }
}
