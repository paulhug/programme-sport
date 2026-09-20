package com.programmesport.adaptive

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import com.programmesport.RawInferenceMetrics
import com.programmesport.RawInferencePrompts
import com.programmesport.RawInferenceReport
import kotlinx.coroutines.launch

/**
 * Galaxy recette, point 1: "Cesser de diagnostiquer Gemma par l'intermédiaire de l'Assistant."
 * A prompt goes straight to [LocalAssistantRuntime.rawSmokeTest] — no deterministic parser, no
 * goal extraction, no journal write, no business action — so a real device run tells us whether
 * the model itself is unusable, decoupled from every layer this screen deliberately bypasses.
 */
@Composable
fun RawModelSmokeTestScreen(vm: AppModel, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var promptChoice by rememberSaveable { mutableStateOf("greeting") }
    var customPrompt by rememberSaveable { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<RawInferenceMetrics?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }

    val promptOptions = linkedMapOf(
        "greeting" to RawInferencePrompts.GREETING,
        "general" to RawInferencePrompts.GENERAL,
        "sport" to RawInferencePrompts.SPORT_REASONING,
        "custom" to "Invite personnalisée…",
    )
    val effectivePrompt = if (promptChoice == "custom") customPrompt else promptOptions.getValue(promptChoice)

    Page(
        "Test brut du modèle",
        "Invite brute → moteur local → sortie brute. Aucun parseur déterministe, aucune extraction d'objectif, aucun journal, aucune action métier : ce test isole le modèle du reste de l'application.",
    ) {
        Secondary("Retour", dismiss)

        Panel("Invite") {
            Choose("Invite à envoyer", promptChoice, promptOptions) { promptChoice = it }
            if (promptChoice == "custom") {
                Field("Invite personnalisée", customPrompt, { customPrompt = it }, singleLine = false)
            } else {
                Empty(promptOptions.getValue(promptChoice))
            }
        }

        Panel("Exécution") {
            Empty(
                "Budget de 90 secondes (bien au-delà des 28 s de production) pour distinguer un " +
                    "modèle lent d'un modèle réellement bloqué. Le moteur peut être appelé même si " +
                    "la mémoire ou la température seraient normalement refusées par l'Assistant : " +
                    "ce test observe le modèle, pas notre logique de refus."
            )
            WideButton(
                if (running) "Test en cours…" else "Lancer le test",
                enabled = !running && effectivePrompt.isNotBlank(),
            ) {
                val prompt = effectivePrompt
                running = true
                result = null
                failure = null
                copied = false
                scope.launch {
                    try {
                        result = vm.localAssistant.rawSmokeTest(prompt)
                    } catch (t: Throwable) {
                        failure = t.message ?: t.javaClass.simpleName
                    } finally {
                        running = false
                    }
                }
            }
        }

        failure?.let {
            Panel("Communication impossible avec le moteur") {
                Text("Le processus d'inférence local n'a pas répondu : $it")
            }
        }

        result?.let { metrics ->
            Panel("Résultat") {
                val report = RawInferenceReport.format(metrics)
                SelectionContainer { Text(report, Modifier.testTag("raw-smoke-report")) }
                Secondary("Copier le résultat") {
                    clipboard.setText(AnnotatedString(report))
                    copied = true
                }
                if (copied) Empty("Résultat copié.")
            }
        }
    }
}
