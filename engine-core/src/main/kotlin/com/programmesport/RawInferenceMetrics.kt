package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Result of a smoke test that talks to the local model directly: raw prompt in, raw model
 * output out, nothing else. No deterministic parser, no goal extraction, no journal write, no
 * business action — see [RawInferenceReport]. Exists to answer one factual question the Galaxy
 * recette could not answer through the Assistant alone: is the model itself unusable, or is our
 * own Assistant/service/lifecycle pipeline what prevents it from responding?
 *
 * `terminationReason` is one of "COMPLETED", "TIMEOUT", "ERROR", "MODEL_NOT_INSTALLED" or
 * "MODEL_FILE_ALTERED" — a plain string rather than [AssistantFallbackReason] on purpose: that
 * enum names *product-level* fallback decisions, several of which (memory/thermal refusal) this
 * smoke test deliberately does not apply, so reusing it here would misrepresent what happened.
 */
@Serializable
data class RawInferenceMetrics(
    val prompt: String,
    val modelId: String,
    val modelTitle: String,
    val engineWasAlreadyWarm: Boolean,
    val loadDurationMs: Long,
    val generationDurationMs: Long,
    val totalDurationMs: Long,
    val timeoutBudgetMs: Long,
    val timedOut: Boolean,
    val terminationReason: String,
    val errorClass: String? = null,
    val errorMessage: String? = null,
    val rawResponse: String? = null,
    val responseCharacters: Int = 0,
    val estimatedTokens: Int = 0,
    val estimatedTokensPerSecond: Double? = null,
    val nativeBenchmarkReport: String? = null,
    val thermalStatusAtStart: String = "inconnu",
    val systemAvailableRamBeforeBytes: Long = 0,
    val systemAvailableRamAfterBytes: Long = 0,
    val processPssBeforeKb: Long = 0,
    val processPssAfterKb: Long = 0,
    val processPssPeakKb: Long = 0,

    // --- Cycle 0.37 : instrumentation bas niveau demandée par la recette 0.36 ---
    // Tous ces champs ont une valeur par défaut : un rapport produit par une version
    // antérieure se relit sans migration (Codec.json, ignoreUnknownKeys = false).

    /** PID du processus `:inference` observé pendant ce test. */
    val inferencePid: Int = 0,
    /** Vrai si le processus a dû être créé pour ce test (démarrage à froid complet). */
    val inferenceProcessStarted: Boolean = false,
    /** Le processus est mort pendant le test : ni un délai, ni une erreur du modèle. */
    val processDied: Boolean = false,
    /** Autopsies rendues par Android pour ce processus, la plus récente d'abord. */
    val processExits: List<InferenceProcessExit> = emptyList(),

    val modelPath: String? = null,
    val modelSizeBytes: Long = 0,
    /** Premiers octets du fichier en hexadécimal : dit si c'est bien un .litertlm. */
    val modelFormatMagic: String? = null,
    /** `null` quand le contrôle n'a pas pu être fait, pas quand il a échoué. */
    val modelFormatRecognised: Boolean? = null,
    /** Un cache de graphe était présent avant ce chargement. */
    val modelCacheHit: Boolean? = null,
    val modelCacheBytes: Long = 0,

    /** Mesurable seulement si le runtime expose la génération jeton par jeton. */
    val timeToFirstTokenMs: Long? = null,

    val engineConfigSummary: String? = null,
    val nativeHeapAllocatedBytes: Long = 0,
    val javaHeapUsedBytes: Long = 0,
    val javaHeapMaxBytes: Long = 0,
    val nativePssKb: Long = 0,
    val dalvikPssKb: Long = 0,
    /** Empreinte résidente et pic historique, lus dans /proc/self/status. */
    val processRssKb: Long = 0,
    val processRssPeakKb: Long = 0,

    val systemTotalRamBytes: Long = 0,
    val systemLowMemoryThresholdBytes: Long = 0,
    val systemLowMemory: Boolean = false,
    val thermalStatusAtEnd: String = "inconnu",

    /** Extrait des journaux du processus d'inférence, natif compris. */
    val nativeLogTail: String? = null,

    // --- Cycle 0.38 : la taille de l'entrée, qui était la cause et n'était pas mesurée ---

    /**
     * Instructions système envoyées avec l'invite, s'il y en avait.
     *
     * Le test brut de la 0.37 envoyait une invite nue et concluait « le modèle fonctionne » ;
     * l'Assistant, lui, envoyait les instructions d'extraction — plus de deux mille jetons —
     * dans une fenêtre de contexte de 1536, et échouait systématiquement. Les deux mesures ne
     * portaient donc pas sur la même chose, et rien dans le rapport ne le disait.
     */
    val systemCharacters: Int = 0,
    val promptCharacters: Int = 0,
    /** Fenêtre déclarée par le profil, pour comparer l'entrée à ce qui peut la contenir. */
    val contextWindowTokens: Int = 0,
    val outputBudgetTokens: Int = 0,
    /** Ce que le test envoyait réellement : invite nue, ou un des deux prompts de production. */
    val promptKind: String = "brut",
)

