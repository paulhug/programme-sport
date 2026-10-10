package com.programmesport

import android.app.Service
import android.content.*
import android.os.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

/** A real second Android process holds an open native transaction until SIGKILL. */
class NativeDurabilityWorker : Service() {
    private val scope = CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private var db: LocalDatabase? = null
    private val input by lazy { Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(message: Message) {
            val reply = message.replyTo ?: return
            scope.launch {
                try {
                    check(packageName=="com.programmesport.datalocal.test")
                    val opened = LocalDatabase.open(NativeDurabilityHarness.FixtureContext(this@NativeDurabilityWorker)); db=opened
                    val repo = Repository(opened)
                    repo.seedNativeTurn("worker-committed")
                    val sql = opened.openHelper.writableDatabase
                    sql.query("PRAGMA wal_autocheckpoint=0").close()
                    sql.beginTransaction()
                    sql.execSQL("INSERT INTO journal(id,entity,kind,at,recorded,zone,payload,supersedes,deleted,source,schema) VALUES('uncommitted','uncommitted','fixture',2,2,'UTC','SYNTHETIC_PRIVATE_MARKER',NULL,0,'manual',3)")
                    sql.execSQL("INSERT INTO heads VALUES('fixture:uncommitted','uncommitted')")
                    reply.send(Message.obtain(null, 1).apply { arg1=android.os.Process.myPid() })
                    awaitCancellation() // test kills this process; no close/rollback callback runs
                } catch (_: Exception) { reply.send(Message.obtain(null, -1)) }
            }
        }
    }) }
    override fun onBind(intent: Intent): IBinder = input.binder
    override fun onDestroy() { scope.cancel(); db?.close(); super.onDestroy() }
}

@RunWith(AndroidJUnit4::class)
class NativeProcessDeathTest {
    private lateinit var h: NativeDurabilityHarness
    @Before fun setup() { h=NativeDurabilityHarness(); h.close(); h=NativeDurabilityHarness() }
    @After fun cleanup() = h.close()

    @Test fun killedWriterRecoversCommittedWalAndRollsBackTheEntireOpenTransaction() = runBlocking {
        val connected = CompletableDeferred<IBinder>(); val dead = CompletableDeferred<Unit>()
        val ready = CompletableDeferred<Int>()
        val handler = Handler(Looper.getMainLooper()) { message ->
            if(message.what==1)ready.complete(message.arg1) else ready.completeExceptionally(IllegalStateException("WORKER_WRITE_FAILED"))
            true
        }
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName, binder: IBinder) { connected.complete(binder) }
            override fun onServiceDisconnected(name: ComponentName) { dead.complete(Unit) }
        }
        assertTrue(h.base.bindService(Intent(h.base,NativeDurabilityWorker::class.java),connection,Context.BIND_AUTO_CREATE))
        try {
            val binder=withTimeout(120000) { connected.await() }
            binder.linkToDeath({dead.complete(Unit)},0)
            Messenger(binder).send(Message.obtain(null,1).apply {replyTo=Messenger(handler)})
            val pid=withTimeout(120000) {ready.await()}
            assertNotEquals(android.os.Process.myPid(),pid)
            android.os.Process.killProcess(pid)
            withTimeout(30000) {dead.await()}
            assertFalse(binder.isBinderAlive)
            // Unbind prevents Android from restarting the worker; the reader is a new factory.
        } finally { h.base.unbindService(connection) }
        val db=h.open(); val repo=Repository(db)
        assertEquals(listOf("worker-committed"),repo.conversation("native-thread").map {it.id})
        assertNull(db.events().head("fixture:uncommitted"))
        assertEquals(1,db.events().all().size)
        assertEquals(repo.backup().entries,Repository(h.reopen()).backup().entries)
        h.assertEncrypted();h.assertNoPlaintextFiles()
        println("NATIVE_DURABILITY_PROCESS worker_sigkill=true binder_death=true reader_new_connection=true")
    }
}

