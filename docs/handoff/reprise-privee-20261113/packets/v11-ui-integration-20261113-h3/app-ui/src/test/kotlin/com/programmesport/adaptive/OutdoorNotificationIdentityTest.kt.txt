package com.programmesport.adaptive

import android.app.PendingIntent
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutingNotification
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Real Android PendingIntent matching/update semantics; no application/device/GPS execution claim. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class OutdoorNotificationIdentityTest {
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private val flags=PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    @Test fun reproductionExtrasAloneRetargetAnAlreadyIssuedAndroidOpenToken() {
        fun old(id:String)=Intent(app,MainActivity::class.java).setAction(OutingNotification.OPEN_ACTION)
            .addCategory(Intent.CATEGORY_LAUNCHER).putExtra(OutingNotification.EXTRA_ID,id)
        val a=PendingIntent.getActivity(app,0,old("SYNTHETIC-a"),flags)
        val b=PendingIntent.getActivity(app,0,old("SYNTHETIC-b"),flags)
        assertEquals("Android excludes extras from filter identity",a,b)
        assertEquals("SYNTHETIC-b",shadowOf(a).savedIntent.getStringExtra(OutingNotification.EXTRA_ID))
    }
    @Test fun hashCollidingRecordingNamesCannotRewriteTheOldOpenToken() {
        assertEquals("Aa".hashCode(),"BB".hashCode())
        val a=PendingIntent.getActivity(app,0,OutdoorNotificationIntents.open(app,"Aa","authority"),flags)
        val b=PendingIntent.getActivity(app,0,OutdoorNotificationIntents.open(app,"BB","authority"),flags)
        assertNotEquals(a,b)
        assertEquals("Aa",shadowOf(a).savedIntent.getStringExtra(OutingNotification.EXTRA_ID))
        assertEquals("BB",shadowOf(b).savedIntent.getStringExtra(OutingNotification.EXTRA_ID))
        assertTrue(a.isImmutable);assertTrue(b.isImmutable)
    }
    @Test fun sameRecordingUnderNewHashCollidingAuthorityCannotLaunderAnOldPauseTicket() {
        assertEquals("Aa".hashCode(),"BB".hashCode())
        val a=PendingIntent.getService(app,2,OutdoorNotificationIntents.pause(app,"same-source","Aa"),flags)
        val b=PendingIntent.getService(app,2,OutdoorNotificationIntents.pause(app,"same-source","BB"),flags)
        assertNotEquals(a,b)
        assertEquals("Aa",shadowOf(a).savedIntent.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
        assertEquals("BB",shadowOf(b).savedIntent.getStringExtra(OutdoorRecordingService.COMMAND_TICKET))
        assertTrue(a.isImmutable);assertTrue(b.isImmutable)
    }
    @Test fun repeatedPublicationOfTheExactSourceAuthorityReusesOneTokenWithoutRetargeting() {
        val first=PendingIntent.getActivity(app,0,OutdoorNotificationIntents.open(app,"source","authority"),flags)
        val updated=PendingIntent.getActivity(app,0,OutdoorNotificationIntents.open(app,"source","authority"),flags)
        assertEquals(first,updated)
        assertEquals("source",shadowOf(first).savedIntent.getStringExtra(OutingNotification.EXTRA_ID))
        val pause=OutdoorNotificationIntents.pause(app,"source","authority")
        assertEquals(OutdoorRecordingService.PAUSE,pause.action)
        assertEquals("source",pause.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
        assertFalse(shadowOf(first).savedIntent.filterEquals(pause))
    }
    @Test fun bootstrapNullAndLiteralStringsHaveDistinctAndroidIdentities() {
        val values=listOf<String?>(null,"","null","-1:","Aa","BB")
        val intents=values.map {OutdoorNotificationIntents.open(app,it,null)}
        intents.forEachIndexed {i,a -> intents.forEachIndexed {j,b -> assertEquals(i==j,a.filterEquals(b))}}
        assertFalse(OutdoorNotificationIntents.pause(app,"source",null)
            .filterEquals(OutdoorNotificationIntents.pause(app,"source","-1:")))
    }
}
