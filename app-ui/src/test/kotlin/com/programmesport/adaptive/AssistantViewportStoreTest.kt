package com.programmesport.adaptive

import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class AssistantViewportStoreTest {
    @Test fun onlyMetadataSurvivesReopenPerConversation() {
        val context=ApplicationProvider.getApplicationContext<android.content.Context>()
        context.getSharedPreferences("assistant-viewport",0).edit().clear().commit()
        val marker=AssistantViewport("synthetic-turn",15,40,false,1000)
        AssistantViewportStore(context).save("synthetic-thread",marker)
        assertEquals(marker.copy(historical=AssistantHistoryAnchor("synthetic-turn",15,40)),AssistantViewportStore(context).load("synthetic-thread"))
        assertNull(AssistantViewportStore(context).load("other-thread"))
    }
    @Test fun recentResumeAfterSeveralDaysKeepsHistoricalBookmarkAndLegacyMarkers() {
        val context=ApplicationProvider.getApplicationContext<android.content.Context>()
        val store=AssistantViewportStore(context)
        val old=AssistantViewport("SYNTHETIC-old",25,60,false,1000)
        store.save("SYNTHETIC-resume",old)
        assertNull(AssistantViewportPolicy.restore(store.load("SYNTHETIC-resume"),1000+3*86400000L))
        store.save("SYNTHETIC-resume",AssistantViewport("SYNTHETIC-recent",0,20,true,1000+3*86400000L))
        assertEquals(AssistantHistoryAnchor("SYNTHETIC-old",25,60),store.load("SYNTHETIC-resume")!!.historical)
        val legacy=Codec.json.decodeFromString<AssistantViewport>("""{"anchor":"old","offset":0,"loadedCount":20,"atBottom":false,"lastSeen":1}""")
        assertNull(legacy.historical)
    }
    @Test fun retentionBoundsMarkersRatherThanTranscript() {
        val context=ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs=context.getSharedPreferences("assistant-viewport",0);prefs.edit().clear().commit()
        val store=AssistantViewportStore(context)
        repeat(40) { store.save("thread-$it",AssistantViewport("turn-$it",0,20,true,it.toLong())) }
        assertEquals(32,prefs.all.size);assertNull(store.load("thread-0"));assertNotNull(store.load("thread-39"))
    }
    @Test fun corruptJsonWrongPreferenceTypeAndInvalidNestedMetadataAreIgnored() {
        val context=ApplicationProvider.getApplicationContext<android.content.Context>()
        val prefs=context.getSharedPreferences("assistant-viewport",0);prefs.edit().clear().commit()
        val store=AssistantViewportStore(context)
        store.save("corrupt",AssistantViewport("old",0,20,false,1000))
        val key=prefs.all.keys.single()
        for (value in listOf("{broken", """{"anchor":"old","offset":-1,"loadedCount":20,"atBottom":false,"lastSeen":1}""",
            """{"anchor":"old","offset":0,"loadedCount":20,"atBottom":false,"lastSeen":1,"historical":{"anchor":"","offset":0,"loadedCount":20}}""")) {
            prefs.edit().putString(key,value).commit();assertNull(store.load("corrupt"))
        }
        prefs.edit().putInt(key,7).commit();assertNull(store.load("corrupt"))
        repeat(40) { store.save("new-$it",AssistantViewport("turn-$it",0,20,true,1000L+it)) }
        assertEquals(32,prefs.all.size)
    }
}
