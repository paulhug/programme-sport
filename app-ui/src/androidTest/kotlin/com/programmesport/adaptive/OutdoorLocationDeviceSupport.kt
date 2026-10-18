package com.programmesport.adaptive

import android.app.NotificationManager
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/**
 * Outils des tests de localisation instrumentés. Positions synthétiques injectées par le fournisseur
 * de test Android (mock location accordé à la seule fixture debug par le script hôte). Aucune donnée
 * réelle, aucun réseau. Sur un appareil personnel ces tests ne doivent pas être lancés.
 */
object OutdoorLocationDevice {
    val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    val context:Context get()=instrumentation.targetContext
    val app get()=context.applicationContext as SportApplication
    val runtime get()=app.outdoorRecording
    val recordings get()=File(context.noBackupFilesDir,"outdoor-recordings")
    private val lm get()=context.getSystemService(LocationManager::class.java)

    fun shell(command:String):String {
        val pfd:ParcelFileDescriptor=instrumentation.uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(pfd).use {it.readBytes().toString(Charsets.UTF_8)}
    }
    fun waitUntil(label:String,timeoutMs:Long=60_000,condition:()->Boolean) {
        val end=SystemClock.uptimeMillis()+timeoutMs
        while(!condition()) {
            check(SystemClock.uptimeMillis()<end) {"Délai dépassé : $label"}
            SystemClock.sleep(200)
        }
    }
    fun installGpsTestProvider() {
        runCatching {lm.removeTestProvider(LocationManager.GPS_PROVIDER)}
        lm.addTestProvider(LocationManager.GPS_PROVIDER,false,false,false,false,true,true,true,
            ProviderProperties.POWER_USAGE_LOW,ProviderProperties.ACCURACY_FINE)
        lm.setTestProviderEnabled(LocationManager.GPS_PROVIDER,true)
    }
    fun removeGpsTestProvider() {runCatching {lm.removeTestProvider(LocationManager.GPS_PROVIDER)}}
    private var step=0
    /** One synthetic fix about 9 m north of the previous one, fresh by both clocks. */
    fun push(lat0:Double=45.0,lon:Double=6.0) {
        val l=Location(LocationManager.GPS_PROVIDER).apply {
            latitude=lat0+(step++)*0.00008;longitude=lon;accuracy=4f;altitude=300.0+step
            time=System.currentTimeMillis();elapsedRealtimeNanos=SystemClock.elapsedRealtimeNanos()
        }
        lm.setTestProviderLocation(LocationManager.GPS_PROVIDER,l)
    }
    /** Feeds n fixes spaced above the service's 2 s request interval. */
    fun feed(n:Int,spacingMs:Long=2300) {repeat(n) {push();SystemClock.sleep(spacingMs)}}
    fun notificationShown()=context.getSystemService(NotificationManager::class.java).activeNotifications.any {it.id==OutdoorRecordingService.NOTICE}
    fun serviceDump()=shell("dumpsys activity services ${context.packageName}/com.programmesport.adaptive.OutdoorRecordingService")
    /**
     * Block of our own ServiceRecord only. `dumpsys activity services` always prints a
     * "Last ANR service" header that may name another app's ServiceRecord.
     */
    private fun ownServiceBlock():String? {
        val lines=serviceDump().lines()
        val start=lines.indexOfFirst {it.contains("ServiceRecord{") && it.contains(context.packageName) && it.contains("OutdoorRecordingService")}
        if(start<0) return null
        val end=(start+1 until lines.size).firstOrNull {lines[it].contains("ServiceRecord{")} ?: lines.size
        return lines.subList(start,end).joinToString("\n")
    }
    fun serviceRunning()=ownServiceBlock()!=null
    fun foregroundLocationService():Boolean {val d=ownServiceBlock() ?: return false;return d.contains("isForeground=true") && Regex("types=0*8\\b").containsMatchIn(d)}
    /** Live listener registrations of this package (dumpsys location "listeners:" lines only, not the event log). */
    fun locationRequestsOfApp():List<String> {
        val live=Regex("^\\s+\\d+/"+Regex.escape(context.packageName)+"/[0-9A-Fa-f]+ Request\\[")
        return shell("dumpsys location").lines().filter {live.containsMatchIn(it)}
    }
    /** Pushes fixes until the condition holds: fixes sent before the service registers are legitimately dropped by Android. */
    fun feedUntil(label:String,timeoutMs:Long=90_000,condition:()->Boolean) {
        val end=SystemClock.uptimeMillis()+timeoutMs
        while(!condition()) {check(SystemClock.uptimeMillis()<end) {"Délai dépassé : $label"};push();SystemClock.sleep(2300)}
    }
    fun clearRecordings() {recordings.deleteRecursively()}
}
