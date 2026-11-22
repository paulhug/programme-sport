package com.programmesport.adaptive

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.outing.OutingNotification
import com.programmesport.outing.OutdoorKind
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.util.ReflectionHelpers

/** Actual Service/NotificationManager/PendingIntent, synthetic provider only; no physical GPS or GPU. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=RecordingTestApplication::class)
@LooperMode(LooperMode.Mode.PAUSED)
class OutdoorNotificationReplacementJourneyTest {
    private val app get()=ApplicationProvider.getApplicationContext<RecordingTestApplication>()
    private fun await(message:String,condition:()->Boolean) {
        val end=System.nanoTime()+10_000_000_000L
        while(!condition() && System.nanoTime()<end) {shadowOf(Looper.getMainLooper()).idle();Thread.yield()}
        assertTrue(message,condition())
    }
    private fun notice():Notification?=app.getSystemService(NotificationManager::class.java).activeNotifications
        .singleOrNull {it.id==OutdoorRecordingService.NOTICE}?.notification
    private fun command(action:String,title:String="SYNTHETIC sortie"):Intent {
        OutdoorRecordingService.command(app,action,OutdoorKind.WALK,title)
        return requireNotNull(shadowOf(app).nextStartedService)
    }
    private fun barrier(service:OutdoorRecordingService) {
        val done=CompletableDeferred<Unit>()
        val work: suspend (OutdoorRecordingWorkScope) -> Unit = { done.complete(Unit); Unit }
        service.javaClass.getDeclaredMethod("enqueue", OutdoorRecordingWorkScope::class.java,
            kotlin.jvm.functions.Function2::class.java).apply { isAccessible = true }
            .invoke(service, OutdoorRecordingWorkScope(null, null), work)
        await("Real command actor drained") {done.isCompleted}
    }
    private fun destroy(owner:ServiceController<OutdoorRecordingService>) {
        owner.destroy()
        await("Old service teardown completed") {app.outdoorRecordingScope.coroutineContext[Job]?.children?.none {!it.isCompleted}!=false}
    }
    @Test fun oldOpenAndPauseKeepTheirRealOutingAfterStopAndTheNextServiceNotification() {
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.POST_NOTIFICATIONS)
        val gps=shadowOf(app.getSystemService(LocationManager::class.java))
        gps.setLocationEnabled(true);gps.setProviderEnabled(LocationManager.GPS_PROVIDER,true)
        gps.setProviderEnabled(LocationManager.NETWORK_PROVIDER,false)
        val runtime=app.outdoorRecording
        var first:ServiceController<OutdoorRecordingService>?=Robolectric.buildService(OutdoorRecordingService::class.java).create()
        var second:ServiceController<OutdoorRecordingService>?=null
        try {
            val a=requireNotNull(first).get()
            a.onStartCommand(command(OutdoorRecordingService.START,"SYNTHETIC source A"),0,1)
            await("A publishes its actual source notification") {
                val id=runtime.state.value.metadata?.id
                id!=null && runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && notice()?.contentIntent?.let {
                    shadowOf(it).savedIntent.getStringExtra(OutingNotification.EXTRA_ID)==id
                }==true
            }
            barrier(a)
            val idA=requireNotNull(runtime.state.value.metadata).id
            val cardA=requireNotNull(notice())
            val oldOpen=cardA.contentIntent
            val oldPause=cardA.actions.single {it.title.toString()==OutingNotification.ACTION_PAUSE}.actionIntent
            a.onStartCommand(command(OutdoorRecordingService.STOP),0,2)
            await("A STOP committed") {runtime.state.value.phase==OutdoorRecordingPhase.FINISHED}
            barrier(a);destroy(requireNotNull(first));first=null
            second=Robolectric.buildService(OutdoorRecordingService::class.java).create()
            val b=requireNotNull(second).get()
            b.onStartCommand(command(OutdoorRecordingService.START,"SYNTHETIC source B"),0,3)
            await("B publishes another actual source notification") {
                val id=runtime.state.value.metadata?.id
                id!=null && id!=idA && runtime.state.value.phase==OutdoorRecordingPhase.RECORDING && notice()?.contentIntent?.let {
                    shadowOf(it).savedIntent.getStringExtra(OutingNotification.EXTRA_ID)==id
                }==true
            }
            barrier(b)
            val idB=requireNotNull(runtime.state.value.metadata).id
            val cardB=requireNotNull(notice())
            val before=runtime.state.value;val journal=runtime.store.readJournal(idB);val marks=runtime.store.readMarks(idB)
            assertNotEquals(oldOpen,cardB.contentIntent)
            assertEquals(idA,shadowOf(oldOpen).savedIntent.getStringExtra(OutingNotification.EXTRA_ID))
            assertEquals(idA,shadowOf(oldPause).savedIntent.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            assertFalse(cardB.actions.any {it.title.toString()=="Terminer"})
            oldOpen.send()
            val opened=requireNotNull(shadowOf(app).nextStartedActivity)
            assertEquals(idA,opened.getStringExtra(OutingNotification.EXTRA_ID))
            assertNull("Opening an old exact source is navigation only",shadowOf(app).nextStartedService)
            oldPause.send()
            val late=requireNotNull(shadowOf(app).nextStartedService)
            assertEquals(idA,late.getStringExtra(OutdoorRecordingService.COMMAND_RECORDING_ID))
            b.onStartCommand(late,0,4);barrier(b)
            assertEquals(before,runtime.state.value)
            assertEquals(journal,runtime.store.readJournal(idB));assertEquals(marks,runtime.store.readMarks(idB))
            assertTrue(runtime.serviceAttached);assertFalse(shadowOf(b).isStoppedBySelf)
            cardB.contentIntent.send()
            assertEquals(idB,requireNotNull(shadowOf(app).nextStartedActivity).getStringExtra(OutingNotification.EXTRA_ID))
            b.onStartCommand(command(OutdoorRecordingService.PAUSE),0,5)
            await("B's fresh command still works") {runtime.state.value.phase==OutdoorRecordingPhase.PAUSED}
            b.onStartCommand(command(OutdoorRecordingService.STOP),0,6)
            await("B can still finish through its exact current command") {runtime.state.value.phase==OutdoorRecordingPhase.FINISHED}
            assertEquals(setOf(idA,idB),runtime.store.ids().toSet())
        } finally {second?.let(::destroy);first?.let(::destroy)}
    }
}