/**
 * Pure formatting, unit-tested without Android: the on-device report is exactly this text, so
 * what the recette reads back is provably what was measured, not a hand-written paraphrase.
 */
object RawInferenceReport {
    private fun bytesToMb(bytes: Long): String = "%.0f Mo".format(bytes / 1_000_000.0)
    private fun kbToMb(kb: Long): String = "%.0f Mo".format(kb / 1000.0)

    fun estimateTokens(characters: Int): Int = if (characters <= 0) 0 else maxOf(1, (characters + 3) / 4)

    fun estimateTokensPerSecond(estimatedTokens: Int, generationDurationMs: Long): Double? =
        if (generationDurationMs <= 0 || estimatedTokens <= 0) null
        else estimatedTokens * 1000.0 / generationDurationMs

    /**
     * Même compte rendu que [format], sans l'invite ni la réponse.
     * Un diagnostic transmis ne doit pas emporter un message personnel.
     */
    fun formatRedacted(m: RawInferenceMetrics): String = format(m, includeTexts = false)

    fun format(m: RawInferenceMetrics, includeTexts: Boolean = true): String = buildString {
        fun shown(value: String?): String? {
            if (value == null || includeTexts) return value
            var text = value
            if (m.prompt.length >= 8) text = text.replace(m.prompt, "[invite non incluse]")
            val answer = m.rawResponse
            if (!answer.isNullOrBlank() && answer.length >= 8) text = text.replace(answer, "[réponse non incluse]")
            return text
        }
        val verdict = InferenceDiagnosis.classify(m)
        appendLine("Test brut du modèle local — isolé du moteur sportif")
        appendLine()
        appendLine("VERDICT : ${verdict.suspectLabel} (${verdict.confidenceLabel})")
        verdict.evidence.forEach { appendLine("  · ${shown(it)}") }
        appendLine("  → ${shown(verdict.recommendation)}")
        appendLine()
        appendLine("— Requête —")
        appendLine(if (includeTexts) "Invite : ${m.prompt}" else "Invite : ${m.prompt.length} caractères (texte non inclus)")
        appendLine("Nature de l'envoi : ${RawInferencePrompts.Kind.byId(m.promptKind).label}")
        if (m.contextWindowTokens > 0) {
            val entry = AssistantPromptBudget.tokensFor(m.systemCharacters + m.promptCharacters)
            appendLine(
                "Entrée : ~$entry jetons (" + m.systemCharacters + " car. d'instructions + " +
                    m.promptCharacters + " car. d'invite)"
            )
            appendLine(
                "Fenêtre du profil : ${m.contextWindowTokens} jetons, dont " +
                    "${m.outputBudgetTokens} réservés à la réponse"
            )
            val room = m.contextWindowTokens - m.outputBudgetTokens - entry
            appendLine(
                if (room < 0)
                    "L'ENTRÉE NE TIENT PAS : il manque ${-room} jetons. Aucun délai ne peut rattraper cela."
                else "Marge restante : $room jetons."
            )
        }
        appendLine("Modèle : ${m.modelTitle} (${m.modelId})")
        m.modelPath?.let { appendLine("Fichier : $it") }
        if (m.modelSizeBytes > 0) appendLine("Taille du modèle : ${bytesToMb(m.modelSizeBytes)}")
        m.modelFormatMagic?.let {
            appendLine(
                "Signature du fichier : $it" +
                    when (m.modelFormatRecognised) {
                        true -> " (format reconnu)"
                        false -> " (FORMAT NON RECONNU)"
                        null -> " (non vérifiable)"
                    }
            )
        }
        m.engineConfigSummary?.let { appendLine("Configuration du moteur : $it") }
        appendLine(
            "Cache de graphe : " + when (m.modelCacheHit) {
                true -> "présent (${bytesToMb(m.modelCacheBytes)})"
                false -> "absent — ce chargement est donc un démarrage à froid complet"
                null -> "non vérifiable"
            }
        )
        appendLine()
        appendLine("— Processus d'inférence —")
        appendLine("PID : ${if (m.inferencePid > 0) m.inferencePid.toString() else "inconnu"}")
        appendLine("Processus créé pour ce test : ${oui(m.inferenceProcessStarted)}")
        appendLine("Moteur déjà chaud : ${oui(m.engineWasAlreadyWarm)}")
        appendLine("Processus mort pendant le test : ${oui(m.processDied)}")
        if (m.processExits.isEmpty()) {
            appendLine("Autopsies rendues par Android : aucune pour ce processus.")
        } else {
            appendLine("Autopsies rendues par Android (la plus récente d'abord) :")
            m.processExits.forEach { exit ->
                appendLine("  · ${exit.reasonLabel} (motif ${exit.reason}, statut ${exit.status})")
                if (exit.importanceLabel != "inconnu") appendLine("    importance : ${exit.importanceLabel}")
                if (exit.pssKb > 0 || exit.rssKb > 0)
                    appendLine("    PSS ${kbToMb(exit.pssKb)} · RSS ${kbToMb(exit.rssKb)} au moment de la mort")
                if (exit.description.isNotBlank()) appendLine("    description : ${exit.description}")
            }
        }
        appendLine()
        appendLine("— Chronologie —")
        appendLine("Chargement du modèle : ${if (m.engineWasAlreadyWarm) "0 ms (déjà chargé)" else "${m.loadDurationMs} ms"}")
        appendLine(
            "Temps jusqu'au premier jeton : " +
                (m.timeToFirstTokenMs?.let { "$it ms" } ?: "non mesurable (génération non exposée jeton par jeton)")
        )
        appendLine("Génération : ${m.generationDurationMs} ms")
        appendLine("Durée totale : ${m.totalDurationMs} ms (budget ${m.timeoutBudgetMs} ms)")
        appendLine("Délai dépassé : ${oui(m.timedOut)}")
        appendLine("Motif exact de terminaison : ${m.terminationReason}")
        m.errorClass?.let { appendLine("Classe d'erreur : $it") }
        shown(m.errorMessage)?.let { appendLine("Message d'erreur : $it") }
        appendLine()
        appendLine("— Débit —")
        appendLine("Caractères reçus : ${m.responseCharacters}")
        appendLine("Jetons estimés (≈4 caractères/jeton, approximation) : ${m.estimatedTokens}")
        appendLine(
            "Jetons/seconde estimés : " +
                (m.estimatedTokensPerSecond?.let { "%.1f".format(it) } ?: "non calculable")
        )
        appendLine(
            "Benchmark natif de la librairie : " +
                (m.nativeBenchmarkReport ?: "indisponible (non exposé ou non activé dans cette version)")
        )
        appendLine()
        appendLine("— Mémoire —")
        appendLine(
            "RAM système disponible avant/après : ${bytesToMb(m.systemAvailableRamBeforeBytes)} / " +
                bytesToMb(m.systemAvailableRamAfterBytes)
        )
        if (m.systemTotalRamBytes > 0) appendLine("RAM totale de l'appareil : ${bytesToMb(m.systemTotalRamBytes)}")
        if (m.systemLowMemoryThresholdBytes > 0)
            appendLine("Seuil de pression mémoire du système : ${bytesToMb(m.systemLowMemoryThresholdBytes)}")
        appendLine("Système en pression mémoire : ${oui(m.systemLowMemory)}")
        appendLine(
            "PSS du processus d'inférence avant/après/pic : ${kbToMb(m.processPssBeforeKb)} / " +
                "${kbToMb(m.processPssAfterKb)} / ${kbToMb(m.processPssPeakKb)}"
        )
        if (m.nativePssKb > 0 || m.dalvikPssKb > 0)
            appendLine("Dont natif / Dalvik : ${kbToMb(m.nativePssKb)} / ${kbToMb(m.dalvikPssKb)}")
        if (m.processRssKb > 0 || m.processRssPeakKb > 0)
            appendLine("RSS actuel / pic historique : ${kbToMb(m.processRssKb)} / ${kbToMb(m.processRssPeakKb)}")
        if (m.nativeHeapAllocatedBytes > 0) appendLine("Tas natif alloué : ${bytesToMb(m.nativeHeapAllocatedBytes)}")
        if (m.javaHeapMaxBytes > 0)
            appendLine("Tas Java utilisé / maximum : ${bytesToMb(m.javaHeapUsedBytes)} / ${bytesToMb(m.javaHeapMaxBytes)}")
        appendLine()
        appendLine("— Thermique —")
        appendLine("État au démarrage / à la fin : ${m.thermalStatusAtStart} / ${m.thermalStatusAtEnd}")
        shown(m.nativeLogTail)?.takeIf { it.isNotBlank() }?.let {
            appendLine()
            appendLine("— Journaux du processus d'inférence —")
            appendLine(it.trimEnd())
        }
        appendLine()
        if (includeTexts) {
            appendLine("— Réponse brute du modèle (aucune analyse, aucun filtrage) —")
            append(m.rawResponse ?: "(aucune réponse)")
        } else {
            appendLine("— Réponse —")
            append(if (m.rawResponse.isNullOrEmpty()) "(aucune réponse)" else "${m.responseCharacters} caractères (texte non inclus)")
        }
    }

