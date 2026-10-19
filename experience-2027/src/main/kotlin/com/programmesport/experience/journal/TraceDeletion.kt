package com.programmesport.experience.journal

/*
 * Supprimer une sortie Outdoor ou sa trace, selon l'état du journal (décision CV-JOURNAL-1, convergence du 18 octobre
 * 2026 ; corrige OUTDOOR-JOURNAL-EXPERIENCE §2). Avant elle, un même dialogue (« … retire définitivement les échantillons
 * et événements GPS … Le journal sportif n'est pas modifié. ») servait aussi pour une sortie jamais ajoutée, dont la
 * suppression efface distance, durée et trace sans que rien ne le dise (`OutingStore.kt:106` efface le fichier entier).
 *
 * Jamais « définitivement » tant que WC-SEC-O2 n'est pas tranché (CV-COMMUN-2). Rien n'est effacé sans la confirmation.
 *
 * ## Adaptateur Work (CW-OUTDOOR-006)
 *
 * [JournalLink2027] depuis `journalReceipt` de `OutdoorRecordingPanel` : `null` → [JournalLink2027.NOT_IN_JOURNAL] ;
 * `receipt.removed` → [JournalLink2027.REMOVED] ; sinon [JournalLink2027.IN_JOURNAL]. Le bouton et son sous-texte
 * remplacent `:189-190`, le dialogue remplace `:266` ; [TraceDeletion2027.addFirstFr] ouvre l'ajout au journal existant.
 */

/** L'état du journal pour une sortie enregistrée sur cet appareil. */
enum class JournalLink2027 { NOT_IN_JOURNAL, IN_JOURNAL, REMOVED }

data class TraceDeletion2027(
    val buttonFr: String,
    /** Sous le bouton ; null : le dialogue dit tout. */
    val noteFr: String?,
    val titleFr: String,
    val bodyFr: String,
    val confirmFr: String,
    val cancelFr: String,
    /** « Ajouter d'abord au journal sportif », seulement pour une sortie hors du journal (et jamais après un retrait). */
    val addFirstFr: String?,
)

object TraceDeletion {
    const val CANCEL_FR = "Annuler"
    // Même phrase que la fiche Claude, reçue ici sans importer une fiche non raccordée.
    private const val TRACE_ABSENT_FR = "Trace GPS absente de cet appareil"

    fun of(link: JournalLink2027): TraceDeletion2027 = when (link) {
        JournalLink2027.NOT_IN_JOURNAL -> TraceDeletion2027(
            buttonFr = "Supprimer la sortie", noteFr = null,
            titleFr = "Supprimer cette sortie ?",
            bodyFr = "Elle n'est pas dans votre journal sportif : distance, durée et trace GPS seront effacées de ce téléphone. " +
                "Seul un fichier de sauvegarde de cette trace permettrait de la restaurer.",
            confirmFr = "Supprimer la sortie", cancelFr = CANCEL_FR,
            addFirstFr = "Ajouter d'abord au journal sportif",
        )
        JournalLink2027.IN_JOURNAL -> TraceDeletion2027(
            buttonFr = "Supprimer la trace GPS", noteFr = "L'activité reste dans votre journal.",
            titleFr = "Supprimer la trace GPS ?",
            bodyFr = "Seuls les points GPS sont effacés de ce téléphone. Votre activité reste au journal ; sa fiche dira « $TRACE_ABSENT_FR ».",
            confirmFr = "Supprimer la trace", cancelFr = CANCEL_FR, addFirstFr = null,
        )
        JournalLink2027.REMOVED -> TraceDeletion2027(
            buttonFr = "Supprimer la trace GPS", noteFr = null,
            titleFr = "Supprimer la trace GPS ?",
            bodyFr = "Cette sortie n'est plus dans votre journal : supprimer la trace efface tout ce qu'il en reste sur ce téléphone.",
            confirmFr = "Supprimer la trace", cancelFr = CANCEL_FR, addFirstFr = null,
        )
    }
}
