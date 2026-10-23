package com.programmesport

/**
 * Raised when the local model cannot be used for a turn, carrying *why*.
 *
 * Until 0.33 every such failure — no model, memory guard, thermal guard, altered weights,
 * failed bind, dead `:inference` process, rejected model output — surfaced as the same opaque
 * sentence "modèle local indisponible ou différé", because a single `catch (_: Throwable)`
 * discarded the cause. A tester had no way to tell whether Gemma had even been attempted.
 */
class LocalInferenceUnavailable(
    val reason: AssistantFallbackReason,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Turns whatever went wrong into a reportable reason and a sentence the user can act on.
 * Kept pure and in the engine module so the mapping is unit-tested rather than trusted.
 */
object AssistantEngineDiagnosis {
    fun classify(error: Throwable): AssistantFallbackReason = when {
        error is LocalInferenceUnavailable -> error.reason
        // engine-core does not depend on kotlinx-coroutines (see its build.gradle.kts), so the
        // timeout type is matched by name instead of being imported. The caller in app-ui also
        // catches it explicitly, so this branch is a safety net, not the primary path.
        error.javaClass.name.endsWith("TimeoutCancellationException") -> AssistantFallbackReason.TIMEOUT
        // A JVM OOM in the UI process is rare now that the engine is isolated, but when it
        // happens it is a memory condition, not an unknown one.
        error is OutOfMemoryError -> AssistantFallbackReason.SYSTEM_MEMORY_LOW
        // Orchestrator guards: the model answered, but its JSON failed validation.
        error is IllegalArgumentException || error is kotlinx.serialization.SerializationException ->
            AssistantFallbackReason.MODEL_OUTPUT_REJECTED
        else -> AssistantFallbackReason.UNKNOWN
    }

    /** Short label for the badge shown on a turn. */
    fun label(reason: AssistantFallbackReason): String = when (reason) {
        AssistantFallbackReason.NONE -> "Modèle local"
        AssistantFallbackReason.MODEL_NOT_INSTALLED -> "Modèle non installé"
        AssistantFallbackReason.LOCAL_MODEL_DISABLED -> "IA locale désactivée"
        AssistantFallbackReason.SYSTEM_MEMORY_LOW -> "Mémoire insuffisante"
        AssistantFallbackReason.DEVICE_TOO_HOT -> "Appareil en surchauffe"
        AssistantFallbackReason.MODEL_FILE_ALTERED -> "Modèle altéré"
        AssistantFallbackReason.ENGINE_START_FAILED -> "Moteur non démarré"
        AssistantFallbackReason.ENGINE_PROCESS_LOST -> "Moteur interrompu"
        AssistantFallbackReason.TIMEOUT -> "Délai dépassé"
        AssistantFallbackReason.MODEL_OUTPUT_REJECTED -> "Réponse du modèle écartée par les contrôles"
        AssistantFallbackReason.GREETING_FAST_PATH -> "Réponse directe"
        AssistantFallbackReason.FOLLOW_UP_FAST_PATH -> "Suivi compris directement"
        AssistantFallbackReason.COMPUTED_ANSWER -> "Calcul du moteur"
        AssistantFallbackReason.CONTEXT_TOO_SMALL -> "Fenêtre de contexte trop courte"
        AssistantFallbackReason.UNKNOWN -> "Cause inconnue"
    }

    /** What to tell the user, and what a tester should check next. */
    fun explanation(reason: AssistantFallbackReason): String = when (reason) {
        AssistantFallbackReason.NONE -> "Réponse produite par le modèle local, sur l'appareil."
        AssistantFallbackReason.MODEL_NOT_INSTALLED ->
            "Le modèle local n'est pas installé : installe-le depuis Paramètres → Assistant / IA pour que l'Assistant converse."
        AssistantFallbackReason.LOCAL_MODEL_DISABLED ->
            "L'IA locale est désactivée dans Paramètres. Le moteur déterministe répond seul, sans solliciter le modèle."
        AssistantFallbackReason.SYSTEM_MEMORY_LOW ->
            "La mémoire disponible était insuffisante au moment de la demande. Fermez quelques applications puis réessayez."
        AssistantFallbackReason.DEVICE_TOO_HOT ->
            "L'appareil était en surchauffe : l'inférence locale est suspendue le temps qu'il refroidisse."
        AssistantFallbackReason.MODEL_FILE_ALTERED ->
            "L'empreinte du fichier de modèle ne correspond plus : réinstalle-le depuis Paramètres → Assistant / IA."
        AssistantFallbackReason.ENGINE_START_FAILED ->
            "Le moteur local n'a pas pu démarrer. Si un chargement est encore en cours, attendez-le : ce n'est pas un fichier absent. Sinon, réessayez."
        AssistantFallbackReason.ENGINE_PROCESS_LOST ->
            "Le moteur local s'est arrêté pendant la génération (mémoire ou système). L'application n'a pas été affectée."
        AssistantFallbackReason.TIMEOUT ->
            "Le modèle local n'a pas répondu dans le délai de ce message. Le fichier, s'il est installé, n'a pas été retiré : un chargement lent n'est pas une absence."
        AssistantFallbackReason.MODEL_OUTPUT_REJECTED ->
            "La réponse du modèle n'a pas passé les contrôles de sécurité : elle n'a pas été appliquée."
        AssistantFallbackReason.GREETING_FAST_PATH ->
            "Réponse directe, sans solliciter le modèle local."
        AssistantFallbackReason.FOLLOW_UP_FAST_PATH ->
            "Question résolue directement par le moteur déterministe, à partir de vos objectifs enregistrés."
        AssistantFallbackReason.COMPUTED_ANSWER ->
            "Conversion entre distance, durée et allure, calculée exactement par le moteur. Ce " +
                "genre de calcul n'est jamais laissé au modèle : une phrase bien formée qui se " +
                "trompe de chiffre est plus dangereuse qu'une absence de réponse."
        AssistantFallbackReason.CONTEXT_TOO_SMALL ->
            "Le profil de mémoire choisi réserve une fenêtre trop courte pour les instructions " +
                "d'extraction : le modèle a rédigé la réponse, et la lecture des données à " +
                "enregistrer a été faite par le moteur déterministe. Choisissez un profil plus " +
                "large dans Paramètres pour que le modèle fasse les deux."
        AssistantFallbackReason.UNKNOWN ->
            "Le modèle local n'a pas pu être utilisé pour ce message."
    }

    /**
     * One line for the thread: engine, model and reason, checkable during a recette.
     *
     * Le nom du modele vient du catalogue, plus d'une constante. « Gemma local » etait ecrit
     * en dur : depuis que le modele est interchangeable, ce badge aurait affiche « Gemma »
     * sous une reponse produite par un autre modele — et ce badge existe precisement pour
     * qu'une recette puisse verifier QUI a repondu.
     */
    fun badge(report: AssistantEngineReport): String = when (report.engine) {
        AssistantEngine.LOCAL_MODEL ->
            "${LocalModels.byId(report.modelId).title} · local" +
                report.latencyMs.takeIf { it > 0 }?.let { " · ${it / 1000.0} s".replace('.', ',') }.orEmpty()
        AssistantEngine.CLOUD -> "Relais cloud · ${report.modelId}"
        AssistantEngine.GREETING -> "Réponse directe"
        AssistantEngine.DETERMINISTIC -> "Repli déterministe · ${label(report.reason).lowercase()}"
    }
}
