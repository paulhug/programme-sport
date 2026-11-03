package com.programmesport.adaptive

import android.database.sqlite.SQLiteCantOpenDatabaseException
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import com.programmesport.Codec
import com.programmesport.Observation
import com.programmesport.Origin
import com.programmesport.Source
import kotlinx.serialization.encodeToString
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Actual AppModel.run; synthetic thrown failures, no business write task or external service. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=TestSportApplication::class)
class AppModelFailurePrivacyTest {
    @get:Rule val compose=createComposeRule()
    private val privateDiagnostic="C:\\private\\SYNTHETIC sport journal\\sports.db https://synthetic.invalid/read?token=PRIVATE-CONTENT"

    @Test fun anIoFailureDoesNotPublishItsPrivateDiagnosticToEitherPublicChannel() =
        failedOperation(IOException(privateDiagnostic))

    @Test fun aSqliteOpenFailureDoesNotPublishItsPrivateDiagnosticToEitherPublicChannel() =
        failedOperation(SQLiteCantOpenDatabaseException(privateDiagnostic))

    @Test fun aSecurityFailureDoesNotPublishItsPrivateDiagnosticToEitherPublicChannel() =
        failedOperation(SecurityException(privateDiagnostic))

    private fun failedOperation(failure:Exception) {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app)
        compose.setContent {Text("SYNTHETIC operation boundary")}
        try {
            val before=compose.repositoryFixture {vm.repo.backup().entries}
            assertNull(vm.actionReceipt.value)
            assertNull(vm.journalUndo.value)
            val errors=mutableListOf<String>()
            val ran=AtomicInteger()
            val busyDuringTask=AtomicBoolean()
            compose.runOnIdle {
                vm.message.value=null
                vm.run(onError={errors+=it}) {
                    ran.incrementAndGet()
                    busyDuringTask.set(vm.busy.value)
                    throw failure
                }
            }
            compose.awaitOrDump("operation failure delivered to both public channels") {!vm.busy.value && errors.isNotEmpty()}
            val after=compose.repositoryFixture {vm.repo.backup().entries}
            assertEquals(1,ran.get())
            assertTrue(busyDuringTask.get())
            assertFalse(vm.busy.value)
            assertEquals(before,after)
            assertNull(vm.actionReceipt.value)
            assertNull(vm.journalUndo.value)
            assertNull(vm.actionDraft.value)
            val shown=requireNotNull(vm.message.value)
            assertEquals(listOf(shown),errors)
            assertTrue(shown.isNotBlank())
            assertTrue(shown.length<=220)
            val channels=listOf(shown,errors.single())
            println("APP_MODEL_FAILURE type="+failure.javaClass.simpleName+
                " channels="+channels.size+" raw_matches="+channels.count {it==privateDiagnostic}+
                " busy="+vm.busy.value+" journal_unchanged="+(before==after)+" receipts_absent=true")
            assertTrue("Synthetic private diagnostics reached message/onError",
                channels.none {it.contains("PRIVATE-CONTENT") || it.contains("sports.db") ||
                    it.contains("https://") || it.contains("C:\\private")})
        } finally {compose.runOnIdle {vm.viewModelScope.cancel()}}
    }

    @Test fun cancellationRemainsCancellationWithoutPublishingAnErrorOrWritingAReceipt() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app)
        compose.setContent {Text("SYNTHETIC cancellation boundary")}
        try {
            val before=compose.repositoryFixture {vm.repo.backup().entries}
            val originalMessage="SYNTHETIC previous public status"
            val cancellation=CancellationException(privateDiagnostic)
            val taskJob=AtomicReference<Job>()
            val completion=AtomicReference<Throwable?>()
            val callbackCount=AtomicInteger()
            val ran=AtomicInteger()
            val busyDuringTask=AtomicBoolean()
            compose.runOnIdle {
                vm.message.value=originalMessage
                vm.run(onError={callbackCount.incrementAndGet()}) {
                    ran.incrementAndGet()
                    busyDuringTask.set(vm.busy.value)
                    taskJob.set(requireNotNull(currentCoroutineContext()[Job]))
                    throw cancellation
                }
            }
            compose.awaitOrDump("cancelled operation has released busy") {
                taskJob.get()?.isCompleted==true && !vm.busy.value
            }
            taskJob.get().invokeOnCompletion {completion.set(it)}
            val after=compose.repositoryFixture {vm.repo.backup().entries}
            assertEquals(1,ran.get())
            assertTrue(busyDuringTask.get())
            assertFalse(vm.busy.value)
            assertTrue(taskJob.get().isCancelled)
            assertSame(cancellation,completion.get())
            assertEquals(0,callbackCount.get())
            assertEquals(originalMessage,vm.message.value)
            assertEquals(before,after)
            assertNull(vm.actionReceipt.value)
            assertNull(vm.journalUndo.value)
            assertNull(vm.actionDraft.value)
            println("APP_MODEL_CANCELLATION cancelled=true same_cause=true callbacks=0 busy=false journal_unchanged=true receipts_absent=true")
        } finally {compose.runOnIdle {vm.viewModelScope.cancel()}}
    }

    @Test fun anIoFailureAfterOneExplicitObservationKeepsItWithoutClaimingTheJournalWasUnchanged() {
        val app=ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm=AppModel(app)
        compose.setContent {Text("SYNTHETIC write then failure boundary")}
        try {
            val before=compose.repositoryFixture {vm.repo.backup().entries}
            val at=1_700_000_000_000L
            val observation=Observation("synthetic-write-before-failure","weight",72.5,"kg",at,"UTC",
                Source(Origin.MANUAL,"SYNTHETIC",at=at))
            val errors=mutableListOf<String>()
            val ran=AtomicInteger()
            val writeCompleted=AtomicBoolean()
            val busyDuringTask=AtomicBoolean()
            compose.runOnIdle {
                vm.message.value=null
                vm.run(onError={errors+=it}) {
                    ran.incrementAndGet()
                    busyDuringTask.set(vm.busy.value)
                    vm.repo.put("observation",observation.id,Codec.json.encodeToString(observation),at)
                    writeCompleted.set(true)
                    throw IOException(privateDiagnostic)
                }
            }
            compose.awaitOrDump("explicit observation committed before the failure") {!vm.busy.value && errors.isNotEmpty()}
            val after=compose.repositoryFixture {vm.repo.backup().entries}
            assertEquals(1,ran.get())
            assertTrue(writeCompleted.get())
            assertTrue(busyDuringTask.get())
            assertFalse(vm.busy.value)
            assertEquals(before.size+1,after.size)
            assertTrue(after.containsAll(before))
            val added=after.filterNot {it in before}.single()
            assertEquals("observation",added.kind)
            assertEquals(observation.id,added.entity)
            assertEquals(observation,Codec.json.decodeFromString<Observation>(added.payload))
            assertNull(vm.actionReceipt.value)
            assertNull(vm.journalUndo.value)
            assertNull(vm.actionDraft.value)
            val shown=requireNotNull(vm.message.value)
            assertEquals(listOf(shown),errors)
            assertEquals("L'op\u00e9ration n'a pas pu \u00eatre termin\u00e9e. Relis l'\u00e9tat actuel avant de r\u00e9essayer.",shown)
            assertFalse(shown.contains("rien n'a \u00e9t\u00e9 modifi\u00e9",ignoreCase=true))
            assertFalse(shown.contains("aucune \u00e9criture",ignoreCase=true))
            assertTrue(listOf(shown,errors.single()).none {
                it.contains("PRIVATE-CONTENT") || it.contains("sports.db") || it.contains("https://") || it.contains("C:\\private")
            })
            println("APP_MODEL_PARTIAL_FAILURE explicit_observations=1 write_retained=true busy=false receipts_absent=true private_channels=0 no_false_unchanged_claim=true")
        } finally {compose.runOnIdle {vm.viewModelScope.cancel()}}
    }

}
