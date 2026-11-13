package com.programmesport.adaptive

import android.app.Notification
import android.os.Parcel
import androidx.test.core.app.ApplicationProvider
import com.programmesport.*
import com.programmesport.outing.OutingNotification
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Actual Service notification builder + Android Notification/publicVersion/Parcelable.
 * Synthetic cards only; no GPS grant, recording start, provider, notification post or phone. SDK CI. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
class OutdoorNotificationPrivacyJourneyTest {
    private val secret="SYNTHETIC_PRIVATE_PLACE_NOTE_94731"
    private val id="11111111-2222-4333-8444-555555555555"
    private val departure=ZonedDateTime.of(2026,10,18,7,42,0,0,ZoneId.of("Europe/Paris")).toInstant().toEpochMilli()
    private fun measured()=OutingNotification.card(OutingNotification.Facts(id,retainedSamples=3,
        movingMs=600_000,distanceM=2400.0,plannedM=15000.0,placeTitle=secret,
        departureEpochMs=departure,departureZone=ZoneId.of("Europe/Paris")))
    private fun built(card:OutingNotification.Card,ongoing:Boolean=true,body:(Notification)->Unit) {
        val owner=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        try {
            // Private hook only in fixture; exercise the real production builder, never a copy.
            val method=OutdoorRecordingService::class.java.getDeclaredMethod("notification",
                OutingNotification.Card::class.java,java.lang.Boolean.TYPE).apply {isAccessible=true}
            body(method.invoke(owner.get(),card,ongoing) as Notification)
        } finally {owner.destroy()}
    }
    private fun redacted(public:Notification) {
        assertEquals(Notification.VISIBILITY_PUBLIC,public.visibility)
        assertEquals(0L,public.`when`);assertFalse(public.extras.getBoolean(Notification.EXTRA_SHOW_WHEN))
        val text=public.extras.toString()+public.tickerText?.toString().orEmpty()
        for(forbidden in listOf(secret,id,"2,4","07:42","15000","45.123","Europe/Paris"))
            assertFalse("Private token in public notification: $forbidden",text.contains(forbidden))
        assertNull(public.contentIntent);assertNull(public.deleteIntent);assertNull(public.fullScreenIntent)
        assertTrue(public.actions.isNullOrEmpty())
        assertNull(public.extras.getCharSequence(Notification.EXTRA_BIG_TEXT))
        assertNull(public.extras.getCharSequence(Notification.EXTRA_SUB_TEXT))
        assertFalse(public.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER))
        assertEquals(0,public.extras.getInt(Notification.EXTRA_PROGRESS_MAX,0))
    }

    @Test fun measuredDistanceAndDepartureStayPrivateWhileExistingRecordingTitleStaysPublic() {
        val card=measured()
        assertEquals("2,4 km mesurés · départ 07:42",card.text)
        built(card) {notification->
            assertEquals(Notification.VISIBILITY_PRIVATE,notification.visibility)
            assertEquals(card.title,notification.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(card.text,notification.extras.getCharSequence(Notification.EXTRA_TEXT))
            assertEquals(listOf("Pause","Ouvrir"),notification.actions.map {it.title.toString()})
            assertEquals(id,shadowOf(notification.contentIntent).savedIntent.getStringExtra(OutingNotification.EXTRA_ID))
            val public=requireNotNull(notification.publicVersion);redacted(public)
            assertEquals(OutingNotification.TITLE_RECORDING,public.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertNull(public.extras.getCharSequence(Notification.EXTRA_TEXT))
        }
    }
    @Test fun freeCardTitleAndTextCannotCrossThePublicBoundaryEvenForARecognizedKind() {
        val card=measured().copy(title=secret,text="$secret 45.123 2,4 km départ 07:42")
        built(card) {notification->
            assertEquals(card.title,notification.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(card.text,notification.extras.getCharSequence(Notification.EXTRA_TEXT))
            redacted(requireNotNull(notification.publicVersion))
        }
    }
    @Test fun everyStatusUsesOnlyItsClosedExistingPublicCue() {
        val expected=mapOf(
            OutingNotification.Kind.RECORDING to (OutingNotification.TITLE_RECORDING to null),
            OutingNotification.Kind.PAUSED to (OutingNotification.TITLE_PAUSED to OutingNotification.TEXT_PAUSED),
            OutingNotification.Kind.SIGNAL_LOST to (OutingNotification.TITLE_RECORDING to OutingNotification.TEXT_LOST),
            OutingNotification.Kind.LOW_ACCURACY to (OutingNotification.TITLE_RECORDING to OutingNotification.TEXT_ACCURACY),
            OutingNotification.Kind.PERMISSION_REVOKED to (OutingNotification.TEXT_PERMISSION to null),
            OutingNotification.Kind.SERVICE_INTERRUPTED to (OutingNotification.TEXT_SERVICE to null))
        val context=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        for(kind in OutingNotification.Kind.entries) {
            val public=OutdoorNotificationPrivacy.publicVersion(context,kind);redacted(public)
            assertEquals(expected.getValue(kind).first,public.extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(expected.getValue(kind).second,public.extras.getCharSequence(Notification.EXTRA_TEXT))
        }
    }
    @Test fun stoppedNotificationKeepsItsExistingOpenActionAndStaticPublicServiceNotice() {
        val card=OutingNotification.card(OutingNotification.Facts(outingId=id,stop=OutingNotification.Stop.SERVICE))
        built(card,ongoing=false) {notification->
            assertEquals(0,notification.flags and Notification.FLAG_ONGOING_EVENT)
            assertTrue(notification.flags and Notification.FLAG_AUTO_CANCEL!=0)
            assertEquals(listOf("Ouvrir"),notification.actions.map {it.title.toString()})
            assertEquals(OutingNotification.OPEN_ACTION,shadowOf(notification.contentIntent).savedIntent.action)
            redacted(notification.publicVersion)
            assertEquals(OutingNotification.TEXT_SERVICE,notification.publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE))
        }
    }
    @Test fun androidParcelableKeepsThePrivateAndPublicVersionsSeparated() {
        built(measured()) {notification->
            val parcel=Parcel.obtain()
            try {
                notification.writeToParcel(parcel,0);parcel.setDataPosition(0)
                val transferred=Notification.CREATOR.createFromParcel(parcel)
                assertEquals(measured().text,transferred.extras.getCharSequence(Notification.EXTRA_TEXT))
                redacted(requireNotNull(transferred.publicVersion))
                assertEquals(listOf("Pause","Ouvrir"),transferred.actions.map {it.title.toString()})
            } finally {parcel.recycle()}
        }
    }
    @Test fun existingLiveSessionPublicNotificationStillExcludesItsPrivateExerciseAndPlan() {
        val context=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
        val step=Step("SYNTHETIC-step","pushup",Block.MAIN,1,reps=5,rest=60,instruction="",purpose="")
        val plan=Plan("SYNTHETIC-plan",secret,"strength",listOf(step))
        val session=SessionReducer.start("SYNTHETIC-session",plan,1000).copy(current=step.id,stage=Stage.WORK)
        val notification=ActiveSessionNotification.build(context,session,BenchmarkClock(2000,1000,"SYNTHETIC-boot")) {secret}
        assertEquals(Notification.VISIBILITY_PRIVATE,notification.visibility)
        assertEquals("Programme Sport",notification.publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals("Séance en cours",notification.publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT))
        assertFalse(notification.publicVersion.extras.toString().contains(secret));assertTrue(notification.publicVersion.actions.isNullOrEmpty())
    }
}
