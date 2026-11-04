package com.programmesport.experience.outdoor

import com.programmesport.outing.OutingPersistence

/**
 * Publication d'un document chiffré sans retirer l'ancien avant que le nouveau soit écrit.
 * Le fichier temporaire du journal est déjà renommé de façon atomique. Ici, l'identifiant
 * visible n'est retiré qu'une fois la copie de remplacement posée sous un identifiant de secours.
 */
object AtomicOutdoorDocuments {
    fun stageId(id: String): String = when {
        id.startsWith("xu-e-") -> "xu-s-e-" + id.removePrefix("xu-e-")
        id.startsWith("xu-a-") -> "xu-s-a-" + id.removePrefix("xu-a-")
        id.startsWith("xu-p-") -> "xu-s-p-" + id.removePrefix("xu-p-")
        id.startsWith("alti-") || id.startsWith("oc-camera-") -> "xu-s-$id"
        else -> error("Document Outdoor non publiable.")
    }

    fun targetOf(stage: String): String? = when {
        stage.startsWith("xu-s-e-") -> "xu-e-" + stage.removePrefix("xu-s-e-")
        stage.startsWith("xu-s-a-") -> "xu-a-" + stage.removePrefix("xu-s-a-")
        stage.startsWith("xu-s-p-") -> "xu-p-" + stage.removePrefix("xu-s-p-")
        stage.startsWith("xu-s-alti-") || stage.startsWith("xu-s-oc-camera-") -> stage.removePrefix("xu-s-")
        else -> null
    }

    /**
     * Écrit d'abord la nouvelle version à part. Si l'échange est interrompu, [recover]
     * republie cette version quand l'identifiant visible a disparu.
     */
    fun publish(persistence: OutingPersistence, id: String, lines: List<String>, keepPreviousAsUndo: Boolean) {
        val stage = stageId(id)
        require(stage.matches(FILE) && id.matches(FILE)) { "Identifiant de document invalide." }
        // Finish any interrupted publication before replacing its only surviving stage.
        recover(persistence)
        persistence.importAbsent(stage, lines)
        if (id in persistence.ids()) {
            if (keepPreviousAsUndo) {
                val previous = persistence.lines(id)
                val undo = "xu-z-$id"
                if (undo in persistence.ids()) persistence.delete(undo)
                persistence.importAbsent(undo, previous)
            }
            persistence.delete(id)
        }
        persistence.importAbsent(id, lines)
        persistence.delete(stage)
    }

    /** Un secours sans document visible est publié. Un secours à côté d'un document encore là est retiré. */
    fun recover(persistence: OutingPersistence) {
        persistence.ids().filter { it.startsWith("xu-s-") }.forEach { stage ->
            val target = targetOf(stage) ?: return@forEach
            if (!target.matches(FILE)) return@forEach
            if (target !in persistence.ids()) persistence.importAbsent(target, persistence.lines(stage))
            if (stage in persistence.ids()) persistence.delete(stage)
        }
    }

    private val FILE = Regex("[A-Za-z0-9-]{1,100}")
}