    private fun oui(value: Boolean): String = if (value) "oui" else "non"
}

/** The three prompts the Galaxy recette named explicitly: a greeting, a plain general question,
 *  and a small conversational sporting-reasoning question — nothing else runs through the
 *  deterministic engine or the assistant's own prompt construction for this smoke test. */
object RawInferencePrompts {
    const val GREETING = "Bonjour, comment vas-tu ?"
    const val GENERAL = "Quelle est la capitale de la France ?"
    const val SPORT_REASONING = "Si je cours 5 kilomètres en 30 minutes, quelle est mon allure moyenne en minutes par kilomètre ?"
    /** Les six messages que la recette 0.38 impose de faire passer de bout en bout. */
    const val FOLLOW_UP = "Et sur 10 kilomètres, ça donnerait quoi ?"
    const val CONSTRAINED_SESSION =
        "J'ai mal à la hanche et à l'épaule gauche mais je veux quand même m'entraîner aujourd'hui."
    val all = listOf(GREETING, GENERAL, SPORT_REASONING, FOLLOW_UP, CONSTRAINED_SESSION)

    /** Ce que le test brut envoie : rien de plus que l'invite, ou l'un des deux modes réels. */
    enum class Kind(val id: String, val label: String, val explanation: String) {
        BARE(
            "brut", "Invite nue",
            "Aucune instruction système. Mesure le modèle seul — c'est ce que faisait le test " +
                "de la 0.37, et c'est pourquoi il réussissait pendant que l'Assistant échouait.",
        ),
        CONVERSATION(
            "conversation", "Prompt de conversation",
            "Les instructions réellement envoyées pour un message qui n'écrit rien. Courtes : " +
                "c'est le mode qui rend « Bonjour » et une question générale répondus par le modèle.",
        ),
        EXTRACTION(
            "extraction", "Prompt d'extraction",
            "Les instructions réellement envoyées pour un message qui touche au journal, " +
                "vocabulaire d'outils compris. C'est le prompt le plus lourd de l'application : " +
                "s'il échoue alors que l'invite nue passe, la cause est sa taille, pas le modèle.",
        );

        companion object {
            fun byId(id: String?): Kind = entries.firstOrNull { it.id == id } ?: BARE
        }
    }
}
