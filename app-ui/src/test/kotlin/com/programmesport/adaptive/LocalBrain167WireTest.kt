package com.programmesport.adaptive

import com.programmesport.*
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class LocalBrain167WireTest {
    @Test fun rawSentenceTimingRoundTripsAndOldReceiptsRemainUnmeasured() {
        val reply=ChatReply("SYNTHETIC",ChatStats(firstTokenMs=20,totalMs=100,rawFirstSentenceMs=70))
        val decoded=Codec.json.decodeFromString<ChatReplyWire>(Codec.json.encodeToString(ChatReplyWire.of(reply,"fixture"))).toDomain()
        assertEquals(70L,decoded.stats.rawFirstSentenceMs)
        assertEquals(20L,decoded.stats.firstTokenMs);assertEquals(100L,decoded.stats.totalMs)
        assertNull(Codec.json.decodeFromString<ChatReplyWire>("""{"text":"old"}""").toDomain().stats.rawFirstSentenceMs)
        assertNull(Codec.json.decodeFromString<AssistantEngineReport>("{}").rawFirstSentenceMs)
    }
    @Test fun preparedBriefAndActualBriefUseSameCapWhileDetailRemainsProfileBounded() {
        val profile=InferenceBudgets.PRUDENT
        val prepared=ChatConversation("synthetic","",emptyList(),0,outputTokens=AssistantPromptBudget.BRIEF_OUTPUT_TOKENS)
        val brief=prepared.copy(turnCount=1)
        assertEquals(chatOutputLimit(prepared,profile,profile.maxOutputToken),chatOutputLimit(brief,profile,profile.maxOutputToken))
        assertEquals(profile.maxOutputToken,chatOutputLimit(prepared.copy(outputTokens=null),profile,profile.maxOutputToken))
        assertTrue(chatOutputLimit(prepared.copy(outputTokens=99999),profile,99999)<=profile.maxOutputToken)
    }
}
