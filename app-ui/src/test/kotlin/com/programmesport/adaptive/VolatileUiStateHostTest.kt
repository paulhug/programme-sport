package com.programmesport.adaptive

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VolatileUiStateHostTest {
    @get:Rule val compose = createComposeRule()

    @Test fun nestedSaveableFieldsNeverRegisterTheirRawValueInTheAndroidParentRegistry() {
        val memory = CentralNavigationMemory().apply { ensureEpoch(1) }
        var androidRegistry: SaveableStateRegistry? = null
        compose.setContent {
            androidRegistry = LocalSaveableStateRegistry.current
            var canonicalId by rememberSaveable { mutableStateOf("synthetic-canonical-id") }
            MaterialTheme {
                Column {
                    OutlinedTextField(canonicalId, { canonicalId = it }, Modifier.testTag("identity"))
                    VolatileUiStateHost(memory.modalUiState) {
                        var privateDraft by rememberSaveable { mutableStateOf("") }
                        OutlinedTextField(privateDraft, { privateDraft = it }, Modifier.testTag("private-draft"))
                    }
                }
            }
        }
        val sentinel = "SYNTHETIC-private-note-73.25-do-not-save"
        compose.onNodeWithTag("private-draft").performTextReplacement(sentinel)
        compose.runOnIdle {
            val saved = requireNotNull(androidRegistry).performSave().toString()
            assertTrue(saved.contains("synthetic-canonical-id"))
            assertFalse(saved.contains(sentinel))
        }
    }

    @Test fun replacementWithTheSameEntityIdentityDiscardsTheMountedOldDraftButAnOrdinaryRecompositionKeepsIt() {
        val memory = CentralNavigationMemory().apply { ensureEpoch(1) }
        var canonical by mutableStateOf("SYNTHETIC original payload")
        var caption by mutableStateOf("first reading")
        compose.setContent { MaterialTheme {
            VolatileUiStateHost(memory.modalUiState) {
                var draft by rememberSaveable { mutableStateOf(canonical) }
                OutlinedTextField(draft, { draft = it }, Modifier.testTag("same-entity-form"), label = { androidx.compose.material3.Text(caption) })
            }
        } }
        compose.onNodeWithTag("same-entity-form").performTextReplacement("SYNTHETIC unsaved old value")
        compose.runOnIdle { caption = "ordinary reading"; memory.ensureEpoch(1) }
        compose.onNodeWithTag("same-entity-form").assertTextContains("SYNTHETIC unsaved old value")
        compose.runOnIdle { canonical = "SYNTHETIC replacement payload"; memory.ensureEpoch(2) }
        compose.onNodeWithTag("same-entity-form").assertTextContains("SYNTHETIC replacement payload")
        compose.onNodeWithText("SYNTHETIC unsaved old value").assertDoesNotExist()
    }
}
