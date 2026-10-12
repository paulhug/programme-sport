package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Post-mortem of one death of the isolated `:inference` process, as reported by Android itself
 * through `ActivityManager.getHistoricalProcessExitReasons`.
 *
 * Until this cycle, every death of that process surfaced as the same `ENGINE_PROCESS_LOST`,
 * whatever had actually happened — which is why three cycles could not tell "killed by the
 * low-memory killer" apart from "crashed natively" (`docs/DIAGNOSTIC-RUNTIME-IA-0.37.md`,
 * défaut D). The reason is the system's own verdict, not our interpretation of a symptom.
 */
@Serializable
data class InferenceProcessExit(
    val timestamp: Long,
    /** Numeric `ApplicationExitInfo.REASON_*`, kept raw so a future Android value is not lost. */
    val reason: Int,
    val reasonLabel: String,
    /** Exit status or signal number, depending on `reason` (e.g. 9 for SIGKILL). */
    val status: Int = 0,
    val importanceLabel: String = "inconnu",
    val pssKb: Long = 0,
    val rssKb: Long = 0,
    val description: String = "",
) {
    /** `REASON_LOW_MEMORY`, or a SIGKILL, which is how the low-memory killer actually reaps. */
    val killedForMemory: Boolean
        get() = reason == REASON_LOW_MEMORY ||
            reason == REASON_EXCESSIVE_RESOURCE_USAGE ||
            (reason == REASON_SIGNALED && status == SIGKILL)

    val crashedNatively: Boolean
        get() = reason == REASON_CRASH_NATIVE

    companion object {
        // Values of android.app.ApplicationExitInfo, mirrored here so engine-core stays a pure
        // Kotlin module: the Android class cannot be referenced from a JVM-only module, and the
        // classification below is exactly the part worth unit-testing without a device.
        const val REASON_UNKNOWN = 0
        const val REASON_EXIT_SELF = 1
        const val REASON_SIGNALED = 2
        const val REASON_LOW_MEMORY = 3
        const val REASON_CRASH = 4
        const val REASON_CRASH_NATIVE = 5
        const val REASON_ANR = 6
        const val REASON_INITIALIZATION_FAILURE = 7
        const val REASON_PERMISSION_CHANGE = 8
        const val REASON_EXCESSIVE_RESOURCE_USAGE = 9
        const val REASON_USER_REQUESTED = 10
        const val REASON_USER_STOPPED = 11
        const val REASON_DEPENDENCY_DIED = 12
        const val REASON_OTHER = 13
        const val REASON_FREEZER = 14
        const val SIGKILL = 9

        fun label(reason: Int): String = when (reason) {
            REASON_EXIT_SELF -> "arrêt normal du processus"
            REASON_SIGNALED -> "terminé par un signal du système"
            REASON_LOW_MEMORY -> "tué par le système, mémoire insuffisante"
            REASON_CRASH -> "plante Java/Kotlin non rattrapé"
            REASON_CRASH_NATIVE -> "plante natif (code C/C++)"
            REASON_ANR -> "application ne répond plus (ANR)"
            REASON_INITIALIZATION_FAILURE -> "échec d'initialisation du processus"
            REASON_PERMISSION_CHANGE -> "changement de permission"
            REASON_EXCESSIVE_RESOURCE_USAGE -> "consommation de ressources jugée excessive"
            REASON_USER_REQUESTED -> "arrêt demandé par l'utilisateur"
            REASON_USER_STOPPED -> "application arrêtée par l'utilisateur"
            REASON_DEPENDENCY_DIED -> "un processus dont il dépendait est mort"
            REASON_OTHER -> "autre motif signalé par le système"
            REASON_FREEZER -> "processus gelé par le système"
            else -> "motif inconnu ($reason)"
        }
    }
}

/**
 * The hypotheses the Galaxy recette asked to be told apart, in its own words. Deliberately a
 * closed list: the point of the smoke test is to *choose* between these, not to produce another
 * message that could mean several of them at once.
 */
