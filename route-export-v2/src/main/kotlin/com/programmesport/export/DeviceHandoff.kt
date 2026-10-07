package com.programmesport.export

/**
 * Transmission d'un export vers une montre ou une autre application (contrat ROUTE-EXPORT-V2 §5).
 *
 * Aujourd'hui, seuls deux canaux existent, tous deux LOCAUX et sans compte : la feuille de partage
 * du système (l'application de la montre la reçoit si elle sait ouvrir un GPX) et l'enregistrement
 * dans les fichiers. Le moteur ne fait que décrire l'intention ; Work la réalise avec
 * `Intent.ACTION_SEND` / `ACTION_CREATE_DOCUMENT` et un `FileProvider`.
 *
 * Une cible qui exigerait un compte, un SDK propriétaire, l'acceptation d'une licence ou le réseau
 * (Garmin Connect, Samsung Health, Suunto, Coros…) ne peut être exposée qu'avec une décision
 * explicite du propriétaire inscrite dans [HandoffDecision]. Aucune n'est implémentée ici.
 */
enum class HandoffRequirement { ACCOUNT, PROPRIETARY_SDK, LICENSE_ACCEPTANCE, NETWORK }

/** Trace écrite d'une décision du propriétaire (date, portée), jamais déduite. */
data class HandoffDecision(val requirement: HandoffRequirement, val targetId: String, val decidedOn: String, val reference: String)

sealed interface HandoffPlan {
    val fileName: String
    val mimeType: String
    val bytes: ByteArray

    /** Feuille de partage du système. `chooserTitle` en français. */
    class Share(override val fileName: String, override val mimeType: String, override val bytes: ByteArray, val chooserTitle: String) : HandoffPlan

    /** Enregistrer dans les fichiers (choix du dossier par la personne). */
    class Save(override val fileName: String, override val mimeType: String, override val bytes: ByteArray) : HandoffPlan
}

interface DeviceHandoff {
    val id: String
    val labelFr: String
    val accepts: Set<ExportFormat>
    val requirements: Set<HandoffRequirement>
    fun plan(export: ExportResult): HandoffPlan
}

object SystemShareHandoff : DeviceHandoff {
    override val id = "system-share"
    override val labelFr = "Envoyer à une application (montre, carte…)"
    override val accepts = ExportFormat.entries.toSet()
    override val requirements = emptySet<HandoffRequirement>()
    override fun plan(export: ExportResult) = HandoffPlan.Share(export.fileName, export.mimeType, export.bytes, "Envoyer l'itinéraire")
}

object SaveToFilesHandoff : DeviceHandoff {
    override val id = "save-file"
    override val labelFr = "Enregistrer dans mes fichiers"
    override val accepts = ExportFormat.entries.toSet()
    override val requirements = emptySet<HandoffRequirement>()
    override fun plan(export: ExportResult) = HandoffPlan.Save(export.fileName, export.mimeType, export.bytes)
}

/** Cibles proposées à l'écran : celles sans condition, et celles dont chaque condition a été décidée. */
class HandoffRegistry(
    private val targets: List<DeviceHandoff> = listOf(SystemShareHandoff, SaveToFilesHandoff),
    private val decisions: List<HandoffDecision> = emptyList(),
) {
    fun available(format: ExportFormat): List<DeviceHandoff> = targets.filter { t ->
        format in t.accepts && t.requirements.all { r -> decisions.any { it.requirement == r && it.targetId == t.id } }
    }

    /** Cibles connues mais retenues faute de décision, avec ce qui manque (pour la documentation, pas pour l'écran). */
    fun withheld(): Map<String, Set<HandoffRequirement>> = targets.associate { t ->
        t.id to t.requirements.filterNot { r -> decisions.any { it.requirement == r && it.targetId == t.id } }.toSet()
    }.filterValues { it.isNotEmpty() }

    fun plan(targetId: String, export: ExportResult): HandoffPlan {
        val target = available(export.format).firstOrNull { it.id == targetId }
            ?: throw IllegalStateException("Cible « $targetId » indisponible pour ${export.format.labelFr} : décision manquante ou format refusé")
        return target.plan(export)
    }
}
