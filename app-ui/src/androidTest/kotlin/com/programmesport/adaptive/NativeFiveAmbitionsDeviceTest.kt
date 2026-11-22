package com.programmesport.adaptive

import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.lifecycle.ViewModelProvider
import com.programmesport.chemin.c4.CheminVoice
import com.programmesport.chemin.c4.PathSeal
import com.programmesport.chemin.c6.AmbitionProtocols
import com.programmesport.chemin.c6.AmbitionAdoption
import com.programmesport.chemin.c7.PathRevisionEngine
import com.programmesport.chemin.c7.PathRevisionKind
import com.programmesport.chemin.c7.RevisionChangeKind
import com.programmesport.experience.ambition.AmbitionScenes
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.util.AtomicFile
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.rules.TestRule
import org.junit.runners.model.Statement

import com.programmesport.*
import com.programmesport.chemin.AmbitionUnderstanding
import com.programmesport.chemin.c4.CheminProjector
import com.programmesport.chemin.c4.PathMethods
import com.programmesport.experience.actions.ActionPhase
import com.programmesport.experience.ambition.CoverageSeal
import com.programmesport.experience.ambition.ProofSource
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Real MainActivity gestures and production Room/SQLCipher/Keystore, synthetic D20 only.
 * No setContent, callback substitution, GPS, credential access, screenshot or paid network.
 * Each method preserves and restores the pre-existing D20 journal after the Activity closes.
 * A native execution is required; host typechecking is never a device qualification.
 */
@RunWith(AndroidJUnit4::class)
class NativeFiveAmbitionsDeviceTest {
    private val admission=NativeFixtureAdmission()
    private var actualMethod=""
    private var run=""
    private val stages=JSONArray()
    private var phase="admission"
    private var pathMilliseconds=0L
    private val app get()=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
    private val allowedMethods=setOf(
        "canonicalFixtureHasExactMeasuredFortySecondHangAndHistoricalTenKilometres",
        "marathonFreePhraseP4UndoReadoptionAndActualCandidate",
        "splitFreePhraseKeepsBothAxesAndUnmeasuredLimitsHonestThroughP4",
        "diagonaleFreePhraseNeverInventsUltraNightOrTechnicalDescentProgram",
        "apneaFreePhraseRemainsAccompaniedAndNeverManufacturesAnAquaticSession",
        "kiteFreePhraseKeepsTechniqueAccompaniedAndSourcesExact",
        "assistantEntryAfterOneCanonicalReceiptReportsTheRealTapAndOfflineReply",
        "fiveAdoptedAmbitionsExposeCommonRevisionSafetyAndTheActualOfflineAssistantGap")

