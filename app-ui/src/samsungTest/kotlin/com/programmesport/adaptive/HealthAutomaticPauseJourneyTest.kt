package com.programmesport.adaptive

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.programmesport.*
import com.programmesport.experience.health.BackfillChannel
import com.programmesport.healtharchive.*
import com.programmesport.healtharchive.samsung.*
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** Actual hub callbacks and archive entry routes; every provider is synthetic and cannot confirm. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class HealthAutomaticPauseJourneyTest {
    @get:Rule(order=0) val owner=RestoreBackupOwnerRule()
    @get:Rule(order=1) val compose=createComposeRule()

    @Test
    @Config(application=ManualSyncHealthApplication::class)
    fun automaticOffIgnoresSessionCompletionButTheRealManualSyncButtonStillReads() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        app.getSharedPreferences("health-auto-v1",Context.MODE_PRIVATE).edit().clear().commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(app,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        TestHealthGateway.reset()
        TestHealthGateway.respond={HealthAccess(HealthAvailability.AVAILABLE,setOf(HealthCategory.WEIGHT))}
        val vm=AppModel(app)
        val models=ViewModelStore().apply {put("SYNTHETIC-manual-sync-automatic-off",vm)}
        val db=SyntheticHealthDatabase()
        val controller=vm.healthAuto
        val settings=HealthAutoState(generation="SYNTHETIC-manual-only",
            config=HealthAutoConfig(false,false,setOf(HealthCategory.WEIGHT)))
        assertTrue(controller.preferences.save(controller.preferences.load().generation,settings))
        // Established JVM crypto fixture: keep the application's actual encrypted staging store.
        val delegate=SportApplication::class.java.getDeclaredField("healthStore\$delegate")
            .apply {isAccessible=true}.get(app) as Lazy<*>
        val staging=delegate.value as EncryptedHealthSyncStore
        val key=javax.crypto.KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        EncryptedHealthSyncStore::class.java.getDeclaredField("cipher").apply {isAccessible=true}
            .set(staging,HealthSyncCipher {key})
        var shown by mutableStateOf(true)
        try {
            val before=compose.repositoryFixture {vm.repo.backup().entries}
            owner.attach(app.fixtureJournalDatabase)
            val initialCheckpoint=compose.repositoryFixture {staging.load()}
            compose.setContent {MaterialTheme {
                val snapshot by vm.state.collectAsState()
                if(shown)SyncHubScreen(vm,snapshot,{},{},{},{},archiveOverride=db.data)
            }}
            compose.awaitOrDump("manual sync hub is ready with automatic OFF",20000) {
                controller.access.value!=null && runCatching {
                    compose.onNodeWithTag("health-sync-auto").assertIsOff();true
                }.getOrDefault(false)
            }
            val completed=controller.reader.completed.value
            compose.runOnIdle {controller.onVisible();controller.afterSession()}
            kotlinx.coroutines.runBlocking {
                kotlinx.coroutines.withTimeoutOrNull(1000) {controller.reader.completed.first {it>completed}}
            }
            assertNull("Ending a session must not read with automatic OFF",controller.preferences.load().lastSuccess)
            assertEquals(initialCheckpoint,compose.repositoryFixture {staging.load()})
            compose.onNodeWithTag("health-sync-primary").performScrollTo().assertIsDisplayed().performClick()
            compose.awaitOrDump("real manual button completes the foreground reader",20000) {
                controller.preferences.load().lastSuccess!=null
            }
            val after=controller.preferences.load()
            assertEquals(HealthAutoStatus.NO_CHANGES,after.status)
            assertEquals(settings.config,after.config)
            assertEquals(settings.generation,after.generation)
            val checkpoint=compose.repositoryFixture {staging.load()}
            assertNotEquals(initialCheckpoint.revision,checkpoint.revision)
            assertNotNull(checkpoint.state.checkedAt)
            assertTrue(checkpoint.state.records.isEmpty())
            assertEquals(before,compose.repositoryFixture {vm.repo.backup().entries})
            compose.onNodeWithTag("health-sync-auto").assertIsOff()
        } finally {
            compose.runOnIdle {controller.onHidden();shown=false;models.clear()}
            compose.waitForIdle();db.helper.close();TestHealthGateway.reset()
        }
    }

    @Test fun pauseSurvivesReopeningAndExplicitSamsungResumeRestoresBothExactSelectionsWithoutConfirmingManualImport() =
        pauseRoundTrip(background=false)

    @Test fun hubPausePreservesTheExistingBackgroundChoiceWithoutGrantingPermission() =
        pauseRoundTrip(background=true)

    @Test fun archiveOnlyPauseAndResumeNeverOptIntoLegacyHealthConnectAutomatically() =
        pauseRoundTrip(background=false,legacyEnabled=false)

    @Test fun twoHcArchiveResumeClicksBeforeRecompositionNeverCreateALegacyOptIn() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        app.getSharedPreferences("health-auto-v1",Context.MODE_PRIVATE).edit().clear().commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(app,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        TestHealthGateway.reset()
        TestHealthGateway.respond={HealthAccess(HealthAvailability.AVAILABLE,setOf(HealthCategory.WEIGHT))}
        val vm=AppModel(app)
        val models=ViewModelStore().apply {put("SYNTHETIC-double-HC-resume",vm)}
        val db=SyntheticHealthDatabase()
        val actual=db.helper.writableDatabase
        val armed=AtomicBoolean(false)
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        val resumeCalls=AtomicInteger()
        val data=HealthDataStore(object:androidx.sqlite.db.SupportSQLiteDatabase by actual {
            override fun execSQL(sql:String,bindArgs:Array<out Any?>) {
                if(armed.get() && sql=="DELETE FROM settings WHERE name=?" && bindArgs.singleOrNull()=="hc_auto_choice_paused") {
                    if(resumeCalls.incrementAndGet()==1) {
                        entered.countDown()
                        check(release.await(20,TimeUnit.SECONDS)) {"SYNTHETIC-resume-barrier-not-released"}
                    }
                }
                actual.execSQL(sql,bindArgs)
            }
        })
        val hc=HealthConnectImportChoice("2026-09-01","2026-10-02","Europe/Paris",
            listOf("DistanceRecord","ActiveCaloriesBurnedRecord"),automatic=true).json().toString()
        data.setting("hc_auto_choice",hc)
        var shown by mutableStateOf(true)
        try {
            compose.repositoryFixture {vm.repo.backup()};owner.attach(app.fixtureJournalDatabase)
            compose.setContent {MaterialTheme {
                val snapshot by vm.state.collectAsState()
                if(shown)SyncHubScreen(vm,snapshot,{},{},{},{},archiveOverride=data)
                else Text("SYNTHETIC closed hub")
            }}
            fun on()=runCatching {compose.onNodeWithTag("health-sync-auto").assertIsOn();true}.getOrDefault(false)
            fun off()=runCatching {compose.onNodeWithTag("health-sync-auto").assertIsOff();true}.getOrDefault(false)
            compose.awaitOrDump("HC archive-only opening is visible",20000,::on)
            assertFalse(vm.healthAuto.preferences.load().config.enabled)
            compose.onNodeWithTag("health-sync-auto").performScrollTo().performClick()
            compose.awaitOrDump("actual HC archive pause completed",20000,::off)
            assertNull(data.setting("hc_auto_choice"))
            armed.set(true)
            compose.onNodeWithTag("health-sync-auto").performScrollTo().performClick()
            compose.awaitOrDump("first resume held in SQL before publishing a new UI state",20000) {entered.count==0L}
            // The same real switch is still OFF while the first IO transaction is held.
            compose.onNodeWithTag("health-sync-auto").assertIsOff().performClick()
            compose.runOnIdle {release.countDown()}
            compose.awaitOrDump("both real resume actions have completed their archive writes",20000) {
                resumeCalls.get()==2 && data.setting("hc_auto_choice")==hc && on()
            }
            compose.waitForIdle()
            assertFalse("A second HC resume is not a first legacy opt-in",vm.healthAuto.preferences.load().config.enabled)
            assertEquals(hc,data.setting("hc_auto_choice"))
            assertEquals(setOf(BackfillChannel.HEALTH_CONNECT),healthOpeningFacts(data).channels)
            assertTrue(data.runs().isEmpty())
        } finally {
            release.countDown()
            compose.runOnIdle {shown=false;models.clear()};compose.waitForIdle()
            db.helper.close();TestHealthGateway.reset()
        }
    }

    @Test fun aPauseWriteFailureThenRetryStillRestoresTheOriginalLegacyOptIn() =
        pauseRoundTrip(background=false,failPauseOnce=true)

    @Test fun resumeUsesRestoredSamsungChoiceBeforeItsDisplayProjectionFinishes() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        app.getSharedPreferences("health-auto-v1",Context.MODE_PRIVATE).edit().clear().commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(app,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        TestHealthGateway.reset()
        TestHealthGateway.respond={HealthAccess(HealthAvailability.AVAILABLE,setOf(HealthCategory.WEIGHT))}
        val vm=AppModel(app)
        val models=ViewModelStore().apply {put("SYNTHETIC-resume-before-projection",vm)}
        val db=SyntheticHealthDatabase()
        val data=db.data
        val samsung=EpisodeFixtures.choice().copy(automatic=true).json().toString()
        val hc=HealthConnectImportChoice("2026-09-01","2026-10-02","Europe/Paris",
            listOf("DistanceRecord","ActiveCaloriesBurnedRecord"),automatic=true).json().toString()
        data.setting("auto_choice",samsung);data.setting("hc_auto_choice",hc)
        val manual=data.begin(EpisodeFixtures.choice().json(),EpisodeFixtures.choice().tasks())
        data.pause(manual.id)
        val pending=requireNotNull(data.run(manual.id))
        data.pauseHealthOpeningChoices(legacyEnabled=true)
        val projectionEntered=CountDownLatch(1);val releaseProjection=CountDownLatch(1)
        // Retain only the display projection's journal iteration. Its initial archive
        // query has already returned: no SQLite transaction or HealthDataStore gate
        // is held, so the real resume transaction remains independently executable.
        val entries=object:List<Entry> by emptyList() {
            override fun iterator():Iterator<Entry> {
                if(android.os.Looper.myLooper()!=android.os.Looper.getMainLooper() &&
                    Thread.currentThread().stackTrace.any {
                        it.className=="com.programmesport.adaptive.HealthSyncResultHostKt" &&
                            it.methodName=="healthSyncResultFacts"
                    }) {
                    projectionEntered.countDown()
                    releaseProjection.await() // Owned by finally, never released by a timeout.
                }
                return emptyList<Entry>().iterator()
            }
        }
        val snapshot=Snapshot(entries,loaded=true)
        var shown by mutableStateOf(true)
        val samsungResumes=AtomicInteger();val hcResumes=AtomicInteger()
        try {
            compose.repositoryFixture {vm.repo.backup()};owner.attach(app.fixtureJournalDatabase)
            compose.setContent {MaterialTheme {
                if(shown)SyncHubScreen(vm,snapshot,{}, {hcResumes.incrementAndGet()},{},{},
                    onOpenSamsungHealth={samsungResumes.incrementAndGet()},archiveOverride=data)
                else Text("SYNTHETIC closed hub")
            }}
            compose.awaitOrDump("display projection held outside database locks",20000) {projectionEntered.count==0L}
            compose.onNodeWithTag("health-sync-auto").assertIsOff()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.awaitOrDump("resume transaction completed while the display projection is held",20000) {
                data.setting("auto_choice")==samsung && data.setting("hc_auto_choice")==hc
            }
            compose.awaitOrDump("restored Samsung selection owns resume before display facts are ready",20000) {
                samsungResumes.get()==1
            }
            compose.runOnIdle {assertEquals(0,hcResumes.get())}
            assertEquals("Display projection remains held until the assertions finish",1L,releaseProjection.count)
            assertEquals(pending,data.run(manual.id))
            assertTrue(data.runs().none {it.status==HealthImportStatus.CONFIRMED})
        } finally {
            releaseProjection.countDown()
            compose.runOnIdle {shown=false;models.clear()};compose.waitForIdle()
            db.helper.close();TestHealthGateway.reset()
        }
    }

    private fun pauseRoundTrip(background:Boolean,legacyEnabled:Boolean=true,failPauseOnce:Boolean=false) {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        app.getSharedPreferences("health-auto-v1",Context.MODE_PRIVATE).edit().clear().commit()
        WorkManagerTestInitHelper.initializeTestWorkManager(app,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        TestHealthGateway.reset()
        TestHealthGateway.respond={HealthAccess(HealthAvailability.AVAILABLE,setOf(HealthCategory.WEIGHT))}
        val vm=AppModel(app)
        val models=ViewModelStore().apply {put("SYNTHETIC-health-pause",vm)}
        val db=SyntheticHealthDatabase()
        val failNextPauseWrite=AtomicBoolean(failPauseOnce)
        val failedWrites=AtomicInteger()
        val actual=db.helper.writableDatabase
        var data=HealthDataStore(object:androidx.sqlite.db.SupportSQLiteDatabase by actual {
            override fun execSQL(sql:String,bindArgs:Array<out Any?>) {
                if(sql=="DELETE FROM settings WHERE name=?" && bindArgs.singleOrNull()=="hc_auto_choice" &&
                    failNextPauseWrite.compareAndSet(true,false)) {
                    failedWrites.incrementAndGet()
                    error("SYNTHETIC-one-shot-pause-write-failure")
                }
                actual.execSQL(sql,bindArgs)
            }
        })
        val samsung=EpisodeFixtures.choice().copy(automatic=true).json().toString()
        val hc=HealthConnectImportChoice("2026-09-01","2026-10-02","Europe/Paris",
            listOf("DistanceRecord","ActiveCaloriesBurnedRecord"),automatic=true).json().toString()
        data.setting("auto_choice",samsung);data.setting("hc_auto_choice",hc)
        // A pending MANUAL import must neither disappear nor be confirmed by resume.
        val manual=data.begin(EpisodeFixtures.choice().json(),EpisodeFixtures.choice().tasks())
        data.pause(manual.id)
        val pending=requireNotNull(data.run(manual.id))
        val previous=vm.healthAuto.preferences.load()
        assertTrue(vm.healthAuto.preferences.save(previous.generation,previous.copy(
            config=previous.config.copy(enabled=legacyEnabled,background=background),status=HealthAutoStatus.READY)))
        val samsungReads=AtomicInteger();val hcReads=AtomicInteger()
        val hcTransport=object:HealthConnectArchiveTransport {
            override suspend fun allowed(type:String)=true
            override suspend fun reserve(type:String)="SYNTHETIC-pause-token"
            override suspend fun snapshot(type:String,from:Instant,until:Instant,cursor:ArchiveCursor):ArchiveBatch {
                hcReads.incrementAndGet();awaitCancellation()
            }
            override suspend fun changes(type:String,token:String):HealthConnectSourceChanges {
                hcReads.incrementAndGet();awaitCancellation()
            }
        }
        val samsungFactory:(HealthDataStore,SamsungReadTransport)->SamsungDataImport={store,transport->
            SamsungDataImport(store,transport) {_,_->object:ArchiveGateway {
                override suspend fun canRead(stream:String)=true
                override suspend fun page(cursor:ArchiveCursor):ArchiveBatch {
                    samsungReads.incrementAndGet();awaitCancellation()
                }
            } to "SYNTHETIC-pause"}
        }
        var page by mutableStateOf("hub")
        var mount by mutableIntStateOf(0)
        var samsungResumes=0
        fun exists(text:String)=compose.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty()
        fun off()=runCatching {compose.onNodeWithTag("health-sync-auto").assertIsOff();true}.getOrDefault(false)
        // This journey verifies the real switch callback. Display facts may finish
        // during scrolling and move its bounds before a coordinate-based tap.
        fun toggleAutomatic()=compose.onNodeWithTag("health-sync-auto")
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        fun await(label:String,condition:()->Boolean)=compose.awaitOrDump(label,20000,condition)
        fun show(target:String) {compose.runOnIdle {page=target;mount++};compose.waitForIdle()}
        try {
            compose.repositoryFixture {vm.repo.backup()};owner.attach(app.fixtureJournalDatabase)
            compose.setContent {MaterialTheme {
                val snapshot by vm.state.collectAsState()
                key(page,mount) {when(page) {
                    "hub"->SyncHubScreen(vm,snapshot,{}, {page="hc"},{},{},
                        onOpenSamsungHealth={samsungResumes++;page="samsung"},
                        archiveOverride=data)
                    "samsung"->SamsungHealthEntry(dataOverride=data,transportOverride=SyntheticSamsungTransport(),
                        importerOverride=samsungFactory,dismiss={page="home"})
                    "hc"->HealthConnectDataEntry(dataOverride=data,transportOverride=hcTransport,dismiss={page="home"})
                    else->Text("SYNTHETIC navigation")
                }}
            }}
            await("both saved opening channels are displayed") {
                healthOpeningFacts(data).channels==setOf(BackfillChannel.SAMSUNG_DIRECT,BackfillChannel.HEALTH_CONNECT) &&
                    runCatching {compose.onNodeWithTag("health-sync-auto").assertIsOn();true}.getOrDefault(false)
            }
            if(failPauseOnce) {
                compose.runOnIdle {vm.message.value=null}
                toggleAutomatic()
                await("the one-shot SQL pause failure is reported") {
                    failedWrites.get()==1 && vm.message.value?.contains("la mise en pause Santé")==true
                }
                assertFalse(failNextPauseWrite.get())
                assertEquals(samsung,data.setting("auto_choice"));assertEquals(hc,data.setting("hc_auto_choice"))
                assertEquals(pending,data.run(manual.id))
                // Retry the same real pause. The contract is final conservation,
                // not an automatic restart of the reader after the failed attempt.
                compose.onNodeWithTag("health-sync-auto").assertIsOn()
            }
            toggleAutomatic()
            await("pause has completed in the actual hub") {!vm.healthAuto.preferences.load().config.enabled && off()}
            assertEquals("Pause preserves the existing background choice",background,vm.healthAuto.preferences.load().config.background)
            assertTrue(healthOpeningFacts(data).channels.isEmpty())
            assertEquals(pending,data.run(manual.id))
            // Recreate both the SQLite handle and the real composition while paused.
            show("home");db.reopen();data=db.data
            show("hub");await("reopened hub remains paused",::off)
            show("samsung");await("Samsung pending manual import reopened") {exists("Import Samsung en pause")}
            assertEquals(pending,data.run(manual.id));assertEquals(0,samsungReads.get())
            show("hc");await("Health Connect manual route reopened") {exists("Samsung et Health Connect partagent")}
            assertEquals(0,hcReads.get());assertTrue(data.pendingImports(HealthImportSource.HEALTH_CONNECT).isEmpty())
            show("hub");await("pause persists until explicit resume",::off)
            assertEquals(0,samsungReads.get());assertEquals(0,hcReads.get())
            toggleAutomatic()
            await("explicit resume follows the existing Samsung branch") {samsungResumes==1 && exists("Import Samsung en pause")}
            // Public invariant: resume recovers BOTH exact selections, wherever they
            // were stored during the pause. Active-key retention is not prescribed.
            assertEquals("Pause must preserve the original Samsung selection for resume",samsung,data.setting("auto_choice"))
            assertEquals("Pause must preserve the original HC selection for resume",hc,data.setting("hc_auto_choice"))
            assertEquals(setOf(BackfillChannel.SAMSUNG_DIRECT,BackfillChannel.HEALTH_CONNECT),healthOpeningFacts(data).channels)
            assertEquals(if(failPauseOnce) "A successful retry still remembers the legacy opt-in before the failed pause"
                else "Resume restores only the legacy opt-in that existed before pause",legacyEnabled,vm.healthAuto.preferences.load().config.enabled)
            assertEquals(background,vm.healthAuto.preferences.load().config.background)
            assertEquals(pending,data.run(manual.id));assertTrue(data.runs().none {it.status==HealthImportStatus.CONFIRMED})
            assertEquals(0,samsungReads.get());assertEquals(0,hcReads.get())
        } finally {
            compose.runOnIdle {page="home";models.clear()}
            db.helper.close();TestHealthGateway.reset()
        }
    }
}

/** Complete synthetic provider through the application's existing gateway factory. */
class ManualSyncHealthApplication:TestSportApplication() {
    override fun createHealthGateway():HealthGateway=object:HealthGateway by TestHealthGateway {
        override suspend fun changesToken(category:HealthCategory)="SYNTHETIC-manual-token"
        override suspend fun changes(category:HealthCategory,token:String,window:HealthWindow,
            knownSources:Set<String>)=HealthChangesPage(emptyList(),"SYNTHETIC-manual-next",false)
    }
}
