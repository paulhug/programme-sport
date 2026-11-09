package com.programmesport.adaptive

import android.content.Context
import androidx.work.*
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.data.*
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.*
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

/** Work carries only an opaque token/step. Source selection and dates stay in SQLCipher. */
internal object SamsungManualImportWork {
    const val TAG="samsung-manual-import"
    private val appScope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
    private val localJobs=ConcurrentHashMap<String,Job>()
    /** Test isolation: local executions share the global execution lock of SamsungDurableImport.
     *  A job left by a previous test (on a closed database) must not hold it for the next one. */
    internal fun drainLocalJobsForTests() {
        runBlocking {withTimeoutOrNull(10_000) {localJobs.values.toList().forEach {it.cancelAndJoin()}}}
        localJobs.clear()
    }
    private fun source(context:Context,scope:CoroutineScope):SamsungReadTransport = object:SamsungReadTransport {
        private val delegate by lazy {SdkSamsungReadTransport(HealthDataService.getStore(context.applicationContext,scope))}
        override fun observed(trace:SamsungReadTrace)=delegate.observed(trace)
        override suspend fun granted(required:Set<Permission>)=delegate.granted(required)
        override suspend fun records(request:ReadDataRequest<HealthDataPoint>)=delegate.records(request)
        override suspend fun changes(request:ChangedDataRequest<HealthDataPoint>)=delegate.changes(request)
        override suspend fun aggregates(request:AggregateRequest<*>)=delegate.aggregates(request)
        override suspend fun profile(request:ReadDataRequest<UserDataPoint>)=delegate.profile(request)
        override suspend fun associated(request:AssociatedReadRequest)=delegate.associated(request)
    }
    private fun create(context:Context,data:HealthDataStore,scope:CoroutineScope)=SamsungDurableImport(data,source(context,scope),
        enqueue={token,step,delay->enqueue(context,token,step,delay)},cancelScheduled={token,_->
            withContext(Dispatchers.IO) {WorkManager.getInstance(context).cancelAllWorkByTag("$TAG-$token").result.get()}
        })
    suspend fun start(context:Context,choice:SamsungImportChoice):String=withContext(Dispatchers.IO) {
        create(context,HealthDataFiles.open(context),appScope).startManual(choice)
    }
    suspend fun resume(context:Context,retryTerminal:Boolean=false)=withContext(Dispatchers.IO) {
        val data=HealthDataFiles.openExisting(context) ?: return@withContext
        create(context,data,appScope).resumeManual(retryTerminal)
    }
    suspend fun cancel(context:Context)=withContext(Dispatchers.IO) {
        val data=HealthDataFiles.openExisting(context) ?: return@withContext
        create(context,data,appScope).cancelManual();Unit
    }
    /** Existing UI fixtures use the same durable state machine on an application-owned scope. */
    fun machine(context:Context,data:HealthDataStore,transport:SamsungReadTransport,
        importerFactory:((HealthDataStore,SamsungReadTransport)->SamsungDataImport)?=null):SamsungDurableImport {
        lateinit var machine:SamsungDurableImport
        machine=SamsungDurableImport(data,transport,importerFactory=importerFactory,
            enqueue={token,step,wait->
                val key="$token-$step"
                synchronized(localJobs) {
                    if(localJobs[key]?.isActive!=true) {
                        val task=appScope.launch(start=CoroutineStart.LAZY) {
                            delay(wait)
                            try {machine.execute(token,step)} finally {localJobs.remove(key)}
                        }
                        localJobs[key]=task;task.start()
                    }
                }
            },cancelScheduled={token,caller->
                localJobs.entries.filter {it.key.startsWith("$token-") && it.value!==caller}.map {it.value}.forEach {it.cancelAndJoin()}
            })
        return machine
    }
    internal suspend fun execute(context:Context,scope:CoroutineScope,token:String,step:Int) {
        val data=withContext(Dispatchers.IO) {HealthDataFiles.openExisting(context)} ?: return
        // No SDK client, permissions call or fresh database before this ownership check.
        if(!SamsungManualImports.acceptsWork(data,token))return
        create(context,data,scope).execute(token,step)
    }
    private suspend fun enqueue(context:Context,token:String,step:Int,delay:Long) {
        require(token.matches(Regex("[a-f0-9]{32}")) && step>=0 && delay>=0)
        val request=OneTimeWorkRequestBuilder<SamsungManualImportWorker>()
            .setInputData(workDataOf("manual" to token,"step" to step))
            .setInitialDelay(delay,TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS)
            .addTag(TAG).addTag("$TAG-$token").build()
        withContext(Dispatchers.IO) {WorkManager.getInstance(context)
            .enqueueUniqueWork("$TAG-$token-$step",ExistingWorkPolicy.KEEP,request).result.get()}
    }
}

class SamsungManualImportWorker(context:Context,parameters:WorkerParameters):CoroutineWorker(context,parameters) {
    override suspend fun doWork():Result=coroutineScope {
        val token=inputData.getString("manual") ?: return@coroutineScope Result.failure()
        val step=inputData.getInt("step",-1)
        if(!token.matches(Regex("[a-f0-9]{32}")) || step<0)return@coroutineScope Result.failure()
        samsungManualWorkerResult(runAttemptCount,token,step,
            operation={SamsungManualImportWork.execute(applicationContext,this,token,step)},
            fail={owner,expected->withContext(Dispatchers.IO) {
                HealthDataFiles.openExisting(applicationContext)?.let {SamsungDurableImport.failWork(it,owner,expected)}
            }})
    }
}

/** Real Worker outcome path; scheduling may already have committed a successor step. */
internal suspend fun samsungManualWorkerResult(attempt:Int,token:String,step:Int,
    operation:suspend()->Unit,fail:suspend(String,Int?)->Unit):ListenableWorker.Result {
    try {operation();return ListenableWorker.Result.success()}
    catch(cancelled:CancellationException) {throw cancelled}
    catch(error:Throwable) {
        if(com.programmesport.ScreenFailures.fatal(error))throw error
        val scheduling=error is HealthManualSchedulingFailure
        val transient=scheduling || error is java.io.IOException && error !is java.io.FileNotFoundException || error is android.os.DeadObjectException
        android.util.Log.w("SamsungHealthImport","stage=PREPARATION exception=${healthExceptionClass(error).className}")
        if(transient && attempt<2)return ListenableWorker.Result.retry()
        fail(token,if(scheduling)null else step)
        return ListenableWorker.Result.failure()
    }
}
