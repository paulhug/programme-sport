package com.programmesport.adaptive

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Lot GLM 4 : l'Assistant ne fige jamais l'écran. Une attente sans le moindre fragment est bornée
 * dans le temps ; au-delà du délai, un repli explicite apparaît dans la bulle — le motif est dit et
 * l'attente est interrompable sur place, pas seulement depuis le composeur. Un fragment déjà reçu
 * n'est jamais recouvert par ce repli : la réponse s'écrit.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="fr-rFR-w411dp-h891dp",application=TestSportApplication::class)
class AssistantStreamingBoundTest {
    @get:Rule val compose=createComposeRule()

    @Test fun silentStreamingFallsBackToAVisibleStopAfterTheBound() {
        var stopped=false
        val autoAdvance=compose.mainClock.autoAdvance
        compose.mainClock.autoAdvance=false
        try {
            compose.setContent { MaterialTheme {
                ChatThread(emptyList(),"Tu en es où ?",true,"",null,false,false,{},{},{ _, _ -> },{},{},{},
                    Modifier.fillMaxSize(),onStop={ stopped=true })
            } }
            compose.mainClock.advanceTimeByFrame()
            // Avant le délai : la bulle attend en silence, sans message ni action de repli.
            compose.onNodeWithTag("assistant-streaming").assertExists()
            compose.onNodeWithTag("assistant-streaming-bound").assertDoesNotExist()
            compose.onNodeWithTag("assistant-streaming-stop").assertDoesNotExist()
            // Au-delà du délai borné : le repli parle et propose l'arrêt réel.
            compose.mainClock.advanceTimeBy(STREAMING_WAIT_BOUND_MS + 1_000)
            compose.mainClock.advanceTimeByFrame()
            compose.onNodeWithTag("assistant-streaming-bound").assertExists()
            compose.onNodeWithTag("assistant-streaming-stop").assertExists().performClick()
            assertTrue(stopped)
        } finally { compose.mainClock.autoAdvance=autoAdvance }
    }

    @Test fun streamedTextIsNeverCoveredByTheWaitFallback() {
        compose.setContent { MaterialTheme {
            ChatThread(emptyList(),"Tu en es où ?",true,"Premier fragment reçu.",null,false,false,{},{},{ _, _ -> },{},{},{},
                Modifier.fillMaxSize(),onStop={})
        } }
        compose.waitForIdle()
        compose.onNodeWithTag("assistant-streaming").assertExists()
        compose.onNodeWithTag("assistant-streaming-bound").assertDoesNotExist()
        // Même bien après le délai : tant que la réponse s'écrit, aucun repli d'attente.
        compose.mainClock.advanceTimeBy(STREAMING_WAIT_BOUND_MS + 5_000)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("assistant-streaming-bound").assertDoesNotExist()
        compose.onNodeWithTag("assistant-streaming-stop").assertDoesNotExist()
    }
}
