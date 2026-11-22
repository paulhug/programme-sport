package com.programmesport.adaptive

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.work.*
import com.programmesport.healtharchive.*
import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

/** Work input is opaque scheduling metadata only. Selection, dates and cursors stay encrypted. */
internal object HealthManualImportWork {
    const val TAG="health-manual-import"
    suspend fun machine(context:Context,token:String):HealthConnectDurableImport?=withContext(Dispatchers.IO) {
        manualWorkerAdmission(HealthDataFiles.openExisting(context),token) {create(context,it)}
    }
    private fun create(context:Context,data:HealthDataStore):HealthConnectDurableImport {
        val client=HealthConnectClient.getOrCreate(context)
        return HealthConnectDurableImport(data,AndroidHealthConnectArchiveTransport(client),access={types->
            val granted=client.permissionController.getGrantedPermissions()
            when {
                types.none {AndroidHealthConnectArchiveTransport.permission(it) in granted}->HealthManualAccess.DENIED
                HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND in granted ||
                    (context.applicationContext as? SportApplication)?.healthAuto?.foregroundVisible==true->HealthManualAccess.AVAILABLE
                else->HealthManualAccess.FOREGROUND_ONLY
            }
        },enqueue={token,step,delay->enqueue(context,token,step,delay)})
    }
    suspend fun start(context:Context,choice:HealthConnectImportChoice):String=withContext(Dispatchers.IO) {
        create(context,HealthDataFiles.open(context)).startManual(choice)
    }
    suspend fun resume(context:Context)=withContext(Dispatchers.IO) {
        val data=HealthDataFiles.openExisting(context) ?: return@withContext
        val state=HealthConnectDurableImport.latestManual(data) ?: return@withContext
        if(state.phase in setOf(HealthManualImportPhase.RUNNING,HealthManualImportPhase.RETRYING,HealthManualImportPhase.WAITING_FOREGROUND))
            create(context,data).resumeManual()
    }
    private suspend fun enqueue(context:Context,token:String,step:Int,delay:Long) {
        require(token.matches(Regex("[a-f0-9]{32}")) && step>=0 && delay>=0)
        val request=OneTimeWorkRequestBuilder<HealthManualImportWorker>()
            .setInputData(workDataOf("manual" to token,"step" to step))
            .setInitialDelay(delay,TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS)
            .addTag(TAG).addTag("$TAG-$token").build()
        withContext(Dispatchers.IO) {
            WorkManager.getInstance(context).enqueueUniqueWork("$TAG-$token-$step",ExistingWorkPolicy.KEEP,request)
                .result.get()
        }
    }
    suspend fun cancel(context:Context) {
        val token=withContext(Dispatchers.IO) {
            HealthDataFiles.openExisting(context)?.let {HealthConnectDurableImport.cancelManual(it)}
        } ?: return
        withContext(Dispatchers.IO) {WorkManager.getInstance(context).cancelAllWorkByTag("$TAG-$token").result.get()}
    }

}

class HealthManualImportWorker(context:Context,parameters:WorkerParameters):CoroutineWorker(context,parameters) {
    override suspend fun doWork():Result {
        val token=inputData.getString("manual") ?: return Result.failure()
        val step=inputData.getInt("step",-1)
        if(!token.matches(Regex("[a-f0-9]{32}")) || step<0)return Result.failure()
        var schedulingFailure=false
        val result=healthManualWorkerResult(runAttemptCount) {
            try {HealthManualImportWork.machine(applicationContext,token)?.execute(token,step)}
            catch(error:HealthManualSchedulingFailure) {schedulingFailure=true;throw error}
        }
        if(result==Result.failure())healthManualWorkerResult(2) {
            withContext(Dispatchers.IO) {
                HealthDataFiles.openExisting(applicationContext)?.let {
                    HealthConnectDurableImport.failWork(it,token,if(schedulingFailure)null else step)
                }
            }
        }
        return result
    }
}

/** Retired ownership is checked before creating or querying any SDK client. */
internal fun <T> manualWorkerAdmission(data:HealthDataStore?,token:String,create:(HealthDataStore)->T):T? =
    if(data==null || !HealthConnectDurableImport.acceptsWork(data,token))null else create(data)

/** Infrastructure retries are independent from the persisted per-family retry counters. */
internal suspend fun healthManualWorkerResult(attempt:Int,operation:suspend()->Unit):ListenableWorker.Result {
    try {operation();return ListenableWorker.Result.success()}
    catch(cancelled:CancellationException) {throw cancelled}
    catch(error:Throwable) {
        if(com.programmesport.ScreenFailures.fatal(error))throw error
        val transient=error is HealthManualSchedulingFailure ||
            error is java.io.IOException && error !is java.io.FileNotFoundException || error is android.os.DeadObjectException
        android.util.Log.w("HealthConnectImport","stage=PREPARATION code=HEALTH_IMPORT_STATE_ERROR exception=${healthExceptionClass(error).className}")
        return if(transient && attempt<2)ListenableWorker.Result.retry() else ListenableWorker.Result.failure()
    }
}
