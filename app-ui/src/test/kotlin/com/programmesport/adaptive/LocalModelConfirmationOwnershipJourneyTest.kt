package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.programmesport.AssistantGateway
import com.programmesport.LocalModels
import com.programmesport.LocalModelCard
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR-w411dp-h891dp", application = TestSportApplication::class)
class LocalModelConfirmationOwnershipJourneyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun aQueuedConfirmationCannotActivateAReplacementFileWhoseDigestWasNotReviewed() {
        val app = ApplicationProvider.getApplicationContext<TestSportApplication>()
        val vm = AppModel(app)
        val models = ViewModelStore().apply { put("SYNTHETIC-model-owner", vm) }
        val runtime = vm.localAssistant
        val firstModel = LocalModels.GEMMA_E2B
        val candidate = LocalModels.QWEN3_0_6B
        val firstBytes = "SYNTHETIC first model payload".toByteArray()
        val secondBytes = "SYNTHETIC replacement model payload".toByteArray()
        val firstDigest = AssistantGateway.digest(firstBytes)
        val secondDigest = AssistantGateway.digest(secondBytes)
        fun pending(model: LocalModelCard, bytes: ByteArray) {
            val digest = AssistantGateway.digest(bytes)
            File(assistantModelDirectory(app), "$digest.litertlm").writeBytes(bytes)
            assistantPendingFile(app, model).writeText("$digest:${bytes.size}")
        }
        val confirmText = "L'empreinte correspond : activer ce modèle"
        try {
            compose.runOnIdle {
                pending(firstModel, firstBytes)
                pending(candidate, secondBytes)
                runtime.select(firstModel)
            }
            compose.setContent { MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    ModelManagerCard(vm, false, false, {}, {})
                }
            } }
            compose.onNodeWithTag("model-pending-digest").assertTextEquals(firstDigest)
            compose.onNodeWithText(confirmText).performScrollTo()
            val oldConfirmation = requireNotNull(compose.onNodeWithText(confirmText)
                .fetchSemanticsNode().config[SemanticsActions.OnClick].action)
            compose.mainClock.autoAdvance = false
            compose.runOnIdle {
                runtime.select(candidate)
                oldConfirmation()
            }
            compose.waitUntil(10_000) {
                pumpDueMainTask()
                vm.message.value != null
            }
            compose.runOnIdle {
                assertFalse("The earlier digest must not authorize the replacement file", runtime.installed())
                assertEquals(candidate.id, runtime.card.id)
                assertFalse(assistantReceiptFile(app, firstModel).exists())
                assertFalse(assistantReceiptFile(app, candidate).exists())
                assertEquals(secondDigest, runtime.pendingDigest.value)
            }
            compose.mainClock.autoAdvance = true
            compose.onNodeWithTag("model-pending-digest").assertTextEquals(secondDigest)
            compose.onNodeWithText(confirmText).performScrollTo().performClick()
            compose.waitUntil(10_000) { pumpDueMainTask(); runtime.installed() }
            compose.runOnIdle {
                assertEquals(secondDigest, assistantExpectedDigest(app, candidate))
                assertTrue(assistantReceiptCurrent(app, candidate))
            }
        } finally {
            compose.mainClock.autoAdvance = true
            compose.runOnIdle { models.clear() }
        }
    }
}