enum class InferenceSuspect(val label: String) {
    MODEL_FILE_PROBLEM("Fichier ou format de modèle en cause"),
    PROCESS_KILLED_BY_SYSTEM("Processus tué par Android"),
    MODEL_TOO_LARGE("Modèle trop gros pour cet appareil"),
    NATIVE_CRASH("Plante natif du runtime"),
    NATIVE_MEMORY_EXHAUSTION("Mémoire native épuisée"),
    HARDWARE_BACKEND("Incompatibilité matérielle ou de backend"),
    RUNTIME_CONFIGURATION("Configuration du runtime en cause"),
    PROMPT_EXCEEDS_WINDOW("Entrée plus grande que la fenêtre de contexte"),
    IPC_OR_LIFECYCLE("Bug IPC, service ou cycle de vie"),
    GENUINELY_SLOW("Inférence réellement lente, mais fonctionnelle"),
    MODEL_HEALTHY("Modèle fonctionnel sur cet appareil"),
}

enum class DiagnosisConfidence(val label: String) {
    /** The system itself named the cause (an exit reason, an explicit error class). */
    ESTABLISHED("établi"),

    /** Consistent with the measurements, but inferred rather than reported. */
    LIKELY("probable"),

    /** Not enough evidence: the report says so instead of guessing. */
    INSUFFICIENT("insuffisant"),
}

@Serializable
data class InferenceVerdict(
    val suspectName: String,
    val suspectLabel: String,
    val confidenceLabel: String,
    val evidence: List<String>,
    val recommendation: String,
) {
    val suspect: InferenceSuspect? get() = InferenceSuspect.entries.firstOrNull { it.name == suspectName }
}

/**
 * Turns the measurements of one smoke-test run into a verdict, as a pure function so the rule
 * that decides "stop investing in this model" is unit-tested with realistic figures rather than
 * being re-argued from a screenshot. The report shown on the device is this verdict — what the
 * recette reads back is what was measured, not a paraphrase.
 *
 * Order matters: the most decisive evidence wins. A reason reported by Android beats anything
 * inferred from a duration, and a corrupt model file beats every performance consideration
 * because nothing measured after it means anything.
 */
object InferenceDiagnosis {

    /** Below this, a model that answers is still unusable conversationally in practice. */
    const val USABLE_TOKENS_PER_SECOND = 1.5

    /** A process whose PSS at death exceeded this share of device RAM was not merely unlucky. */
    private const val OVERSIZED_SHARE_OF_TOTAL_RAM = 0.45

    private val BACKEND_HINTS = listOf(
        "backend", "delegate", "gpu", "nnapi", "xnnpack", "opencl", "vulkan", "neon", "cpu feature",
    )