/** Host runner does WRITE -> am force-stop -> READ in separate instrumentation invocations. */
@RunWith(AndroidJUnit4::class)
class NativeProcessCheckpointTest {
    @Test fun checkpointAcrossForceStop() = runBlocking {
        val args=androidx.test.platform.app.InstrumentationRegistry.getArguments()
        val phase=args.getString("durabilityPhase") ?: throw org.junit.AssumptionViolatedException("Run through tools/native-durability/run.py for full-process proof")
        val h=NativeDurabilityHarness()
        try {
            if(phase=="write") {
                h.close(); val db=h.open();val repo=Repository(db)
                repo.seedNativeTurn("process-turn")
                val day=java.time.LocalDate.parse("2026-10-09")
                repo.recordEditorialShown(EditorialShown("synthetic-process-reference",day.toString(),EditorialSlot.DAILY,EditorialUserData.week(day),"synthetic-program"))
                repo.setEditorialFavorite("synthetic-process-reference",true,day.toString())
                val clock=BenchmarkClock(100000,1000,"synthetic-old-boot")
                val plan=Plan("native-plan","SYNTHETIC","strength",listOf(Step("step","squat",Block.MAIN,3,reps=5,rest=30,instruction="SYNTHETIC",purpose="fixture")))
                val session=SessionReducer.start("process-session",plan,clock.wall,clock)
                repo.start(session,Decision("process-decision",clock.wall,plan.id,emptyList()))
                val result=SetResult("process-set","step","squat",Block.MAIN,1,100100,Load(LoadKind.BODYWEIGHT),reps=5)
                repo.commitSession(SessionCommand(Action("process-validate",session.id,ActionKind.VALIDATE,100100,1100,clock.boot,result),SessionRevision.of(session)))
                val rest=repo.activeSession()!!
                repo.commitSession(SessionCommand(Action("process-pause",session.id,ActionKind.PAUSE,100200,1200,clock.boot),SessionRevision.of(rest)))
                val xml="""<gpx version="1.1" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>SYNTHETIC route</name><trkseg><trkpt lat="44.66" lon="6.77"/><trkpt lat="44.67" lon="6.77"/><trkpt lat="44.68" lon="6.78"/></trkseg></trk></gpx>"""
                val route=GpxImport.parse(xml.toByteArray(),1000).single().copy(id="process-route")
                repo.put("route",route.id,Codec.json.encodeToString(route),route.computedAt)
                val health=com.programmesport.healtharchive.HealthDataFiles.open(h.context)
                val spec=kotlinx.serialization.json.buildJsonObject {put("legacyArchive",kotlinx.serialization.json.JsonPrimitive("SYNTHETIC process"))}
                val run=health.begin(spec,listOf(com.programmesport.healtharchive.HealthImportTask("fixture",spec)))
                val cursor=com.programmesport.healtharchive.ArchiveCursor("fixture",run.id,null)
                val raw=com.programmesport.healtharchive.RawHealthRecord(com.programmesport.healtharchive.RecordKey("health_connect","SleepSessionRecord","SYNTHETIC-process-sleep"),
                    com.programmesport.healtharchive.MeasureTime("2025-01-01T00:00:00Z","2025-01-01T08:00:00Z"),
                    com.programmesport.healtharchive.Provenance("synthetic.native",sdkVersion="fixture"),"2026-10-09T00:00:00Z",spec)
                health.append(run.id,"fixture",com.programmesport.healtharchive.ArchiveBatch(cursor,cursor.copy(page=1,complete=true),listOf(raw),requestContext=spec))
                health.confirm(run.id,true)
                // Writes have returned, but keep native references open. The HOST force-stops us.
                java.io.File(h.base.filesDir,"native-durability-checkpoint-ready.json").writeText("{\"pid\":${android.os.Process.myPid()},\"committed_rows\":${repo.backup().entries.size}}")
                println("NATIVE_DURABILITY_PROCESS phase=write pid=${android.os.Process.myPid()} rows=${repo.backup().entries.size}")
                awaitCancellation()
            }
            check(phase=="read")
            val repo=Repository(h.open())
            assertEquals("process-turn",repo.conversation("native-thread").single().id)
            assertEquals("synthetic-process-reference",repo.editorialState().history.single().entryId)
            assertEquals("synthetic-process-reference",repo.editorialFavorites().single().entryId)
            val s=repo.activeSession()!!;assertEquals("process-session",s.id);assertEquals(1,s.actual.size);assertEquals(Stage.PAUSED,s.stage)
            assertNotNull(SessionTime.reading(s,BenchmarkClock(9999999,1,"new-origin")).issue)
            assertEquals(8,repo.backup().entries.size)
            assertEquals(3,repo.route("process-route")!!.points.size)
            val health=com.programmesport.healtharchive.HealthDataFiles.open(h.context)
            val record=health.current(java.time.Instant.parse("2020-01-01T00:00:00Z"),java.time.Instant.parse("2027-01-01T00:00:00Z")).records.single().raw
            assertEquals("2025-01-01T00:00:00Z",record.time.start);assertEquals("2026-10-09T00:00:00Z",record.importedAt)
            h.assertEncrypted();h.assertNoPlaintextFiles()
            println("NATIVE_DURABILITY_PROCESS phase=read pid=${android.os.Process.myPid()} durable_checkpoint=true")
        } finally { if(phase=="read") {com.programmesport.healtharchive.HealthDataFiles.close();h.close()} }
    }
}
