package com.programmesport.adaptive

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import com.programmesport.AssistantPromptBudget
import com.programmesport.ContentPack
import com.programmesport.InferenceBudgets
import com.programmesport.InferenceDiagnosis
import com.programmesport.LocalModelBenchmark
import com.programmesport.LocalModelBenchmarkRun
import com.programmesport.RawInferenceMetrics
import com.programmesport.RawInferencePrompts
import com.programmesport.RawInferenceReport
import kotlinx.coroutines.launch

/**
 * Galaxy recette, point 1: "Cesser de diagnostiquer Gemma par l'intermédiaire de l'Assistant."
 * A prompt goes straight to [LocalAssistantRuntime.rawSmokeTest] — no deterministic parser, no
 * goal extraction, no journal write, no business action — so a real device run tells us whether
 * the model itself is unusable, decoupled from every layer this screen deliberately bypasses.
 *
 * Cycle 0.37 answers what the 0.36 run could not: the process died before the model ever
 * replied, and a death produced no report at all. It now produces a full one, carrying Android's
 * own post-mortem, and the memory profile is a choice — so "this model is too large for this
 * phone" can be told apart from "our budgets make it too large"
 * (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`).
 */
@Composable
fun RawModelSmokeTestScreen(vm: AppModel, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var promptChoice by rememberSaveable { mutableStateOf("greeting") }
    var customPrompt by rememberSaveable { mutableStateOf("") }
    var budgetId by rememberSaveable { mutableStateOf(InferenceBudgets.default.id) }
    // Cycle 0.38 : ce que le test envoie réellement. La 0.37 n'envoyait qu'une invite nue —
    // c'est pourquoi elle réussissait pendant que l'Assistant échouait sur le même appareil.
    var kindId by rememberSaveable { mutableStateOf(RawInferencePrompts.Kind.BARE.id) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<RawInferenceMetrics?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var copied by remember { mutableStateOf(false) }
    // Every run of this session accumulates, so stability is a count rather than an impression
    // and speed is a median rather than the one attempt someone remembers.
    val runs = remember { mutableStateListOf<LocalModelBenchmarkRun>() }

    val promptOptions = linkedMapOf(
        "greeting" to RawInferencePrompts.GREETING,
        "general" to RawInferencePrompts.GENERAL,
        "sport" to RawInferencePrompts.SPORT_REASONING,
        "followup" to RawInferencePrompts.FOLLOW_UP,
        "constrained" to RawInferencePrompts.CONSTRAINED_SESSION,
        "custom" to "Invite personnalisée…",
    )
    val effectivePrompt = if (promptChoice == "custom") customPrompt else promptOptions.getValue(promptChoice)
    val budget = InferenceBudgets.byId(budgetId)
    val kind = RawInferencePrompts.Kind.byId(kindId)
    val systemInstructions = when (kind) {
        RawInferencePrompts.Kind.BARE -> null
        RawInferencePrompts.Kind.CONVERSATION -> ContentPack.assistantConversationInstructions()
        RawInferencePrompts.Kind.EXTRACTION -> ContentPack.assistantInstructions()
    }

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

        Panel("Ce qui est envoyé avec l'invite") {
            Choose(
                "Instructions système",
                kindId,
                RawInferencePrompts.Kind.entries.associate { it.id to it.label },
            ) { kindId = it }
            Empty(kind.explanation)
            val entry = AssistantPromptBudget.tokensFor((systemInstructions?.length ?: 0) + effectivePrompt.length)
            val room = budget.maxNumTokens - budget.maxOutputToken - entry
            Metric("$entry", "jetons", "Entrée estimée")
            Empty(
                if (room < 0)
                    "Cette entrée NE TIENT PAS dans la fenêtre du profil choisi : il manque ${-room} jetons. " +
                        "Le test le dira, et aucun délai ne peut rattraper cela."
                else "Marge restante dans la fenêtre : $room jetons."
            )
        }

        Panel("Profil mémoire") {
            Choose(
                "Budget accordé au modèle",
                budgetId,
                InferenceBudgets.all.associate { it.id to it.title },
            ) { budgetId = it }
            Empty(budget.description)
            Empty(
                "Fenêtre de contexte ${budget.maxNumTokens} jetons · réponse ${budget.maxOutputToken} jetons. " +
                    "Relancer la même invite sous deux profils différents dit si l'échec vient de la taille " +
                    "du modèle ou du budget qu'on lui accorde."
            )
        }

        Panel("Exécution") {
            Empty(
                "Budget de 90 secondes, bien au-delà de la production, pour distinguer un modèle lent " +
                    "d'un modèle réellement bloqué. Ni le garde mémoire ni le garde thermique de " +
                    "l'Assistant ne s'appliquent : ce test observe le modèle, pas notre logique de refus."
            )
            Empty(
                "Pour trancher « le modèle ou le pipeline » : lancer la même invite en « Invite nue » " +
                    "puis en « Prompt d'extraction ». Deux résultats différents désignent la taille de " +
                    "ce qu'on envoie, pas le modèle."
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
                        val metrics = vm.localAssistant
                            .rawSmokeTest(prompt, budget = budget, system = systemInstructions)
                            .copy(promptKind = kind.id)
                        result = metrics
                        runs += LocalModelBenchmarkRun(metrics.modelId, budget.id, prompt, metrics)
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
            val verdict = InferenceDiagnosis.classify(metrics)
            // The verdict leads, and the full measurements follow it: the recette asked for a
            // factual result that decides between "fix the pipeline" and "change model", not
            // another page of numbers to interpret by hand.
            Panel("Verdict") {
                Text("${verdict.suspectLabel} · ${verdict.confidenceLabel}", style = MaterialTheme.typography.titleMedium)
                verdict.evidence.forEach { Empty("• $it") }
                Text(verdict.recommendation)
            }
            Panel("Rapport complet") {
                val report = RawInferenceReport.format(metrics)
                SelectionContainer { Text(report, Modifier.testTag("raw-smoke-report")) }
                Secondary("Copier le résultat") {
                    clipboard.setText(AnnotatedString(report))
                    copied = true
                }
                Secondary("Copier le diagnostic sans les textes") {
                    clipboard.setText(AnnotatedString(RawInferenceReport.formatRedacted(metrics)))
                    copied = true
                }
                if (copied) Empty("Résultat copié. Pour le transmettre, utilisez la copie sans les textes.")
            }
        }

        // Comment obtenir un comparatif, dit à l'endroit où l'on en a besoin. Le tableau
        // agrège par identifiant de modèle : il suffit d'en changer et de relancer la même
        // invite. Sans cette phrase, la marche à suivre n'existe que dans un document.
        if (runs.isNotEmpty() && runs.map { it.modelId }.distinct().size == 1)
            Empty(
                "Pour comparer deux modèles : Assistant → outils → Modèle local, choisir l'autre " +
                    "modèle, revenir ici et relancer la même invite avec le même profil. Le " +
                    "comparatif apparaît dès qu'une seconde série existe."
            )

        if (runs.size > 1) {
            Panel("Comparatif de cette session") {
                val comparison = LocalModelBenchmark.format(
                    LocalModelBenchmark.summarise(runs.toList()),
                    com.programmesport.LocalModels.profiles,
                )
                SelectionContainer { Text(comparison, Modifier.testTag("raw-smoke-comparison")) }
                Secondary("Copier le comparatif") { clipboard.setText(AnnotatedString(comparison)) }
                Empty("Le comparatif contient des extraits de réponse. Ne le transmettez pas.")
                TextButton({ runs.clear() }) { Text("Repartir de zéro") }
            }
        }

        LocalModelComparePanel(vm)
    }
}

/**
 * « Comparer les modèles locaux » : les 20 demandes d'outil de [LocalToolBench] sur le modèle chargé. Les résultats de
 * chaque modèle restent affichés pendant la session : installer un autre modèle, le choisir, relancer, comparer.
 */
@Composable
private fun LocalModelComparePanel(vm: AppModel) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf<Int?>(null) }
    val scores = remember { mutableStateListOf<LocalToolBench.Score>() }
    Panel("Comparer les modèles locaux") {
        Empty("Joue ${LocalToolBench.CASES.size} demandes d'outil sur le modèle chargé et mesure : JSON valide, bon outil, arguments justes, " +
            "jetons par seconde, temps jusqu'au premier jeton et mémoire. Change de modèle puis relance pour comparer.")
        WideButton(running?.let { "Demande ${it + 1}/${LocalToolBench.CASES.size}…" } ?: "Lancer la comparaison", enabled = running == null) {
            scope.launch {
                var json = 0; var tool = 0; var args = 0; val tps = mutableListOf<Double>(); val first = mutableListOf<Long>(); var pss = 0L; var model = ""
                try {
                    for ((i, case) in LocalToolBench.CASES.withIndex()) {
                        running = i
                        val m = runCatching { vm.localAssistant.rawSmokeTest(case.text, timeoutMs = 60_000L, system = LocalToolBench.systemPrompt()) }.getOrNull() ?: continue
                        model = m.modelTitle.ifBlank { m.modelId }
                        val (j, t, a) = LocalToolBench.grade(case, m.rawResponse.orEmpty())
                        if (j) json++; if (t) tool++; if (a) args++
                        m.estimatedTokensPerSecond?.let(tps::add); m.timeToFirstTokenMs?.let(first::add)
                        pss = maxOf(pss, m.processPssPeakKb / 1024)
                    }
                } finally { running = null }
                fun <T : Comparable<T>> median(l: List<T>) = l.sorted().getOrNull(l.size / 2)
                scores += LocalToolBench.Score(model.ifBlank { "modèle local" }, json, tool, args, LocalToolBench.CASES.size, median(tps), median(first), pss)
            }
        }
        scores.forEach { s ->
            Text("${s.modelId} · JSON ${s.validJson * 100 / s.total} % · outil ${s.rightTool * 100 / s.total} % · arguments ${s.rightArgs * 100 / s.total} % · " +
                (s.medianTokensPerSecond?.let { "%.1f jetons/s".format(it) } ?: "débit inconnu") + " · " +
                (s.medianFirstTokenMs?.let { "1er jeton $it ms" } ?: "1er jeton inconnu") + " · mémoire ${s.peakPssMb} Mo",
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("local-compare-row"))
        }
    }
}