    fun classify(m: RawInferenceMetrics): InferenceVerdict {
        val evidence = mutableListOf<String>()
        val exit = m.processExits.maxByOrNull { it.timestamp }

        // 0. L'entrée tient-elle seulement dans la fenêtre ? Verdict ajouté au cycle 0.38,
        // parce que c'était la cause réelle et qu'aucune mesure ne la nommait : le test brut
        // envoyait une dizaine de jetons et réussissait, l'Assistant en envoyait plus de deux
        // mille dans une fenêtre de 1536 et échouait, et les deux rapports se ressemblaient.
        // Placé avant tout le reste : quand l'entrée ne tient pas, rien de ce qui suit ne
        // décrit le modèle.
        if (m.contextWindowTokens > 0) {
            val entryTokens = AssistantPromptBudget.tokensFor(m.systemCharacters + m.promptCharacters)
            val room = m.contextWindowTokens - m.outputBudgetTokens - entryTokens
            if (room < 0) {
                evidence += "Entrée estimée à $entryTokens jetons " +
                    "(${m.systemCharacters} caractères d'instructions + ${m.promptCharacters} d'invite)."
                evidence += "Fenêtre du profil : ${m.contextWindowTokens} jetons, dont " +
                    "${m.outputBudgetTokens} réservés à la réponse."
                evidence += "Il manque ${-room} jetons."
                return verdict(
                    InferenceSuspect.PROMPT_EXCEEDS_WINDOW, DiagnosisConfidence.ESTABLISHED, evidence,
                    "Ce n'est pas le modèle : ce qu'on lui envoie ne tient pas dans la fenêtre qu'on lui " +
                        "accorde, et aucun délai ne peut rattraper cela. Choisir un profil plus large, " +
                        "ou raccourcir les instructions envoyées.",
                )
            }
        }

        // 1. A bad model file invalidates everything measured afterwards.
        if (m.terminationReason == "MODEL_NOT_INSTALLED" || m.terminationReason == "MODEL_FILE_ALTERED") {
            evidence += "Terminaison : ${m.terminationReason}."
            return verdict(
                InferenceSuspect.MODEL_FILE_PROBLEM, DiagnosisConfidence.ESTABLISHED, evidence,
                "Réinstaller le modèle avant toute autre mesure : aucun chiffre relevé ici ne décrit le runtime.",
            )
        }
        if (m.modelFormatRecognised == false) {
            evidence += "En-tête du fichier modèle non reconnu (${m.modelFormatMagic ?: "illisible"})."
            return verdict(
                InferenceSuspect.MODEL_FILE_PROBLEM, DiagnosisConfidence.ESTABLISHED, evidence,
                "Le fichier ne présente pas la signature attendue d'un modèle .litertlm : le réinstaller.",
            )
        }

        // 2. Android's own verdict on a dead process beats anything we could infer.
        if (exit != null && m.processDied) {
            evidence += "Android signale la mort du processus d'inférence : ${exit.reasonLabel}."
            if (exit.description.isNotBlank()) evidence += "Description système : ${exit.description}."
            if (exit.pssKb > 0) evidence += "PSS au moment de la mort : ${exit.pssKb / 1000} Mo."
            if (exit.rssKb > 0) evidence += "RSS au moment de la mort : ${exit.rssKb / 1000} Mo."
            evidence += "Importance du processus au moment de la mort : ${exit.importanceLabel}."

            val oversized = m.systemTotalRamBytes > 0 && exit.rssKb * 1000.0 >
                m.systemTotalRamBytes * OVERSIZED_SHARE_OF_TOTAL_RAM
            return when {
                exit.crashedNatively -> verdict(
                    InferenceSuspect.NATIVE_CRASH, DiagnosisConfidence.ESTABLISHED, evidence,
                    "Le runtime natif plante avant de répondre : ce n'est pas un problème de mémoire disponible. " +
                        "Relever la trace native (journaux ci-dessous) avant d'envisager un autre modèle.",
                )
                exit.killedForMemory && oversized -> verdict(
                    InferenceSuspect.MODEL_TOO_LARGE, DiagnosisConfidence.ESTABLISHED, evidence,
                    "Le processus occupait plus de ${(OVERSIZED_SHARE_OF_TOTAL_RAM * 100).toInt()} % de la RAM " +
                        "de l'appareil quand le système l'a tué : ce modèle n'est pas dimensionné pour ce téléphone. " +
                        "Tester un profil mémoire plus prudent, puis un modèle plus léger.",
                )
                exit.killedForMemory -> verdict(
                    InferenceSuspect.PROCESS_KILLED_BY_SYSTEM, DiagnosisConfidence.ESTABLISHED, evidence,
                    "Le système a réclamé la mémoire du processus d'inférence sans que celui-ci soit " +
                        "démesuré : relever la priorité du processus lié et réessayer avant de mettre le modèle en cause.",
                )
                exit.reason == InferenceProcessExit.REASON_ANR -> verdict(
                    InferenceSuspect.IPC_OR_LIFECYCLE, DiagnosisConfidence.ESTABLISHED, evidence,
                    "Le processus a cessé de répondre : le travail natif bloque un thread qui doit rester libre.",
                )
                else -> verdict(
                    InferenceSuspect.IPC_OR_LIFECYCLE, DiagnosisConfidence.LIKELY, evidence,
                    "Mort du processus sans motif mémoire ni plante natif : examiner le service et sa liaison.",
                )
            }
        }

        if (m.processDied) {
            evidence += "Le processus d'inférence est mort, mais le système n'a fourni aucun motif exploitable."
            return verdict(
                InferenceSuspect.IPC_OR_LIFECYCLE, DiagnosisConfidence.INSUFFICIENT, evidence,
                "Relancer le test : le motif d'arrêt n'est parfois publié par Android qu'au bout de quelques secondes.",
            )
        }

        // 3. An error the runtime itself reported.
        if (m.terminationReason == "ERROR") {
            val text = "${m.errorClass.orEmpty()} ${m.errorMessage.orEmpty()}".lowercase()
            evidence += "Erreur remontée par le runtime : ${m.errorClass ?: "classe inconnue"} — ${m.errorMessage ?: "sans message"}."
            return when {
                "outofmemory" in text || "bad_alloc" in text || "cannot allocate" in text -> verdict(
                    InferenceSuspect.NATIVE_MEMORY_EXHAUSTION, DiagnosisConfidence.ESTABLISHED, evidence,
                    "L'allocation a échoué dans le processus d'inférence lui-même : réduire le budget de jetons, " +
                        "puis, si l'échec persiste, changer de modèle.",
                )
                BACKEND_HINTS.any { it in text } -> verdict(
                    InferenceSuspect.HARDWARE_BACKEND, DiagnosisConfidence.LIKELY, evidence,
                    "Le message met en cause le backend d'exécution : essayer un autre backend avant de changer de modèle.",
                )
                else -> verdict(
                    InferenceSuspect.RUNTIME_CONFIGURATION, DiagnosisConfidence.LIKELY, evidence,
                    "Échec du runtime sans motif mémoire ni backend identifié : vérifier la configuration du moteur.",
                )
            }
        }

        // 4. A timeout: what it means depends on where the budget went.
        if (m.terminationReason == "TIMEOUT") {
            evidence += "Aucune réponse dans le budget de ${m.timeoutBudgetMs} ms."
            evidence += "Chargement : ${m.loadDurationMs} ms · génération : ${m.generationDurationMs} ms."
            val loadDominates = m.loadDurationMs > m.timeoutBudgetMs / 2
            return when {
                loadDominates && m.modelCacheHit == false -> verdict(
                    InferenceSuspect.RUNTIME_CONFIGURATION, DiagnosisConfidence.LIKELY, evidence,
                    "Le chargement a consommé l'essentiel du budget sans cache de graphe disponible : " +
                        "mesurer un second essai à chaud avant de conclure sur le modèle.",
                )
                loadDominates -> verdict(
                    InferenceSuspect.MODEL_TOO_LARGE, DiagnosisConfidence.LIKELY, evidence,
                    "Le modèle ne parvient pas à se charger dans le budget, cache présent : ce format est trop lourd ici.",
                )
                else -> verdict(
                    InferenceSuspect.GENUINELY_SLOW, DiagnosisConfidence.LIKELY, evidence,
                    "Le modèle est chargé et génère, mais trop lentement pour ce budget : mesurer à chaud avec un budget plus large.",
                )
            }
        }

        // 5. It answered. The only remaining question is whether that is usable.
        if (m.terminationReason == "COMPLETED") {
            evidence += "Réponse obtenue en ${m.totalDurationMs} ms (${m.responseCharacters} caractères)."
            m.timeToFirstTokenMs?.let { evidence += "Temps jusqu'au premier jeton : $it ms." }
            val rate = m.estimatedTokensPerSecond
            if (rate != null) evidence += "Débit estimé : %.1f jetons/s.".format(rate)
            return if (m.responseCharacters == 0) verdict(
                InferenceSuspect.RUNTIME_CONFIGURATION, DiagnosisConfidence.LIKELY, evidence,
                "Le runtime a rendu la main sans produire un seul caractère : vérifier le budget de sortie et le gabarit d'invite.",
            ) else if (rate != null && rate < USABLE_TOKENS_PER_SECOND) verdict(
                InferenceSuspect.GENUINELY_SLOW, DiagnosisConfidence.ESTABLISHED, evidence,
                "Le modèle répond correctement mais trop lentement pour une conversation : " +
                    "comparer un modèle plus léger sur les mêmes invites avant de garder celui-ci.",
            ) else verdict(
                InferenceSuspect.MODEL_HEALTHY, DiagnosisConfidence.ESTABLISHED, evidence,
                "Le modèle fonctionne sur cet appareil : ce qui empêche l'Assistant de répondre est en aval, dans le pipeline.",
            )
        }

        evidence += "Terminaison non interprétable : ${m.terminationReason}."
        return verdict(
            InferenceSuspect.IPC_OR_LIFECYCLE, DiagnosisConfidence.INSUFFICIENT, evidence,
            "Relancer le test et joindre le rapport complet.",
        )
    }

    private fun verdict(
        suspect: InferenceSuspect,
        confidence: DiagnosisConfidence,
        evidence: List<String>,
        recommendation: String,
    ) = InferenceVerdict(suspect.name, suspect.label, confidence.label, evidence.toList(), recommendation)
}
