package com.programmesport.adaptive

import com.programmesport.AssistantFallbackReason

/** Session evidence, never inferred from the size of the weights alone.
 * Not persisted: a new process must prove engine/loading/inference again. */
internal data class AssistantRuntimeEvidence(
    val modelId: String,
    val fileToken: String? = null,
    val filePresent: Boolean = false,
    val installationVerified: Boolean = false,
    val engineAvailable: Boolean = false,
    val modelLoaded: Boolean = false,
    val inferenceOperational: Boolean = false,
    val failure: AssistantFallbackReason? = null,
    /** Detachment is proven; physical JNI disposal may still await its active owner. */
    val releaseRequested:Boolean = false,
) {
    fun unloaded(reason: AssistantFallbackReason? = null) = copy(
        installationVerified = installationVerified && reason != AssistantFallbackReason.MODEL_FILE_ALTERED,
        engineAvailable = false, modelLoaded = false,
        inferenceOperational = false, failure = reason,releaseRequested=false)
    fun loaded() = copy(engineAvailable = true, modelLoaded = true, failure = null,releaseRequested=false)
    fun answered() = loaded().copy(inferenceOperational = true)
    fun statusFr() = listOf(
        "Fichier : ${if (filePresent) "présent" else "absent"}",
        "Installation : ${if (installationVerified) "reçu de vérification actuel" else "à vérifier"}",
        "Moteur : ${if (engineAvailable) "ouverture réussie" else "à vérifier"}",
        "Modèle : ${if (modelLoaded) "chargé" else if(releaseRequested) "libération demandée ; prochain usage à recharger" else "non chargé"}",
        "Inférence : ${if (inferenceOperational) "réponse réussie dans cette session" else "non éprouvée dans cette session"}",
    ).joinToString("\n") + (failure?.let { "\nDernier échec : ${failureFr()}" } ?: "")

    fun failureFr() = when (failure) {
        AssistantFallbackReason.MODEL_NOT_INSTALLED -> "fichier absent ou installation incomplète"
        AssistantFallbackReason.MODEL_FILE_ALTERED -> "vérification du fichier refusée"
        AssistantFallbackReason.SYSTEM_MEMORY_LOW -> "mémoire disponible insuffisante"
        AssistantFallbackReason.DEVICE_TOO_HOT -> "téléphone trop chaud"
        AssistantFallbackReason.ENGINE_PROCESS_LOST -> "processus d’inférence arrêté"
        AssistantFallbackReason.ENGINE_START_FAILED -> "moteur non démarré"
        AssistantFallbackReason.TIMEOUT -> "délai dépassé"
        else -> "inférence non confirmée ; voir le diagnostic"
    }
}
