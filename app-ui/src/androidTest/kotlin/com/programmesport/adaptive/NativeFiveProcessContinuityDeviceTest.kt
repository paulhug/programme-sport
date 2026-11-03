package com.programmesport.adaptive

import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Process
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.util.AtomicFile
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.withTimeout
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.programmesport.*
import com.programmesport.experience.actions.ActionPhase
import java.io.File
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith
import org.junit.runners.model.Statement

/** Real target process death, not Activity recreation. This does not qualify the two still-red D42 seals. */
@RunWith(AndroidJUnit4::class)
class NativeFiveProcessContinuityDeviceTest {
    @Serializable private data class Original(val source:String,val run:String,val uid:Int,val backup:Backup,
        val cloudEnabled:Boolean,val forcedBackend:String,val healthConsent:Boolean,
        val hadCloudEnabled:Boolean,val hadForcedBackend:Boolean,val hadHealthConsent:Boolean,
        val initialDraftRootExisted:Boolean)
    @Serializable private data class State(val source:String,val run:String,val uid:Int,val backup:Backup,
        val goals:List<Goal>,val tests:List<TestResult>,val recordedSeals:Map<String,String>,
        val automaticBackupOwnership:List<String>,
        val writerPid:Int,val writerStartElapsedMs:Long,val checkpointElapsedMs:Long)

    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
    private val admission=NativeFixtureAdmission()
    private lateinit var selected:NativeFiveContinuityPolicy.Phase
    private lateinit var run:String
    private lateinit var source:String
    private lateinit var root:File
    private lateinit var namespace:NativeFiveContinuityNamespace
    private lateinit var receipt:File
    private lateinit var vault:NativeFiveContinuityVault
    private var original:Original?=null
    private var expected:State?=null
    private var readyRecord:JSONObject?=null
    private lateinit var draftOwnership:NativeFiveDraftOwnership
    private var initialDraftRootExisted=false
    private var draftOwned=false
    private var draftNamespaceRestored=false
    private lateinit var activityJob:Job
    private var mutationStarted=false
    private var journalExact=false
    private var conditionsExact=false
    private var heldExact=false
    private var explicitResume=false
    private var automaticResume=false
    private lateinit var vm:AppModel
    private val seals=linkedMapOf<String,String>()

