package com.programmesport.adaptive

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.programmesport.CloudBudgetLedger
import com.programmesport.LocalChatBackend
import com.programmesport.ChatConversation
import com.programmesport.AnthropicProtocol
import java.io.File
import java.nio.file.Files
import javax.crypto.KeyGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

/** The actual encrypted adapter: a charge is accepted only if a fresh reader sees it.
 * Software fixture AES only; no provider, network, real credential or hardware Keystore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34,36],application=TestSportApplication::class)
class D29CloudBudgetCommitTest {
    private fun fixture(body: (CloudBudgetLedger, () -> CloudBudgetLedger, File) -> Unit) {
        val dir=Files.createTempDirectory("SYNTHETIC-d29-budget").toFile()
        val context=object:ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun getNoBackupFilesDir()=dir
        }
        val key=KeyGenerator.getInstance("AES").apply {init(256)}.generateKey()
        fun reopen()=CloudBudgetLedger(EncryptedCloudBudgetStore(context) {key})
        try {body(reopen(),::reopen,dir.resolve("assistant-cloud-budget-v1"))}
        finally {assertTrue("Only the synthetic fixture is removed",dir.deleteRecursively())}
    }

    @Test fun aReturnedReservationIsReadableOrTheUnconfirmedWriteIsRefused() = fixture { ledger,reopen,file ->
        ledger.setCeiling(10_000)
        val before=ledger.snapshot();val ciphertext=file.readBytes()
        val attempt=runCatching {ledger.reserve(10_000)}
        if(attempt.isSuccess) {
            val id=attempt.getOrThrow()
            val restored=reopen().snapshot()
            assertEquals(10_000L,restored.ceilingMicros)
            assertEquals(0L,restored.spentMicros)
            assertEquals(setOf(id),restored.reservations.keys)
            assertEquals(10_000L,restored.reservations.getValue(id).maximumMicros)
            assertFalse(ciphertext.contentEquals(file.readBytes()))
            println("D29_BUDGET_ACK stage=reservation outcome=confirmed_by_fresh_reader")
        } else {
            assertTrue(attempt.exceptionOrNull() is IllegalStateException)
            assertTrue("Actual AtomicFile replacement failure must be witnessed",
                ShadowLog.getLogsForTag("AtomicFile").any {it.msg.contains("Failed to rename")})
            assertEquals(before,reopen().snapshot())
            assertArrayEquals(ciphertext,file.readBytes())
            println("D29_BUDGET_ACK stage=reservation outcome=refused_prior_ciphertext_preserved")
        }
    }

    @Test fun aReturnedCeilingChangeIsReadableOrTheUnconfirmedWriteIsRefused() = fixture { ledger,reopen,file ->
        ledger.setCeiling(0)
        val before=ledger.snapshot();val ciphertext=file.readBytes()
        val attempt=runCatching {ledger.setCeiling(10_000)}
        if(attempt.isSuccess) {
            assertEquals(10_000L,reopen().snapshot().ceilingMicros)
            assertFalse(ciphertext.contentEquals(file.readBytes()))
            println("D29_BUDGET_ACK stage=ceiling outcome=confirmed_by_fresh_reader")
        } else {
            assertTrue(attempt.exceptionOrNull() is IllegalStateException)
            assertTrue("Actual AtomicFile replacement failure must be witnessed",
                ShadowLog.getLogsForTag("AtomicFile").any {it.msg.contains("Failed to rename")})
            assertEquals(before,reopen().snapshot())
            assertArrayEquals(ciphertext,file.readBytes())
            println("D29_BUDGET_ACK stage=ceiling outcome=refused_prior_ciphertext_preserved")
        }
    }
    @Test fun anUnconfirmedBudgetNeverReachesEitherProviderConnection() {
        for(provider in listOf("mistral","anthropic")) fixture { ledger,_,file ->
            ShadowLog.clear()
            ledger.setCeiling(50_000_000)
            val ciphertext=file.readBytes()
            var connections=0
            val backend:LocalChatBackend=if(provider=="mistral")
                MistralChatBackend({"SYNTHETIC_NOT_A_REAL_PROVIDER_KEY"},ledger,connect={
                    connections++;error("SYNTHETIC transport boundary, no connection opened")
                })
            else AnthropicChatBackend({"SYNTHETIC_NOT_A_REAL_PROVIDER_KEY"},ledger,modelId=AnthropicProtocol.SONNET,connect={
                connections++;error("SYNTHETIC transport boundary, no connection opened")
            })
            val attempted=runCatching {runBlocking {
                backend.chat(ChatConversation("SYNTHETIC-d29","SYNTHETIC fixture",emptyList(),0),"SYNTHETIC request",{})
            }}
            assertTrue("Only a fixture transport boundary or budget refusal is expected",attempted.isFailure)
            val renameFailed=ShadowLog.getLogsForTag("AtomicFile").any {it.msg.contains("Failed to rename")}
            if(renameFailed) {
                assertEquals("Unconfirmed persisted reservation must prevent provider transport",0,connections)
                assertArrayEquals(ciphertext,file.readBytes())
                println("D29_BUDGET_ACK stage=$provider outcome=unconfirmed_reservation_no_transport")
            } else {
                assertEquals("Confirmed synthetic reservation may reach only the injected boundary",1,connections)
            }
        }
    }

}