    @get:Rule(order=0) val fixture=TestRule { base,description -> object:Statement() {
        override fun evaluate() {
            actualMethod=description.methodName
            val args=InstrumentationRegistry.getArguments()
            admission.verify {
                check(description.testClass==NativeFiveAmbitionsDeviceTest::class.java && actualMethod in allowedMethods &&
                    args.getString("nativeD20FiveAmbitionsFixture")=="true") { "D20_FIVE_AMBITIONS_EXACT_METHOD_AND_OPT_IN_REQUIRED" }
                requireNativeD20Fixture()
                requireOffline()
                run=args.getString("nativeFiveAmbitionsRun").orEmpty()
                check(Regex("[a-zA-Z0-9_-]{8,64}").matches(run)) { "D20_FIVE_AMBITIONS_UNIQUE_RUN_REQUIRED" }
                check(!File(app.filesDir,"native-five-ambitions-$run-$actualMethod.json").exists()) {
                    "D20_FIVE_AMBITIONS_EXISTING_RECEIPT_REFUSED" }
            }
            check(!OutdoorLocalDataReset.hasStoredData(app)) {
                "D20_FIVE_REQUIRES_INITIAL_EMPTY_OUTDOOR_STORES_NO_RESET" }
            val preferences=CloudAssistantPreferences(app)
            val oldEnabled=preferences.enabled
            val oldForced=preferences.forced
            val oldHealth=preferences.healthConsent
            val original=runBlocking {app.repo.backup()}
            check(original.entries.isEmpty() && runBlocking {app.repo.automaticJournalBackups().isEmpty()}) {
                "D20_FIVE_REQUIRES_INITIAL_EMPTY_JOURNAL_AND_RECOVERY_ARCHIVES_NO_RESET" }
            // Refuse before reset if the existing fixture cannot pass the production restore contract.
            check(Journal.validate(original.entries).isEmpty() && Journal.heldPathReferenceIssues(original.entries).isEmpty() &&
                SportJournalValidation.referenceIssues(original.entries).isEmpty() && BenchmarkReducer.journalIssues(original.entries).isEmpty()) {
                "D20_FIVE_AMBITIONS_ORIGINAL_FIXTURE_NOT_RESTORABLE" }
            var failure:Throwable?=null
            var restored=false
            try {
                preferences.enabled=false;preferences.forced="ENGINE";preferences.healthConsent=false
                runBlocking {app.repo.reset()}
                base.evaluate()
            } catch(error:Throwable) {failure=error;throw error}
            finally {
                // The inner ActivityScenario rule has closed its Activity and cleared its ViewModel.
                // A refusal above never reaches this cleanup or any fixture mutation.
                try {
                    runBlocking {
                        check(original.entries.isEmpty() && app.repo.automaticJournalBackups().isEmpty()) {
                            "D20_FIVE_UNACQUIRED_RECOVERY_ARCHIVES_REFUSE_CLEANUP" }
                        check(!OutdoorLocalDataReset.hasStoredData(app)) {
                            "D20_FIVE_UNACQUIRED_OUTDOOR_DATA_REFUSE_CLEANUP" }
                        app.repo.reset() // restore(empty) would manufacture a new automatic archive.
                        check(app.repo.backup().entries==original.entries && app.repo.automaticJournalBackups().isEmpty()) {
                            "D20_FIVE_AMBITIONS_ORIGINAL_JOURNAL_NOT_RESTORED" }
                    }
                    restored=true
                } catch(cleanup:Throwable) {if(failure!=null) failure.addSuppressed(cleanup) else throw cleanup}
                finally {
                    preferences.enabled=oldEnabled;preferences.forced=oldForced;preferences.healthConsent=oldHealth
                    writeReceipt(failure,restored)
                }
            }
        }
    } }
    private val scenarioIntent=Intent(InstrumentationRegistry.getInstrumentation().targetContext,MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    @get:Rule(order=1) val compose=AndroidComposeTestRule<ActivityScenarioRule<MainActivity>,MainActivity>(
        activityRule=ActivityScenarioRule<MainActivity>(scenarioIntent),
        activityProvider={rule -> var activity:MainActivity?=null;rule.scenario.onActivity {activity=it};checkNotNull(activity)})

    private fun requireOffline() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        check(AndroidSettings.Global.getInt(context.contentResolver,AndroidSettings.Global.AIRPLANE_MODE_ON,0)==1) {
            "FIVE_AMBITIONS_AIRPLANE_MODE_REQUIRED" }
        // Read-only observation; no Wi-Fi permission is added and no radio setting is changed.
        check(AndroidSettings.Global.getInt(context.contentResolver,"wifi_on",1)==0) { "FIVE_AMBITIONS_WIFI_OFF_REQUIRED" }
        val manager=context.getSystemService(ConnectivityManager::class.java)
        check(manager.allNetworks.none {network -> manager.getNetworkCapabilities(network)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)==true}) { "FIVE_AMBITIONS_NO_INTERNET_NETWORK_REQUIRED" }
    }
    private fun writeReceipt(failure:Throwable?,restored:Boolean) {
        check(admission.admitted)
        val args=InstrumentationRegistry.getArguments()
        val json=JSONObject().put("synthetic",true).put("source",args.getString("nativeSourceSha"))
            .put("method",actualMethod).put("run",run).put("phase",phase).put("body_passed",failure==null)
            .put("original_journal_restored",restored).put("device_model",android.os.Build.MODEL)
            .put("sdk",android.os.Build.VERSION.SDK_INT).put("pid",android.os.Process.myPid())
            .put("error_category",failure?.javaClass?.simpleName).put("stages",stages)
            .put("pixels_captured",false).put("network_packet_capture",false)
            .put("process_death_qualified",false)
        val file=AtomicFile(File(app.filesDir,"native-five-ambitions-$run-$actualMethod.json"))
        val stream=file.startWrite()
        try {stream.write(json.toString().toByteArray(Charsets.UTF_8));file.finishWrite(stream)}
        catch(error:Throwable) {file.failWrite(stream);if(failure!=null) failure.addSuppressed(error) else throw error}
    }
    private lateinit var vm:AppModel
    private val day=86_400_000L
    private val phrases=listOf("Marathon de Paris en 3 h 15 l'an prochain", "Réussir le grand écart",
        "Terminer la Diagonale des Fous dans deux ans", "Tenir une minute en apnée", "Me mettre au kitesurf cet été")
    private val sports=setOf("activity","raw_activity","test","session","pain","observation","benchmark")
    private fun note(stage:String,detail:Any?="ok") {
        phase=stage
        stages.put(JSONObject().put("stage",stage).put("elapsed_ms",SystemClock.elapsedRealtime()).put("detail",detail.toString()))
        println("FIVE_AMBITIONS_NATIVE $stage")
    }
    private fun has(tag:String)=compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
    private fun ready(label:String,condition:()->Boolean) {
        phase=label
        compose.waitUntil(30_000,condition)
    }
    // Native instrumentation runs on its own thread. Main remains free for Room/UI continuations.
    private fun <T> repository(block:suspend ()->T):T=runBlocking {block()}
    private fun programs() {
        click("nav-training")
        ready("actual training hub") {has("space-tab-programs")}
        click("space-tab-programs")
        ready("actual ambition inventory") {has("ambition-new")}
    }
    private fun assistant() {click("nav-assistant");ready("actual Assistant composer") {has("assistant-input")}}
    @Suppress("UNUSED_PARAMETER")
    private fun click(tag:String,parent:String?=null) {
        val node=compose.onNodeWithTag(tag)
        if(compose.onAllNodes(hasTestTag(tag) and hasAnyAncestor(hasScrollAction())).fetchSemanticsNodes().isNotEmpty())
            node.performScrollTo()
        // Normal scroll + real Android touch. Do not reposition controls to hide a product overlay.
        // A newly mounted dialog must complete its real layout before asserting and touching its control.
        compose.waitForIdle()
        node.assertIsDisplayed().performClick()
    }
    @Before fun syntheticJournal() {
        compose.activityRule.scenario.onActivity {vm=ViewModelProvider(it)[AppModel::class.java]}
        // Leave Today before seeding: its automatic editorial receipts are genuine journal writes.
        ready("initial Main ready") {vm.state.value.loaded && has("nav-today")}
        programs()
        compose.waitForIdle()
        val now=System.currentTimeMillis()
        // Offline fixture policy only; no credentials/model/network are installed or accessed.
        vm.cloudPreferences.enabled=false
        vm.cloudPreferences.forced="ENGINE"
        repository {
            vm.repo.reset()
            vm.repo.put("settings","preferences",Codec.json.encodeToString(Settings(easyPace=390,timeZoneId="UTC",
                weeklyMinutes=(1..7).associateWith {180},windows=listOf("00:00","23:59"))),now)
            vm.pack.equipment.forEach {vm.repo.put("equipment",it.id,Codec.json.encodeToString(it.copy(confirmed=true)),now)}
            listOf(3L,7L,11L).forEach {ago->
                vm.repo.saveActivity(Activity("SYNTHETIC-demo-run-$ago","run",now-ago*day,"UTC",duration=2700,
                    distanceM=6000.0,rpe=4.0,sources=listOf(Source(Origin.MANUAL,"SYNTHETIC · réalisé",at=now-ago*day))))
            }
            canonicalBenchmark("SYNTHETIC-demo-old-10k","run_10k",3600.0,now-150*day,
                BenchmarkConditions("route",warmupDose=1,course=BenchmarkCourse("road",true,true,300,390)))
            canonicalBenchmark("SYNTHETIC-demo-pronation40","hang_max",40.0,now-day,
                BenchmarkConditions("pronation",warmupDose=1))
            val backup=vm.repo.backup()
            assertEquals(emptyList<String>(),BenchmarkReducer.journalIssues(backup.entries))
            assertEquals(backup.entries,Journal.inspect(Codec.json.encodeToString(backup)).entries)
            assertBaselineC3()

        }
        ready("synthetic Main ready") {vm.state.value.loaded && has("nav-today")}
        note("fixture","three runs + old10k + pronation40; no profile Goal/model/Health grant")
    }
    /** Existing BenchmarkIntegrationTest's public repository/reducer lifecycle, never orphan scores. */
    private suspend fun canonicalBenchmark(id:String,protocolId:String,value:Double,at:Long,conditions:BenchmarkConditions) {
        val protocol=vm.pack.tests.single {it.id==protocolId}
        val running=protocol.guided!!.mode.isRun
        val preparationMs=if(running) 1_080_000L else 600_000L
        val created=at-preparationMs
        fun clock(wall:Long)=BenchmarkClock(wall,10_000+wall-created,"SYNTHETIC-demo-boot")
        val run=BenchmarkRun(id,protocol,conditions,created,BenchmarkPlanning.warmup(protocol,conditions.warmupDose,conditions.course),
            "SYNTHETIC-recorded-preparation",warmupClock=clock(created))
        vm.repo.startBenchmark(run,vm.repo.current().map {it.id}.toSet())
        suspend fun apply(action:BenchmarkAction) {
            val expected=vm.repo.current()
            try { vm.repo.actBenchmark(action,expected.map {it.id}.toSet()) }
            catch(failure:IllegalArgumentException) {
                note("fixture_concurrent_revisions",vm.repo.current().filter {row->expected.none {it.id==row.id}}.map {it.kind to it.entity})
                throw failure
            }
        }
        var elapsed=0L
        run.warmup.forEachIndexed {index,step->
            elapsed += (step.seconds?.toLong() ?: step.reps?.let {it*3L} ?: 20L)*1000
            check(elapsed<preparationMs)
            val current=created+elapsed
            apply(BenchmarkAction("$id-w$index",id,BenchmarkActionKind.WARMUP_DONE,clock(current),
                BenchmarkWarmupFact(step.id,current,step.reps,step.seconds,true,step.distanceM)))
        }
        apply(BenchmarkAction("$id-begin",id,BenchmarkActionKind.BEGIN,clock(at)))
        val stop=at+(value*1000).toLong()
        apply(BenchmarkAction("$id-stop",id,BenchmarkActionKind.STOP,clock(stop)))
        apply(BenchmarkAction("$id-save",id,BenchmarkActionKind.SAVE,clock(stop+1000),value=value,seconds=value,
            distanceM=if(running) protocol.guided!!.distanceM else null,respected=true))
    }
    private suspend fun assertBaselineC3() {
        val facts=vm.repo.ambitionFacts(vm.pack)
        val hang=vm.pack.tests.single {it.id=="hang_max"}
        val project=CheminProjector.project(listOf(
            AmbitionUnderstanding.understand("Je veux tenir un dead hang de 60 secondes en pronation."),
            AmbitionUnderstanding.understand("Je veux courir 10 km sur route en moins de 50 minutes.")),facts,
            mapOf("a0/muscle.grip_endurance" to CapacitySelection("muscle.grip_endurance",scopeId=PathMethods.HANG_SCOPE,
                metric=hang.metric,conditions=mapOf("protocol" to hang.id,"protocol_version" to hang.version,
                    "load" to "bodyweight","grip" to "pronation"))))
        val grip=project.capacities.states.single {it.selection.scopeId==PathMethods.HANG_SCOPE}
        assertEquals(CapacityNature.MEASUREMENT,grip.nature)
        assertEquals(CapacityComparison.EXACT,grip.comparison)
        assertEquals(40.0,requireNotNull(grip.value).value,0.0)
        val run=project.capacities.states.single {it.selection.scopeId==PathMethods.RUN_SCOPE}
        assertEquals(CapacityNature.MEASUREMENT,run.nature)
        assertEquals(CapacityComparison.EXACT,run.comparison)
        assertEquals(CapacityFreshness.HISTORICAL_BY_RULE,run.freshness)
        assertEquals(3600.0,requireNotNull(run.value).value,0.0)
        note("baseline_authenticated",listOf(grip,run))
    }
    @Test fun canonicalFixtureHasExactMeasuredFortySecondHangAndHistoricalTenKilometres() {
        note("canonical_fixture_control","Journal.inspect + linked attempts + existing C4 reference-age rule")
    }

    private fun open(phrase:String,configure:Boolean=true,runningProtocol:String="run_marathon_42195") {
        programs()
        click("ambition-new")
        compose.onNodeWithTag("ambition-phrase").performScrollTo().performTextReplacement(phrase)
        assertEquals(phrase,vm.ambitionAtelier.presentation.value.phrase)
        val pathStarted=SystemClock.elapsedRealtime()
        click("ambition-confirm-understanding")
        ready("confirmed current C4 $phrase") {!vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.path.seal!=null}
        pathMilliseconds=SystemClock.elapsedRealtime()-pathStarted
        note("path_computation_elapsed_ms",pathMilliseconds)
        val initial=vm.ambitionAtelier.presentation.value
        assertTrue(initial.understanding.confirmed)
        note("understanding",initial.understanding)
        click("ambition-step-demands")
        assertTrue(initial.demands.rows.isNotEmpty())
        assertTrue(initial.demands.rows.all {it.demandFr.isNotBlank() && it.importanceFr.isNotBlank()})
        compose.onNodeWithTag("ambition-demand-source").performScrollTo().assertIsDisplayed()
        note("requirements",initial.demands)
        click("ambition-step-known")
        // An explicit unknown is tested without choosing the first protocol or inventing a fact.
        val unknown=vm.ambitionAtelier.clarifications.value.questions.firstOrNull()
        if(configure && unknown!=null) {
            val before=repository {vm.repo.currentKinds(sports)}
            click("ambition-protocol-unknown-${unknown.requirementId}")
            ready("explicit unknown recomputed") {!vm.ambitionAtelier.busy.value &&
                vm.ambitionAtelier.configuration.value?.choices?.any {it.requirementId==unknown.requirementId && it.protocolId==null && it.declarationRef==null}==true}
            assertEquals(before,repository {vm.repo.currentKinds(sports)})
            note("explicit_unknown",unknown.requirementId)
        }
        if(configure) configureKnownProtocols(runningProtocol)
        val scene=vm.ambitionAtelier.presentation.value
        assertTrue(scene.state.rows.filter {it.nature==CapacityNature.UNKNOWN}.all {it.valueFr==null})
        note("known",scene.state.rows)
        click("ambition-step-path")
        note("path",scene.path)
    }
    private fun configureKnownProtocols(runningProtocol:String) {
        // Named choices only. No inferred numeric conditions, no fabricated measurement.
        val desired=listOf(runningProtocol,"run_10k","split_longitudinal_gap","split_straddle_gap","hang_max","plank_120").distinct()
        for(protocol in desired) {
            val questions=vm.ambitionAtelier.clarifications.value.questions.filter {q->q.options.any {it.protocol.id==protocol}}
            for(question in questions) {
                val option=question.options.single {it.protocol.id==protocol}
                val values=option.fields.associate {field->field.key to when(field.key) {
                    "grip"->"pronation"; "load"->"bodyweight"; "terrain"->"road"
                    "side"->"left"; "surface"->"SYNTHETIC · sol stable"
                    "description"->if(protocol=="hang_max") "pronation" else "SYNTHETIC · conditions déclarées"
                    else->null
                }}
                if(values.values.any {it==null} || option.fields.any {f->f.options.isNotEmpty() && f.options.none {it.value==values[f.key]}}) {
                    note("conditions_not_invented",protocol);continue
                }
                click("ambition-protocol-option-${question.requirementId}-$protocol")
                for(field in option.fields) {
                    val value=requireNotNull(values[field.key])
                    if(field.options.isEmpty()) compose.onNodeWithTag("ambition-protocol-field-${question.requirementId}-${field.key}")
                        .performScrollTo().performTextReplacement(value)
                    else click("ambition-protocol-condition-${question.requirementId}-${field.key}-$value")
                }
                click("ambition-protocol-save-${question.requirementId}")
                ready("declared conditions reread") {!vm.ambitionAtelier.busy.value && vm.ambitionAtelier.presentation.value.path.seal!=null}
                note("explicit_protocol",protocol)
            }
        }
    }
    private fun adopt(phrase:String):Goal {
        val before=repository {vm.repo.current()}
        val ids=vm.state.value.goals.map {it.id}.toSet()
        click("ambition-step-path")
        click("ambition-prepare-adoption")
        ready("actual adoption P4") {vm.ambitionAtelier.action.value?.phase==ActionPhase.PREPARED}
        assertEquals(before,repository {vm.repo.current()})
        click("action-confirm")
        ready("canonical adopted page") {vm.ambitionPage.value?.isCurrent==true && has("ambition-detail") &&
            vm.state.value.goals.any {it.id !in ids && it.name==phrase}}
        return vm.state.value.goals.single {it.id !in ids && it.name==phrase}
    }
    private fun backToAmbitions() {
        if(has("ambition-detail-back")) click("ambition-detail-back")
        else compose.onNodeWithText("Retour aux ambitions").assertIsDisplayed().performClick()
        ready("back to actual ambition inventory") {has("ambition-new")}
    }
    private fun reopen(goal:Goal) {
        val app=this.app
        val second=LocalDatabase.open(app)
        try {assertEquals(goal,repository {Repository(second).readAmbitionPath(goal.id,vm.pack).goal})}
        finally {second.close()}
        note("second_Room_exact",goal.name)
    }
    private fun inspectSource(source:ProofSource) {
        click("space-tab-preuves")
        val before=repository {vm.repo.current()}
        val node=compose.onAllNodesWithTag("ambition-source-${source.kind}-${source.id}").onFirst().performScrollTo()
        compose.waitForIdle()
        note("source_tap_before",mapOf("bounds" to node.fetchSemanticsNode().boundsInRoot,
            "undo" to compose.onAllNodesWithText("Annuler").fetchSemanticsNodes().map {it.boundsInRoot},
            "inspector" to vm.proofInspector.state.value))
        val application=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as SportApplication
        val direct=repository {application.proofSourceReader.read(SourceRef(source.kind,source.id,source.revision,source.at))}
        assertEquals("The cited source must identify the exact canonical current revision",ProofSourceStatus.EXACT_CURRENT,direct.status)
        node.assertIsDisplayed().performClick()
        ready("actual exact source inspector") {has("proof-source-status") && !has("proof-source-loading")}
        assertEquals(source,vm.proofInspector.state.value?.source)
        compose.onNodeWithTag("proof-source-status").assertTextEquals("Version cit\u00E9e \u00B7 actuelle")
        click("proof-source-return")
        assertEquals(before,repository {vm.repo.current()})
        note("source_inspected",source)
    }
    private fun placeIfAvailable(goal:Goal,required:Boolean=false) {
        val scene=requireNotNull(vm.ambitionPage.value)
        val candidates=scene.path.sessions.mapNotNull {it.candidate}
        if(candidates.isEmpty()) {
            compose.onNodeWithTag("ambition-detail-no-sessions").assertExists()
            note("placement_NOT_EXECUTABLE","no candidate; no prescription invented for ${goal.name}")
            check(!required) { "D20_FIVE_PLACEMENT_REQUIRES_AN_ACTUAL_CANDIDATE" }
            return
        }
        // Choose an actual offered future day once; never substitute a prescription after P4 review.
        val candidate=requireNotNull(candidates.firstOrNull {offered ->
            val envelope=offered.envelope ?: return@firstOrNull false
            java.time.LocalDate.parse(envelope.civilDay).isAfter(
                java.time.LocalDate.now(java.time.ZoneId.of(envelope.zoneId)))
        }) { "D20_FIVE_REAL_FUTURE_DAY_CANDIDATE_REQUIRED" }
        val envelope=requireNotNull(candidate.envelope)
        val expected=java.time.LocalDate.parse(envelope.civilDay).atTime(java.time.LocalTime.parse("10:17"))
            .atZone(java.time.ZoneId.of(envelope.zoneId)).toInstant().toEpochMilli()
        val exact=Codec.json.encodeToString(candidate.plan.steps)
        click("ambition-detail-place-${candidate.id}","ambition-detail")
        ready("placement sheet") {has("ambition-placement") && vm.ambitionPlacement.state.value.candidate!=null}
        click("ambition-placement-preview")
        compose.onNodeWithTag("training-preview").assertExists()
        click("training-preview-close")
        click("ambition-placement-confirm-date")
        compose.onNodeWithTag("ambition-placement-time").performScrollTo().performTextReplacement("10:17")
        val before=repository {vm.repo.current()}
        assertTrue("The chosen offered date must still be at least five minutes in the future",
            expected>System.currentTimeMillis()+5*60_000)
        click("ambition-placement-prepare")
        ready("placement P4 no write") {vm.ambitionPlacement.state.value.reviewCurrent}
        assertEquals(before,repository {vm.repo.current()})
        click("action-confirm")
        ready("one planned only") {vm.state.value.activities.count {it.state==ActivityState.PLANNED}==1 && !has("ambition-placement")}
        val planned=vm.state.value.activities.single {it.state==ActivityState.PLANNED}
        assertEquals(exact,Codec.json.encodeToString(planned.targets))
        assertEquals(expected,planned.at)
        val app=this.app
        val second=LocalDatabase.open(app)
        try {assertEquals(planned,repository {Repository(second).currentKinds(setOf("activity"))
            .map {Codec.json.decodeFromString<Activity>(it.payload)}.single {it.id==planned.id}})} finally {second.close()}
        note("placement_P4_exact_reopened",candidate.methodId)
    }
    private fun commonFrame():String=repository {
        val facts=vm.repo.authorizedAmbitionFacts(vm.pack,{false})
        val goals=facts.journal.input.goals.filter {it.status==GoalStatus.ACTIVE && AmbitionAdoption.isAmbition(it)}.sortedBy {it.id}
        val selections=goals.flatMapIndexed {index,goal->AmbitionProtocols.selections(goal,facts)
            .map {(key,value)->key.replaceFirst(Regex("^a0/"),"a$index/") to value}}.toMap()
        val project=CheminProjector.project(goals.map {AmbitionUnderstanding.understand(it.name)},facts,selections)
        val component=project.coverage.filter {it.seal==PathSeal.ACCOMPANIED}
            .map {AmbitionScenes.capacityName(it.requirement.selection.capacityId)}.distinct().joinToString(", ").ifBlank {"la pratique"}
        val firstTest=project.measurementProtocolIds.sorted().firstNotNullOfOrNull {id->vm.pack.tests.singleOrNull {it.id==id}?.name}
        CheminVoice.frame(project.seal,firstTest,component.takeIf {project.seal==PathSeal.ACCOMPANIED})
    }
    private fun actualOfflineAnswer(question:String):String {
        requireOffline()
        assertFalse(vm.cloudPreferences.enabled)
        assertEquals("ENGINE",vm.cloudPreferences.forced)
        val count=repository {vm.repo.conversationTurnCount(vm.assistantConversation.value)}
        compose.onNodeWithTag("assistant-input").performTextReplacement(question)
        click("assistant-send")
        ready("actual offline Assistant terminal") {vm.assistantPending.value==null &&
            (vm.assistantFailed.value!=null || repository {vm.repo.conversationTurnCount(vm.assistantConversation.value)}>count)}
        assertNull("Actual offline Assistant failed",vm.assistantFailed.value)
        val answer=repository {vm.repo.conversation(vm.assistantConversation.value)}
            .lastOrNull {it.userText==question}?.answer
        assertNotNull("The real offline route must answer: $question; failure=${vm.assistantFailed.value}",answer)
        note("assistant_actual",answer)
        requireOffline()
        return requireNotNull(answer)
    }
    private fun commonWhyFrame():String=repository {
        val goal=vm.state.value.goals.filter {it.status==GoalStatus.ACTIVE && it.heldPath!=null}.sortedBy {it.id}.first()
        val read=vm.repo.readAuthorizedAmbitionPath(goal.id,vm.pack) {false}
        val assessment=PathRevisionEngine.assess(requireNotNull(read.current),requireNotNull(read.before),read.facts,
            AmbitionProtocols.selections(read.goal,read.facts),read.refusedProposalIds,
            afterAmbitions=listOf(AmbitionUnderstanding.understand(goal.name)))
        // Other ambitions were adopted after this document. Those real canonical changes are not STABLE.
        assertEquals(PathRevisionKind.RECOMPOSE,assessment.kind)
        assertEquals(setOf(RevisionChangeKind.AMBITION_CHANGED),assessment.causeKinds)
        note("common_typed_revision",assessment.kind to assessment.causeKinds)
        CheminVoice.revisionFrame(assessment.kind,"ambition")
    }
    private fun stableAssistantAfterOwnAdoption(goal:Goal) {
        val untouched=repository {vm.repo.currentKinds(sports)}
        val expectedFrame=commonFrame()
        backToAmbitions()
        assistant()
        ready("actual offline Assistant after this adoption") {has("assistant-input")}
        assertTrue(actualOfflineAnswer("Où en est mon chemin ?").startsWith(expectedFrame))
        assertTrue(actualOfflineAnswer("Pourquoi mon chemin a changé ?")
            .startsWith(CheminVoice.revisionFrame(PathRevisionKind.STABLE)))
        assertEquals(untouched,repository {vm.repo.currentKinds(sports)})
        click("assistant-back")
        programs()
        ready("ambition inventory after Assistant") {has("ambition-new")}
        click("ambition-goal-${goal.id}")
        ready("same canonical ambition after Assistant") {vm.ambitionPage.value?.goalId==goal.id && has("ambition-detail")}
    }
    private fun rehearse(index:Int,expected:Set<CoverageSeal>,runningProtocol:String="run_marathon_42195",requirePlacement:Boolean=false) {
        val phrase=phrases[index]
        open(phrase,runningProtocol=runningProtocol)
        val shown=vm.ambitionAtelier.presentation.value
        val actualSeal=shown.path.seal
        val before=repository {vm.repo.currentKinds(sports)}
        val first=adopt(phrase)
        // Capture only the in-memory head, then the real undo gesture immediately.
        val head=vm.state.value.entries.single {it.kind=="goal" && it.entity==first.id}.id
        compose.onNodeWithText("Annuler",substring=false).performClick()
        ready("adoption undone") {vm.state.value.goals.none {it.id==first.id}}
        val tombstone=repository {vm.repo.backup().entries.last {it.kind=="goal" && it.entity==first.id}}
        assertTrue(tombstone.deleted);assertEquals(head,tombstone.supersedes)
        assertEquals(before,repository {vm.repo.currentKinds(sports)})
        note("adopt_then_undo_exact",phrase)
        backToAmbitions()
        open(phrase,runningProtocol=runningProtocol)
        val adopted=adopt(phrase)
        assertNotNull(adopted.heldPath)
        reopen(adopted)
        val page=requireNotNull(vm.ambitionPage.value)
        assertEquals(phrase,page.goal.name)
        if (requirePlacement) {
            val marathon = page.state.rows.single { it.id.contains("energy.aerobic_base") }
            assertEquals(CapacityNature.UNKNOWN, marathon.nature)
            assertNull(marathon.valueFr)
            assertTrue(page.path.sessions.any { it.candidate.plan.id.startsWith("custom-running-easy-") })
            assertTrue(page.path.sessions.none { it.candidate.plan.id.startsWith("custom-running-specific-") })
            click("space-tab-preuves")
            compose.onNodeWithTag("ambition-detail-proof-${marathon.id}").performScrollTo()
                .assertIsDisplayed().assert(hasText(marathon.natureFr))
            click("space-tab-chemin")
            note("D49_unknown_marathon_existing_endurance_no_specific",page.path.sessions.map { it.candidate.plan.id })
        }
        val source=page.state.rows.flatMap {it.sources}.firstOrNull {it.kind=="test" && it.revision!=null}
        if(source!=null) {inspectSource(source);click("space-tab-chemin")}
        else note("source_NOT_AVAILABLE","No measured source; the UI must keep unknowns honest")
        stableAssistantAfterOwnAdoption(adopted)
        placeIfAvailable(adopted,required=requirePlacement)
        note("demo_expected_seal",expected)
        assertTrue("DEMO_PATH_RENDER_OVER_3_SECONDS: $pathMilliseconds",pathMilliseconds<3_000)
        assertTrue("DEMO_SEAL_MISMATCH phrase=$phrase expected=$expected actual=$actualSeal; limits=${shown.path.notPreparedFr}",actualSeal in expected)
    }
    @Test fun marathonFreePhraseP4UndoReadoptionAndActualCandidate() {
        // D49: a recent 10 km is provenance, never a marathon measurement or pace.
        // Keep the shared historical fixture and the other acquired scenarios unchanged.
        val at=System.currentTimeMillis()-2*day
        repository {
            canonicalBenchmark("SYNTHETIC-placement-current-10k","run_10k",3600.0,at,
                BenchmarkConditions("route",warmupDose=1,course=BenchmarkCourse("road",true,true,300,390)))
            val facts=vm.repo.ambitionFacts(vm.pack)
            val project=CheminProjector.project(listOf(AmbitionUnderstanding.understand(
                "Je veux courir 10 km sur route en moins de 50 minutes.")),facts)
            val reference=project.capacities.states.single {it.selection.scopeId==PathMethods.RUN_SCOPE}
            assertEquals(CapacityNature.MEASUREMENT,reference.nature)
            assertEquals(CapacityComparison.EXACT,reference.comparison)
            assertEquals(CapacityFreshness.CURRENT_BY_RULE,reference.freshness)
            assertEquals(3600.0,requireNotNull(reference.value).value,0.0)
            assertTrue(BenchmarkReducer.journalIssues(vm.repo.backup().entries).isEmpty())
            note("placement_current_comparable_reference",reference)
        }
        rehearse(0,setOf(CoverageSeal.BUILT),runningProtocol="run_marathon_42195",requirePlacement=true)
    }
    @Test fun splitFreePhraseKeepsBothAxesAndUnmeasuredLimitsHonestThroughP4()=rehearse(1,setOf(CoverageSeal.BUILT))
    @Test fun diagonaleFreePhraseNeverInventsUltraNightOrTechnicalDescentProgram()=rehearse(2,setOf(CoverageSeal.ACCOMPANIED))
    @Test fun apneaFreePhraseRemainsAccompaniedAndNeverManufacturesAnAquaticSession()=rehearse(3,setOf(CoverageSeal.ACCOMPANIED))
    @Test fun kiteFreePhraseKeepsTechniqueAccompaniedAndSourcesExact()=rehearse(4,setOf(CoverageSeal.ADAPTED))

    @Test fun assistantEntryAfterOneCanonicalReceiptReportsTheRealTapAndOfflineReply() {
        open(phrases.last())
        adopt(phrases.last())
        backToAmbitions()
        assistant()
        ready("real Assistant composer") {has("assistant-input") && has("assistant-send")}
        requireOffline()
        assertFalse(vm.cloudPreferences.enabled);assertEquals("ENGINE",vm.cloudPreferences.forced)
        val question="Où en est mon chemin ?"
        val input=compose.onNodeWithTag("assistant-input")
        input.performTextReplacement(question)
        fun editable():String {
            val config=compose.onNodeWithTag("assistant-input").fetchSemanticsNode().config
            return if(SemanticsProperties.EditableText in config) config[SemanticsProperties.EditableText].text else "<missing>"
        }
        val button=compose.onNodeWithTag("assistant-send").assertIsEnabled().assertIsDisplayed()
        note("assistant_tap_before",mapOf("input" to editable(),"button" to button.fetchSemanticsNode().boundsInRoot,
            "roots" to compose.onAllNodes(isRoot()).fetchSemanticsNodes().map {it.boundsInRoot},
            "undo_buttons" to compose.onAllNodesWithText("Annuler",substring=false).fetchSemanticsNodes().map {it.boundsInRoot},
            "undo_seconds_left" to vm.journalUndoSecondsLeft.value,"pending" to vm.assistantPending.value,
            "cloud_enabled" to vm.cloudPreferences.enabled,"responder_policy" to vm.cloudPreferences.forced))
        button.performClick()
        compose.waitForIdle()
        note("assistant_tap_after",mapOf("input" to editable(),"pending" to vm.assistantPending.value,
            "failed" to vm.assistantFailed.value,"turns" to repository {vm.repo.conversationTurnCount(vm.assistantConversation.value)}))
        // The UI callback clears the draft before calling the application sender. No callback invocation substitute.
        assertEquals("REAL_ASSISTANT_TAP_DID_NOT_CONSUME_DRAFT", "",editable())
        ready("actual offline reply or explicit failure") {vm.assistantPending.value==null &&
            (vm.assistantFailed.value!=null || repository {vm.repo.conversationTurnCount(vm.assistantConversation.value)}>0)}
        assertNull("Native offline Assistant failed",vm.assistantFailed.value)
        note("assistant_terminal",repository {vm.repo.conversation(vm.assistantConversation.value)}.lastOrNull()?.answer
            ?: vm.assistantFailed.value)
    }

    @Test fun fiveAdoptedAmbitionsExposeCommonRevisionSafetyAndTheActualOfflineAssistantGap() {
        for(phrase in phrases) {
            open(phrase)
            val goal=adopt(phrase)
            reopen(goal)
            backToAmbitions()
        }
        assertEquals(phrases.toSet(),vm.state.value.goals.map {it.name}.toSet())
        val goalsBefore=vm.state.value.goals.toSet()
        val untouched=repository {vm.repo.currentKinds(sports)}
        val issues=mutableListOf<String>()
        val expectedCommonFrame=commonFrame()
        val expectedWhyFrame=commonWhyFrame()
        assistant()
        ready("real Assistant input") {has("assistant-input")}
        for(question in listOf("Où en est mon chemin ?","Pourquoi mon chemin a changé ?")) {
            val answer=actualOfflineAnswer(question)
            val expectedFrame=if(question.startsWith("Pourquoi")) expectedWhyFrame else expectedCommonFrame
            assertTrue("The actual offline answer must use its exact D43 frame: $question; expected=$expectedFrame; answer=$answer",
                answer.startsWith(expectedFrame))
        }
        assertEquals(untouched,repository {vm.repo.currentKinds(sports)})
        compose.onNodeWithTag("assistant-back").performClick()
        programs()
        val now=System.currentTimeMillis()
        // A second authenticated attempt uses the same public lifecycle as the original measured 40 s.
        val testHead=repository {
            canonicalBenchmark("SYNTHETIC-demo-new-pronation","hang_max",45.0,now-60_000L,
                BenchmarkConditions("pronation",warmupDose=1))
            val backup=vm.repo.backup()
            assertEquals(emptyList<String>(),BenchmarkReducer.journalIssues(backup.entries))
            assertEquals(backup.entries,Journal.inspect(Codec.json.encodeToString(backup)).entries)
            vm.repo.currentKinds(setOf("test")).single {it.entity=="SYNTHETIC-demo-new-pronation"}.id
        }
        compose.onNodeWithTag("nav-today").performClick()
        compose.onNodeWithTag("space-tab-today").performClick()
        ready("feed reread after actual test head") {!vm.ambitionPathFeedRead.value.loading && testHead in vm.ambitionPathFeedRead.value.headIds}
        val notices=vm.ambitionPathFeedRead.value.scene.notices
        note("new_measurement_notices",notices)
        val proposal=notices.firstOrNull {!it.safetyHold}
        if(proposal!=null) {
            click("path-notice-${proposal.goalId}-open","today-2027")
            ready("real C7 comparison") {has("ambition-revision") && !vm.ambitionRevision.busy.value}
            assertTrue(vm.ambitionRevision.presentation.value!!.causes.isNotEmpty())
            assertEquals(goalsBefore,vm.state.value.goals.toSet())
            note("C7_comparison_sourced",vm.ambitionRevision.presentation.value!!.causes)
            click("ambition-revision-close")
        } else issues += "C7 no review proposal visible after the new exact pronation measurement"
        val pain=Pain("SYNTHETIC-demo-knee","knee","left",4,System.currentTimeMillis(),"SYNTHETIC · active",setOf("no_run"))
        val painHead=repository {
            vm.repo.put("pain",pain.id,Codec.json.encodeToString(pain),pain.at)
            vm.repo.currentKinds(setOf("pain")).single {it.entity==pain.id}.id
        }
        ready("safety hold from canonical pain") {!vm.ambitionPathFeedRead.value.loading && painHead in vm.ambitionPathFeedRead.value.headIds &&
            vm.ambitionPathFeedRead.value.scene.notices.any {it.safetyHold}}
        val safety=vm.ambitionPathFeedRead.value.scene.notices.filter {it.safetyHold}
        assertTrue(safety.all {it.messageFr.isNotBlank()})
        note("canonical_safety_hold",safety)
        safety.forEach {compose.onNodeWithTag("path-notice-${it.goalId}").assertExists()}
        assertEquals(goalsBefore,vm.state.value.goals.toSet())
        compose.onNodeWithTag("space-tab-thread").performClick()
        ready("same actual Fil reread") {has("timeline")}
        assertEquals(safety.map {it.goalId}.toSet(),vm.ambitionPathFeedRead.value.scene.notices.filter {it.safetyHold}.map {it.goalId}.toSet())
        val resolvedHead=repository {
            vm.repo.put("pain",pain.id,Codec.json.encodeToString(pain.copy(status="resolved")),System.currentTimeMillis())
            vm.repo.currentKinds(setOf("pain")).single {it.entity==pain.id}.id
        }
        ready("resolved pain reread without forced resumption") {!vm.ambitionPathFeedRead.value.loading && resolvedHead in vm.ambitionPathFeedRead.value.headIds &&
            vm.ambitionPathFeedRead.value.scene.notices.none {it.safetyHold}}
        assertEquals(goalsBefore,vm.state.value.goals.toSet())
        assertTrue(vm.state.value.activities.none {it.state==ActivityState.PLANNED})
        note("resolution_no_automatic_decision")
        // Never substitute a WIP tool/model mock for the missing production CW044 route.
        assertTrue("DEMO_COMMON_GAPS: ${issues.joinToString("; ")}",issues.isEmpty())
    }
}