    @get:Rule(order=0) val fixture=TestRule {base,description -> object:Statement() {
        override fun evaluate() {
            val args=InstrumentationRegistry.getArguments()
            admission.verify {
                run=args.getString(NativeFiveContinuityPolicy.RUN_ARGUMENT).orEmpty()
                source=args.getString("nativeSourceSha").orEmpty()
                selected=checkNotNull(NativeFiveContinuityPolicy.admit(description.testClass.name,
                    description.methodName,args.getString("durabilityPhase"),
                    args.getString(NativeFiveContinuityPolicy.OPT_IN)=="true",run)) {
                    "FIVE_CONTINUITY_EXACT_SELECTION_AND_OPT_IN_REQUIRED" }
                requireNativeD20Fixture()
                requireOffline()
                // Both phases refuse unacquired Outdoor stores before Main or any fixture mutation.
                check(!OutdoorLocalDataReset.hasStoredData(app)) {
                    "FIVE_CONTINUITY_REQUIRES_EMPTY_OUTDOOR_STORES_NO_RESET" }
                requireExistingDraftAlias()
                draftOwnership=NativeFiveDraftOwnership(app.noBackupFilesDir)
                if(selected==NativeFiveContinuityPolicy.Phase.WRITE)
                    initialDraftRootExisted=draftOwnership.observeInitiallyEmpty()
                else draftOwnership.verifyOwnedEmpty()
                namespace=NativeFiveContinuityNamespace(app.noBackupFilesDir,run)
                root=namespace.verify()
                receipt=File(app.filesDir,"native-five-continuity-$run-receipt.json")
                check(NativeFiveContinuityPolicy.acceptsRunState(selected,root.exists(),
                    File(root,"ready.json").isFile,receipt.exists())) { "FIVE_CONTINUITY_RUN_STATE_REFUSED" }
                if(selected==NativeFiveContinuityPolicy.Phase.READ) admitReaderMetadata()
                // Alias presence is checked BEFORE repo access; there is no key-generation fallback.
                vault=NativeFiveContinuityVault.existing(source,run,Process.myUid())
                check(app.getDatabasePath(EncryptedDatabase.NAME).isFile &&
                    (File(app.noBackupFilesDir,"journal-key-v1.bin").isFile ||
                        File(app.noBackupFilesDir,"journal-key-v1.bin.bak").isFile)) {
                    "FIVE_CONTINUITY_EXISTING_ENCRYPTED_JOURNAL_REQUIRED" }
                if(selected==NativeFiveContinuityPolicy.Phase.READ) authenticateReaderFiles()
            }
            var failure:Throwable?=null
            var bodyPassed=false
            var restored=false
            try {
                if(selected==NativeFiveContinuityPolicy.Phase.WRITE) preserveOriginal()
                else verifyRecoveredJournalBeforeActivity()
                base.evaluate() // inner rule closes MainActivity before this finally runs
                bodyPassed=true
            } catch(error:Throwable) {failure=error;throw error}
            finally {
                // An authorized writer is killed only after ready. That hard stop does not execute finally.
                // A reader NEVER resets before/during continuity assertions. Cleanup is after Activity closure.
                if(admission.admitted && original!=null &&
                    (selected==NativeFiveContinuityPolicy.Phase.READ || mutationStarted)) {
                    try {restoreOriginalAfterActivityClosed();restored=true}
                    catch(cleanup:Throwable) {if(failure!=null) failure.addSuppressed(cleanup) else {failure=cleanup;throw cleanup}}
                    finally {writeReceipt(bodyPassed,restored,failure)}
                }
            }
        }
    } }
    private val scenarioIntent=Intent(InstrumentationRegistry.getInstrumentation().targetContext,MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    @get:Rule(order=1) val compose=AndroidComposeTestRule<ActivityScenarioRule<MainActivity>,MainActivity>(
        activityRule=ActivityScenarioRule<MainActivity>(scenarioIntent),
        activityProvider={rule -> var activity:MainActivity?=null;rule.scenario.onActivity {activity=it};checkNotNull(activity)})

    private fun <T> repository(block:suspend ()->T):T=runBlocking {block()}
    private fun has(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(label:String,predicate:()->Boolean) {compose.waitUntil(30_000,predicate)}
    private fun click(tag:String) {
        val node=compose.onNodeWithTag(tag)
        if(compose.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty())
            node.performScrollTo()
        compose.waitForIdle()
        waitFor("enabled $tag") {runCatching {node.assertIsEnabled()}.isSuccess}
        node.assertIsDisplayed().assertIsEnabled().performClick()
    }
    private fun programs() {
        click("nav-training");waitFor("training hub") {has("space-tab-programs")}
        click("space-tab-programs");waitFor("ambition inventory") {has("ambition-new")}
    }
    private fun requireOffline() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(AndroidSettings.Global.getInt(context.contentResolver,AndroidSettings.Global.AIRPLANE_MODE_ON,0)==1)
        check(AndroidSettings.Global.getInt(context.contentResolver,"wifi_on",1)==0)
        val manager=context.getSystemService(ConnectivityManager::class.java)
        check(manager.allNetworks.none {network ->manager.getNetworkCapabilities(network)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true})
    }
    private fun preferencesAreOffline() {
        val preferences=CloudAssistantPreferences(app)
        check(!preferences.enabled && preferences.forced=="ENGINE" && !preferences.healthConsent)
        requireOffline()
    }
    private fun requireExistingDraftAlias() {
        val keys=java.security.KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
        val alias="programme-sport-outdoor-journal-v1"
        check(keys.containsAlias(alias) && keys.getKey(alias,null) is javax.crypto.SecretKey) {
            "FIVE_CONTINUITY_EXISTING_ATELIER_ENCRYPTION_ALIAS_REQUIRED" }
    }
    private fun awaitJobsStartedByAdoption(before:Set<Job>) {
        val gestureJobs=activityJob.children.filter {it !in before}.toList()
        repository {withTimeout(30_000) {gestureJobs.forEach {it.join()}}}
        // confirmAdoption publishes DONE before its draft.clear; join that real gesture Job too.
        draftOwnership.verifyOwnedEmpty()
    }
    private fun validate(backup:Backup) {
        check(Journal.validate(backup.entries).isEmpty())
        check(Journal.heldPathReferenceIssues(backup.entries).isEmpty())
        check(SportJournalValidation.referenceIssues(backup.entries).isEmpty())
        check(BenchmarkReducer.journalIssues(backup.entries).isEmpty())
        check(Journal.inspect(Codec.json.encodeToString(backup)).entries==backup.entries)
    }
    private fun preserveOriginal() {
        namespace.verify()
        check(selected==NativeFiveContinuityPolicy.Phase.WRITE && !root.exists())
        val preferences=CloudAssistantPreferences(app)
        val stored=app.getSharedPreferences("assistant-cloud",android.content.Context.MODE_PRIVATE)
        val backup=repository {app.repo.backup()};validate(backup)
        check(backup.entries.isEmpty() && repository {app.repo.automaticJournalBackups().isEmpty()}) {
            "FIVE_CONTINUITY_REQUIRES_INITIAL_EMPTY_JOURNAL_AND_RECOVERY_ARCHIVES_NO_RESET" }
        val saved=Original(source,run,Process.myUid(),backup,preferences.enabled,preferences.forced,preferences.healthConsent,
            stored.contains("enabled"),stored.contains("forced"),stored.contains("health"),initialDraftRootExisted)
        check(draftOwnership.observeInitiallyEmpty()==initialDraftRootExisted)
        namespace.verify()
        check(root.mkdirs())
        namespace.verify()
        vault.write(File(root,"original.enc"),NativeFiveContinuityVault.Purpose.ORIGINAL,Codec.json.encodeToString(saved))
        val authenticated=Codec.json.decodeFromString<Original>(vault.read(File(root,"original.enc"),NativeFiveContinuityVault.Purpose.ORIGINAL))
        check(authenticated==saved)
        original=authenticated // no fixture mutation until this durable authentication succeeds
        check(draftOwnership.observeInitiallyEmpty()==authenticated.initialDraftRootExisted)
        draftOwned=true // only this initially absent/empty namespace is acquired by the writer
        mutationStarted=true
        preferences.enabled=false;preferences.forced="ENGINE";preferences.healthConsent=false
        check(stored.edit().putBoolean("enabled",false).putString("forced","ENGINE").putBoolean("health",false).commit())
        preferencesAreOffline()
        // As in the existing NativeFive Rule, Main must not briefly render or auto-read the original fixture.
        repository {app.repo.reset()}
    }
    private fun admitReaderMetadata() {
        namespace.verify()
        val metadata=JSONObject(readBounded(File(root,"ready.json"),8192))
        val writer=NativeFiveContinuityPolicy.ProcessIdentity(metadata.getInt("pid"),metadata.getLong("process_start_elapsed_ms"))
        val checkpoint=NativeFiveContinuityPolicy.Checkpoint(metadata.getString("source"),metadata.getString("run"),
            metadata.getString("suite"),metadata.getString("writer_method"),metadata.getString("reader_method"),
            metadata.getString("phase"),metadata.getBoolean("synthetic"),metadata.getBoolean("committed"),writer,
            metadata.getLong("checkpoint_elapsed_ms"))
        check(NativeFiveContinuityPolicy.admitsReader(checkpoint,run,source,
            NativeFiveContinuityPolicy.ProcessIdentity(Process.myPid(),Process.getStartElapsedRealtime()))) {
            "ACTUAL_NEW_HOST_PROCESS_REQUIRED_NOT_ACTIVITY_RECREATION" }
        check(metadata.getInt("uid")==Process.myUid() && metadata.getBoolean("fixture_admitted") &&
            metadata.getString("auth_status")=="original_and_state_authenticated")
        check(NativeFiveContinuityVault.sha256(File(root,"original.enc"))==metadata.getString("original_enc_sha256"))
        check(NativeFiveContinuityVault.sha256(File(root,"state.enc"))==metadata.getString("state_enc_sha256"))
        readyRecord=metadata
    }
    private fun authenticateReaderFiles() {
        namespace.verify()
        val saved=Codec.json.decodeFromString<Original>(vault.read(File(root,"original.enc"),NativeFiveContinuityVault.Purpose.ORIGINAL))
        val state=Codec.json.decodeFromString<State>(vault.read(File(root,"state.enc"),NativeFiveContinuityVault.Purpose.STATE))
        check(saved.source==source && saved.run==run && saved.uid==Process.myUid())
        check(state.source==source && state.run==run && state.uid==Process.myUid())
        val metadata=checkNotNull(readyRecord)
        check(state.writerPid==metadata.getInt("pid") && state.writerStartElapsedMs==metadata.getLong("process_start_elapsed_ms") &&
            state.checkpointElapsedMs==metadata.getLong("checkpoint_elapsed_ms")) {
            "FIVE_CONTINUITY_PROCESS_CHECKPOINT_NOT_AUTHENTICATED" }
        validate(saved.backup);validate(state.backup)
        check(saved.backup.entries.isEmpty()) { "FIVE_CONTINUITY_NONEMPTY_ORIGINAL_NOT_ACQUIRED" }
        check(state.goals.size==5 && state.goals.map {it.name}.toSet()==NativeFiveCanonicalProfile.phrases.toSet())
        check(state.goals.all {it.heldPath!=null} && state.tests.map {it.id}.toSet()==
            setOf("SYNTHETIC-demo-old-10k","SYNTHETIC-demo-pronation40"))
        check(metadata.getBoolean("atelier_draft_owned") && metadata.getBoolean("atelier_draft_empty_at_checkpoint"))
        draftOwnership.verifyOwnedEmpty()
        original=saved;expected=state;draftOwned=true
    }
    private fun verifyRecoveredJournalBeforeActivity() {
        check(selected==NativeFiveContinuityPolicy.Phase.READ && admission.admitted)
        preferencesAreOffline()
        val state=checkNotNull(expected)
        val actual=repository {app.repo.backup()};validate(actual)
        assertEquals("Whole encrypted journal after genuine process death",state.backup.entries,actual.entries)
        assertEquals("Only authenticated writer-owned recovery archives may enter the reader",
            state.automaticBackupOwnership,repository {recoveryOwnership(app.repo)})
        journalExact=true
        val heads=repository {app.repo.current()}
        val tests=heads.filter {it.kind=="test"}.map {Codec.json.decodeFromString<TestResult>(it.payload)}.sortedBy {it.id}
        assertEquals(state.tests.sortedBy {it.id},tests);conditionsExact=true
        val goals=heads.filter {it.kind=="goal"}.map {Codec.json.decodeFromString<Goal>(it.payload)}.sortedBy {it.id}
        assertEquals(state.goals.sortedBy {it.id},goals)
        check(goals.all {it.heldPath!=null});heldExact=true
    }
    @Before fun enterActualMain() {
        compose.activityRule.scenario.onActivity {
            vm=ViewModelProvider(it)[AppModel::class.java]
            activityJob=checkNotNull(vm.viewModelScope.coroutineContext[Job])
        }
        waitFor("actual Main loaded") {vm.state.value.loaded && has("nav-today")}
        preferencesAreOffline()
        if(selected==NativeFiveContinuityPolicy.Phase.WRITE) {
            programs() // Today editorial writes must finish before the canonical writer fixture starts
            compose.waitForIdle()
            repository {NativeFiveCanonicalProfile.seed(vm.repo,vm.pack,System.currentTimeMillis())}
        } else {
            automaticResume=vm.state.value.live!=null
            assertFalse("Reopening must not automatically start any sport session",automaticResume)
        }
    }
    @Test fun writeNativeFiveStateBeforeActualProcessDeath() {
        check(selected==NativeFiveContinuityPolicy.Phase.WRITE)
        for(phrase in NativeFiveCanonicalProfile.phrases) {
            programs();openAndAdopt(phrase)
            click("ambition-detail-back");waitFor("inventory") {has("ambition-new")}
        }
        check(draftOwned)
        draftOwnership.verifyOwnedEmpty()
        val state=repository {
            val backup=vm.repo.backup();validate(backup)
            val heads=vm.repo.current()
            State(source,run,Process.myUid(),backup,
                heads.filter {it.kind=="goal"}.map {Codec.json.decodeFromString<Goal>(it.payload)}.sortedBy {it.id},
                heads.filter {it.kind=="test"}.map {Codec.json.decodeFromString<TestResult>(it.payload)}.sortedBy {it.id},seals.toMap(),
                recoveryOwnership(vm.repo),
                Process.myPid(),Process.getStartElapsedRealtime(),SystemClock.elapsedRealtime())
        }
        check(state.goals.size==5 && state.goals.all {it.heldPath!=null})
        namespace.verify()
        vault.write(File(root,"state.enc"),NativeFiveContinuityVault.Purpose.STATE,Codec.json.encodeToString(state))
        check(Codec.json.decodeFromString<State>(vault.read(File(root,"state.enc"),NativeFiveContinuityVault.Purpose.STATE))==state)
        check(Codec.json.decodeFromString<Original>(vault.read(File(root,"original.enc"),NativeFiveContinuityVault.Purpose.ORIGINAL))==original)
        expected=state // Authenticated writer ownership also constrains any failure cleanup.
        preferencesAreOffline()
        val metadata=JSONObject().put("source",source).put("run",run).put("uid",Process.myUid())
            .put("suite",NativeFiveContinuityPolicy.SUITE).put("writer_method",NativeFiveContinuityPolicy.WRITE)
            .put("reader_method",NativeFiveContinuityPolicy.READ).put("phase","write").put("synthetic",true)
            .put("committed",true).put("fixture_admitted",true).put("auth_status","original_and_state_authenticated")
            .put("atelier_draft_owned",draftOwned).put("atelier_draft_empty_at_checkpoint",true)
            .put("pid",state.writerPid).put("process_start_elapsed_ms",state.writerStartElapsedMs)
            .put("checkpoint_elapsed_ms",state.checkpointElapsedMs)
            .put("original_enc_sha256",NativeFiveContinuityVault.sha256(File(root,"original.enc")))
            .put("state_enc_sha256",NativeFiveContinuityVault.sha256(File(root,"state.enc")))
            .put("d42_seals_qualified",false)
        writeAtomic(File(root,"ready.json"),metadata.toString())
        readyRecord=metadata
        // Existing bounded host helper must prove this PID alive, kill only verified D20, then launch READ.
        runBlocking {awaitCancellation()}
    }
    @Test fun readNativeFiveStateAfterActualProcessDeath() {
        check(selected==NativeFiveContinuityPolicy.Phase.READ && journalExact && conditionsExact && heldExact)
        val state=checkNotNull(expected)
        programs()
        for(goal in state.goals) {
            click("ambition-goal-${goal.id}") // explicit user resumption; no direct navigation callback
            waitFor("same adopted ambition") {has("ambition-detail") && vm.ambitionPage.value?.goalId==goal.id}
            assertEquals(goal,vm.ambitionPage.value!!.goal)
            val read=repository {vm.repo.readAmbitionPath(goal.id,vm.pack)}
            assertEquals(goal,read.goal)
            assertEquals(goal.heldPath,read.goal.heldPath)
            click("ambition-detail-back");waitFor("inventory") {has("ambition-new")}
        }
        val after=repository {vm.repo.backup()};validate(after)
        // Exact journal was checked BEFORE Main. Its normal Today display may add editorial receipts only.
        assertEquals(state.backup.entries.filterNot {it.kind=="editorial_shown"},
            after.entries.filterNot {it.kind=="editorial_shown"})
        assertEquals(state.goals.toSet(),vm.state.value.goals.toSet())
        assertNull(vm.state.value.live)
        preferencesAreOffline()
        explicitResume=true
    }
    private fun openAndAdopt(phrase:String) {
        click("ambition-new")
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        click("ambition-confirm-understanding")
        waitFor("actual C4 understanding") {!vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.path.seal!=null}
        click("ambition-step-known")
        val unknown=vm.ambitionAtelier.clarifications.value.questions.firstOrNull()
        if(unknown!=null) {
            click("ambition-protocol-unknown-${unknown.requirementId}")
            waitFor("explicit unknown") {!vm.ambitionAtelier.busy.value && vm.ambitionAtelier.configuration.value?.choices?.any {
                it.requirementId==unknown.requirementId && it.protocolId==null && it.declarationRef==null}==true}
        }
        for(protocol in listOf("run_marathon_42195","run_10k","split_longitudinal_gap","split_straddle_gap","hang_max","plank_120")) {
            for(question in vm.ambitionAtelier.clarifications.value.questions.filter {q->q.options.any {it.protocol.id==protocol}}) {
                val option=question.options.single {it.protocol.id==protocol}
                val values=option.fields.associate {field->field.key to when(field.key) {
                    "grip"->"pronation";"load"->"bodyweight";"terrain"->"road";"side"->"left"
                    "surface"->"SYNTHETIC · sol stable"
                    "description"->if(protocol=="hang_max") "pronation" else "SYNTHETIC · conditions déclarées"
                    else->null}}
                if(values.values.any {it==null} || option.fields.any {field->field.options.isNotEmpty() &&
                    field.options.none {it.value==values[field.key]}})continue
                click("ambition-protocol-option-${question.requirementId}-$protocol")
                for(field in option.fields) {
                    val value=checkNotNull(values[field.key])
                    if(field.options.isEmpty())compose.onNodeWithTag("ambition-protocol-field-${question.requirementId}-${field.key}")
                        .performScrollTo().performTextReplacement(value)
                    else click("ambition-protocol-condition-${question.requirementId}-${field.key}-$value")
                }
                click("ambition-protocol-save-${question.requirementId}")
                waitFor("condition reread") {!vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.path.seal!=null}
            }
        }
        seals[phrase]=vm.ambitionAtelier.presentation.value.path.seal?.name?:"UNKNOWN"
        click("ambition-step-path")
        val before=repository {vm.repo.current()}
        click("ambition-prepare-adoption")
        waitFor("adoption P4") {vm.ambitionAtelier.action.value?.phase==ActionPhase.PREPARED}
        assertEquals(before,repository {vm.repo.current()})
        val jobsBeforeAdoption=activityJob.children.toSet()
        click("action-confirm")
        waitFor("canonical adopted page") {has("ambition-detail") && vm.ambitionPage.value?.isCurrent==true &&
            vm.ambitionPage.value?.goal?.name==phrase}
        check(vm.ambitionPage.value!!.goal.heldPath!=null)
        awaitJobsStartedByAdoption(jobsBeforeAdoption)
    }
    private fun restoreOriginalAfterActivityClosed() {
        namespace.verify()
        requireNativeD20Fixture()
        val saved=checkNotNull(original)
        check(draftOwned && ::activityJob.isInitialized) {"FIVE_DRAFT_JOB_QUIESCENCE_NOT_PROVEN"}
        // Capture was made while Main was alive; never obtain a replacement scope after ViewModel.clear.
        repository {withTimeout(30_000) {activityJob.join()}}
        check(activityJob.isCompleted) {"FIVE_DRAFT_ACTIVITY_JOBS_NOT_TERMINATED"}
        // Authenticate again immediately before the only cleanup mutation, using the existing key.
        val authenticated=Codec.json.decodeFromString<Original>(vault.read(File(root,"original.enc"),NativeFiveContinuityVault.Purpose.ORIGINAL))
        check(authenticated==saved && saved.source==source && saved.run==run && saved.uid==Process.myUid())
        check(saved.backup.entries.isEmpty()) { "FIVE_CONTINUITY_NONEMPTY_ORIGINAL_NOT_ACQUIRED" }
        assertEquals("Refuse cleanup of recovery archives not acquired by this writer",
            expected?.automaticBackupOwnership.orEmpty(),repository {recoveryOwnership(app.repo)})
        check(!OutdoorLocalDataReset.hasStoredData(app)) {
            "FIVE_CONTINUITY_UNACQUIRED_OUTDOOR_DATA_REFUSE_CLEANUP" }
        requireExistingDraftAlias()
        draftOwnership.verifyOwnedFootprintBeforeClear()
        EncryptedAmbitionDraftStore(app).clear() // actual store, only the authenticated acquired namespace
        draftOwnership.finishAfterRealClear(saved.initialDraftRootExisted)
        draftNamespaceRestored=true
        repository {
            app.repo.reset() // Authenticated original is empty; restore(empty) would create a new archive.
            assertEquals(saved.backup.entries,app.repo.backup().entries)
            check(app.repo.automaticJournalBackups().isEmpty()) { "FIVE_CONTINUITY_ORIGINAL_RECOVERY_NOT_EMPTY" }
        }
        val stored=app.getSharedPreferences("assistant-cloud",android.content.Context.MODE_PRIVATE)
        val edit=stored.edit()
        if(saved.hadCloudEnabled)edit.putBoolean("enabled",saved.cloudEnabled) else edit.remove("enabled")
        if(saved.hadForcedBackend)edit.putString("forced",saved.forcedBackend) else edit.remove("forced")
        if(saved.hadHealthConsent)edit.putBoolean("health",saved.healthConsent) else edit.remove("health")
        check(edit.commit()) { "FIVE_CONTINUITY_ORIGINAL_PREFERENCES_NOT_COMMITTED" }
        val preferences=CloudAssistantPreferences(app)
        check(preferences.enabled==saved.cloudEnabled && preferences.forced==saved.forcedBackend && preferences.healthConsent==saved.healthConsent)
        check(stored.contains("enabled")==saved.hadCloudEnabled && stored.contains("forced")==saved.hadForcedBackend &&
            stored.contains("health")==saved.hadHealthConsent)
    }
    private suspend fun recoveryOwnership(repo:Repository):List<String> = repo.automaticJournalBackups()
        .map { "${it.id}\u0000${it.at}\u0000${it.entryCount}" }.sorted()
    private fun writeReceipt(bodyPassed:Boolean,restored:Boolean,failure:Throwable?) {
        val ready=readyRecord
        var filesRemoved=false
        if(restored && bodyPassed && selected==NativeFiveContinuityPolicy.Phase.READ) {
            namespace.verify()
            val names=setOf("original.enc","state.enc","ready.json")
            val files=root.listFiles().orEmpty()
            check(files.all {it.name in names && it.isFile && it.canonicalFile.parentFile==root.canonicalFile})
            files.forEach {check(it.delete())};check(root.delete())
            filesRemoved=true
        }
        val value=JSONObject().put("source",source).put("run",run).put("uid",Process.myUid())
            .put("suite",NativeFiveContinuityPolicy.SUITE).put("writer_method",NativeFiveContinuityPolicy.WRITE)
            .put("reader_method",NativeFiveContinuityPolicy.READ).put("synthetic",true).put("fixture_admitted",admission.admitted)
            .put("complete",selected==NativeFiveContinuityPolicy.Phase.READ && bodyPassed && restored && filesRemoved)
            .put("fixture_restored",restored).put("atelier_draft_namespace_restored",draftNamespaceRestored)
            .put("atelier_draft_owned",draftOwned).put("zero_reset_during_reader",selected==NativeFiveContinuityPolicy.Phase.READ)
            .put("synthetic_files_removed",filesRemoved)
            .put("journal_exact",journalExact).put("benchmark_conditions_exact",conditionsExact).put("held_paths_exact",heldExact)
            .put("explicit_resume_verified",explicitResume).put("automatic_resume_observed",automaticResume)
            .put("process_death_confirmed",selected==NativeFiveContinuityPolicy.Phase.READ && ready!=null)
            .put("writer_pid",ready?.optInt("pid")).put("writer_process_start_elapsed_ms",ready?.optLong("process_start_elapsed_ms"))
            .put("reader_pid",Process.myPid()).put("reader_process_start_elapsed_ms",Process.getStartElapsedRealtime())
            .put("original_enc_sha256",ready?.optString("original_enc_sha256"))
            .put("state_enc_sha256",ready?.optString("state_enc_sha256"))
            .put("d42_seals_qualified",false).put("error_category",failure?.javaClass?.simpleName)
        writeAtomic(receipt,value.toString())
    }
    private fun readBounded(file:File,max:Int):String {
        check(file.isFile && file.length() in 1..max.toLong())
        return file.inputStream().use {InputLimits.read(it,max)}.toString(Charsets.UTF_8)
    }
    private fun writeAtomic(file:File,text:String) {
        val atomic=AtomicFile(file);val out=atomic.startWrite()
        try {out.write(text.toByteArray(Charsets.UTF_8));atomic.finishWrite(out)}
        catch(error:Throwable) {atomic.failWrite(out);throw error}
    }
}
