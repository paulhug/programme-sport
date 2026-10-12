package com.programmesport.experience.assistant

/**
 * Disponibilité de l'Assistant (recette Galaxy 0.46, WC-G46-AI-01) : « un modèle installé » n'est
 * pas « un modèle qui répond ». L'écran distingue désactivé, absent, en installation, à confirmer,
 * en préparation, prêt mais pas encore éprouvé, opérationnel, en échec — et dit, pour chaque
 * réponse, si elle vient du modèle ou du moteur local, et pourquoi.
 *
 * Les preuves d'exécution (moteur ouvert, modèle chargé, réponse réussie) viennent du runtime de
 * Work (`AssistantRuntimeEvidence`) ; `null` = non connu sur cette plateforme, jamais « oui ».
 */
data class ReadinessFacts(
    val enabled: Boolean,
    val modelTitle: String?,
    val downloadPercent: Int? = null,
    val awaitingConfirmation: Boolean = false,
    val filePresent: Boolean,
    val installationVerified: Boolean? = null,
    val preparing: Boolean = false,
    val engineAvailable: Boolean? = null,
    val modelLoaded: Boolean? = null,
    val inferenceOperational: Boolean? = null,
    val generating: Boolean = false,
    /** Dernier échec du runtime (nom d'`AssistantFallbackReason`), s'il y en a un. */
    val failure: String? = null,
)

enum class ReadinessPhase { DISABLED, NOT_INSTALLED, INSTALLING, TO_CONFIRM, VERIFY, PREPARING, READY_UNPROVEN, OPERATIONAL, WRITING, FAILED }
enum class StepState { DONE, PENDING, FAILED, UNKNOWN }
enum class ReadinessAction { OPEN_SETTINGS, NONE }

data class ReadinessStep(val labelFr: String, val state: StepState, val detailFr: String)

data class ReadinessScene(
    val phase: ReadinessPhase,
    /** Sous le titre « Assistant » : court, sans jargon. */
    val chipFr: String,
    val headlineFr: String,
    val bodyFr: String,
    /** Ce que devient un message écrit maintenant. */
    val meanwhileFr: String,
    val steps: List<ReadinessStep>,
    val actionFr: String?,
    val action: ReadinessAction,
    /** Une bannière est utile (pas en marche normale). */
    val banner: Boolean,
)

object AssistantReadiness {
    fun reasonFr(code: String?): String = when (code) {
        "MODEL_NOT_INSTALLED" -> "aucun modèle installé"
        "LOCAL_MODEL_DISABLED" -> "modèle local désactivé"
        "SYSTEM_MEMORY_LOW" -> "mémoire du téléphone insuffisante"
        "DEVICE_TOO_HOT" -> "téléphone trop chaud"
        "MODEL_FILE_ALTERED" -> "vérification du fichier refusée"
        "ENGINE_START_FAILED" -> "moteur du modèle non démarré"
        "ENGINE_PROCESS_LOST" -> "processus du modèle arrêté par le système"
        "TIMEOUT" -> "délai de réponse dépassé"
        "MODEL_OUTPUT_REJECTED" -> "réponse du modèle écartée par les contrôles"
        "CONTEXT_TOO_SMALL" -> "message trop long pour la mémoire du modèle"
        else -> "raison non identifiée"
    }

    private const val ENGINE_MEANWHILE = "En attendant, le moteur local répond aux questions sur vos données et aux calculs ; la conversation libre attend le modèle."

