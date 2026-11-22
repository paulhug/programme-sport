package com.programmesport.adaptive

import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.AssistantTurn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Uses AppModel's actual preferences and repository lease. No credential or provider request. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class CloudAccessRevocationTest {
    private fun revokeThroughAppModel(revoke: (CloudAssistantPreferences) -> Unit) = runBlocking {
        val vm = AppModel(ApplicationProvider.getApplicationContext<TestSportApplication>())
        val owner = ViewModelStore().apply { put("synthetic-cloud-owner", vm) }
        try {
            vm.cloudPreferences.enabled = true
            vm.cloudPreferences.healthConsent = true
            val conversation = vm.assistantConversation.value
            val lease = vm.repo.beginAssistantCommit(conversation)
            val job = Job()
            // Hold a synthetic pending transport at the owner boundary; the following
            // preference change and commit attempt execute the real application paths.
            AppModel::class.java.getDeclaredField("assistantLease").apply { isAccessible = true }.set(vm, lease)
            AppModel::class.java.getDeclaredField("assistantJob").apply { isAccessible = true }.set(vm, job)
            vm.assistantPending.value = "SYNTHETIC pending request"
            vm.assistantStreamed.value = "SYNTHETIC private response"

            revoke(vm.cloudPreferences)

            assertTrue("Revocation must cancel the existing request synchronously", job.isCancelled)
            assertNull(vm.assistantPending.value)
            assertEquals("", vm.assistantStreamed.value)
            assertFalse("A response prepared under the old consent cannot commit", vm.repo.assistantCommitCurrent(lease))
            try {
                vm.repo.commitAssistantTurn(lease, AssistantTurn("SYNTHETIC-late", conversation, 1,
                    "SYNTHETIC question", "SYNTHETIC late response", "synthetic"))
                fail("The old response must be refused by the canonical repository")
            } catch (_: CancellationException) { }
            assertTrue(vm.repo.conversation(conversation).none { it.id == "SYNTHETIC-late" })
        } finally { owner.clear() }
    }

    @Test fun switchingOffCloudInvalidatesThePendingConversationBeforeReturning() =
        revokeThroughAppModel { it.enabled = false }

    @Test fun revokingOnlineHealthInvalidatesThePendingConversationBeforeReturning() =
        revokeThroughAppModel { it.healthConsent = false }

    @Test fun pausingOneProviderInvalidatesThePendingTurnWithoutPausingTheOther() =
        revokeThroughAppModel {
            it.setPaused("mistral", true)
            assertFalse(it.paused("anthropic"))
        }

    @Test fun grantsAndRepeatedRefusalsDoNotTriggerAnotherRevocation() {
        val context = ApplicationProvider.getApplicationContext<TestSportApplication>()
        context.getSharedPreferences("assistant-cloud", 0).edit().clear().commit()
        var revocations = 0
        val prefs = CloudAssistantPreferences(context, onAccessRevoked = { revocations++ })
        prefs.enabled = false
        prefs.healthConsent = false
        prefs.enabled = true
        prefs.healthConsent = true
        prefs.enabled = true
        prefs.healthConsent = true
        assertEquals(0, revocations)
        prefs.healthConsent = false
        prefs.healthConsent = false
        assertEquals(1, revocations)
        prefs.enabled = false
        prefs.enabled = false
        assertEquals(2, revocations)
        prefs.setPaused("mistral", true)
        prefs.setPaused("mistral", true)
        assertEquals(3, revocations)
        prefs.setPaused("mistral", false)
        assertEquals(3, revocations)
    }
}