    fun scene(f: ReadinessFacts): ReadinessScene {
        val title = f.modelTitle?.substringBefore(" (")?.ifBlank { null } ?: "le modèle"
        fun step(label: String, value: Boolean?, yes: String, no: String, unknown: String = "pas encore éprouvé", failed: Boolean = false) =
            ReadinessStep(label, when { failed -> StepState.FAILED; value == true -> StepState.DONE; value == false -> StepState.PENDING; else -> StepState.UNKNOWN },
                when { value == true -> yes; value == false || failed -> no; else -> unknown })
        val failure = f.failure?.takeIf { it != "NONE" }
        val steps = listOf(
            step("Fichier", f.filePresent, "présent sur le téléphone", if (f.downloadPercent != null) "téléchargement ${f.downloadPercent} %" else "absent"),
            step("Vérification", if (!f.filePresent) false else f.installationVerified, "empreinte confirmée", "à vérifier", "pas de reçu dans cette session",
                failed = failure == "MODEL_FILE_ALTERED"),
            step("Moteur", f.engineAvailable, "ouvert", "à ouvrir", failed = failure in setOf("ENGINE_START_FAILED", "ENGINE_PROCESS_LOST")),
            step("Modèle", f.modelLoaded, "chargé en mémoire", "non chargé", failed = failure in setOf("SYSTEM_MEMORY_LOW", "DEVICE_TOO_HOT")),
            step("Réponse", f.inferenceOperational, "réussie dans cette session", "pas encore dans cette session", failed = failure in setOf("TIMEOUT", "MODEL_OUTPUT_REJECTED")),
        )
        fun scene(phase: ReadinessPhase, chip: String, headline: String, body: String, meanwhile: String, action: String? = null, banner: Boolean = true) =
            ReadinessScene(phase, chip, headline, body, meanwhile, steps, action, if (action != null) ReadinessAction.OPEN_SETTINGS else ReadinessAction.NONE, banner)
        return when {
            !f.enabled -> scene(ReadinessPhase.DISABLED, "Moteur local · conversation libre désactivée", "Le modèle local est désactivé",
                "Activez-le dans les réglages pour parler de tout : un film, un voyage, une idée.", ENGINE_MEANWHILE, "Activer")
            f.downloadPercent != null -> scene(ReadinessPhase.INSTALLING, "Installation · ${f.downloadPercent} %", "Installation de $title : ${f.downloadPercent} %",
                "Le fichier arrive ; il sera vérifié avant toute utilisation.", ENGINE_MEANWHILE)
            f.awaitingConfirmation -> scene(ReadinessPhase.TO_CONFIRM, "Modèle reçu · à confirmer", "$title est reçu",
                "Son empreinte doit être confirmée avant la première conversation.", ENGINE_MEANWHILE, "Confirmer")
            !f.filePresent -> scene(ReadinessPhase.NOT_INSTALLED, "Moteur local · aucun modèle", "Aucun modèle installé",
                "Installez un modèle pour une conversation libre, sur ce téléphone et sans connexion.", ENGINE_MEANWHILE, "Installer un modèle")
            f.installationVerified == false -> scene(ReadinessPhase.VERIFY, "$title · à vérifier", "$title est à vérifier",
                "Le fichier est présent mais son installation n'est pas confirmée.", ENGINE_MEANWHILE, "Vérifier")
            f.generating -> scene(ReadinessPhase.WRITING, "Écrit…", "$title écrit", "La réponse arrive.", "Votre message est en cours de traitement.", banner = false)
            failure != null -> scene(ReadinessPhase.FAILED, "$title · ${reasonFr(failure)}", "$title n'a pas répondu",
                "Dernier échec : ${reasonFr(failure)}. Réessayez, ou consultez les réglages de l'Assistant.", ENGINE_MEANWHILE, "Réglages")
            f.preparing -> scene(ReadinessPhase.PREPARING, "$title se prépare…", "$title se prépare",
                "Le moteur s'ouvre et le modèle se charge en mémoire.", "Votre message est gardé et partira dès que le modèle est prêt.")
            f.inferenceOperational == true -> scene(ReadinessPhase.OPERATIONAL, "$title · sur ce téléphone", "$title répond",
                "Une réponse a réussi dans cette session.", "Votre message part au modèle, sur ce téléphone.", banner = false)
            else -> scene(ReadinessPhase.READY_UNPROVEN, "$title · prêt à essayer", "$title est installé",
                if (f.modelLoaded == true) "Il est chargé ; aucune réponse encore dans cette session." else "Il sera préparé à votre premier message ; rien n'est encore éprouvé dans cette session.",
                "Votre message part au modèle ; s'il ne répond pas, le moteur local le dit.", banner = false)
        }
    }

    /**
     * D'où vient une réponse, dit sous la bulle quand ce n'est pas le modèle : jamais une réponse
     * du moteur présentée comme une conversation du modèle.
     */
    fun turnOriginFr(engine: String, reason: String?): String? = when (engine) {
        "LOCAL_MODEL", "GREETING" -> null
        "CLOUD" -> "Réponse du relais cloud"
        else -> when (reason) {
            null, "NONE", "GREETING_FAST_PATH", "FOLLOW_UP_FAST_PATH" -> null
            "COMPUTED_ANSWER" -> "Calcul exact du moteur local"
            "CONTEXT_TOO_SMALL" -> "Réponse du moteur local : ${reasonFr(reason)}"
            else -> "Réponse du moteur local, sans le modèle : ${reasonFr(reason)}"
        }
    }
}
