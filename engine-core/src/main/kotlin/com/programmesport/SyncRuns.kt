package com.programmesport

import kotlinx.serialization.Serializable

/**
 * Ce qu'une tentative de synchronisation a réellement produit, et quand.
 *
 * ## Le défaut corrigé
 *
 * Le Centre de synchronisation affichait « Dernière synchro : … » à partir d'une variable
 * locale de l'écran, posée à l'heure courante dès que le bouton était pressé. Deux
 * conséquences, toutes deux visibles à l'usage :
 *
 *  · l'information disparaissait à la fermeture de l'écran — rouvrir le centre affichait
 *    « Prêt à synchroniser » une minute après une synchronisation réussie ;
 *  · elle annonçait un succès quel que soit le résultat, y compris quand rien n'avait été lu
 *    parce qu'une autorisation manquait.
 *
 * Dire « terminée avec succès » quand rien ne s'est passé est la forme la plus directe de ce
 * que la règle de provenance du projet interdit : présenter une donnée inconnue comme connue.
 *
 * ## Pourquoi ici
 *
 * Le journal local est déjà la mémoire durable de l'application ; un compte rendu de
 * synchronisation y est une entrée comme une autre (`kind = "sync_run"`), sans migration. Le
 * vocabulaire est celui de [ConnectorRegistry] et [SyncSummary], de sorte qu'un second
 * connecteur n'aura pas à en inventer un troisième.
 */
@Serializable
enum class SyncRunOutcome(val label: String) {
    /** Des données ont été lues et intégrées. */
    COMPLETED("terminée"),

    /** La source a répondu, sans rien de nouveau depuis la dernière fois. */
    NOTHING_NEW("rien de nouveau"),

    /** Des changements attendent une relecture avant d'entrer au journal. */
    NEEDS_REVIEW("changements à vérifier"),

    /** La source a refusé : autorisation manquante ou retirée. Pas une panne. */
    REFUSED("autorisation requise"),

    /** La tentative a échoué. Le journal local n'est pas affecté. */
    FAILED("échec"),
}

@Serializable
data class SyncRun(
    val connectorId: String,
    val at: Long,
    val outcomeName: String = SyncRunOutcome.FAILED.name,
    /** Ce qui a été lu, ou ce qui manque. Jamais un message technique. */
    val detail: String = "",
    val itemsSeen: Int = 0,
) {
    val outcome: SyncRunOutcome
        get() = SyncRunOutcome.entries.firstOrNull { it.name == outcomeName } ?: SyncRunOutcome.FAILED
}

object SyncRuns {

    /**
     * La ligne montrée sous le nom de la source : quand, et quoi.
     *
     * Pure, donc testée : c'est la phrase que la personne lit pour savoir si ses données sont
     * à jour, et elle ne doit jamais affirmer plus que ce qui a été mesuré.
     */
    fun sentence(run: SyncRun?, now: Long): String {
        if (run == null) return "Jamais synchronisé depuis cet appareil."
        val moment = elapsed(run.at, now)
        return when (run.outcome) {
            SyncRunOutcome.COMPLETED ->
                "Synchronisé $moment" + (if (run.itemsSeen > 0) " · ${run.itemsSeen} élément(s)" else "") +
                    run.detail.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            SyncRunOutcome.NOTHING_NEW -> "Vérifié $moment · rien de nouveau"
            SyncRunOutcome.NEEDS_REVIEW ->
                "Vérifié $moment · ${run.itemsSeen} changement(s) à relire avant enregistrement"
            SyncRunOutcome.REFUSED ->
                "Dernière tentative $moment · " + run.detail.ifBlank { "autorisation requise" }
            SyncRunOutcome.FAILED ->
                "Dernière tentative $moment · " + run.detail.ifBlank { "échec ; le journal local n'est pas affecté" }
        }
    }

    /**
     * « il y a trois minutes » plutôt qu'une date : ce que la personne veut savoir, c'est si
     * c'est récent. Une date absolue oblige à faire le calcul soi-même.
     */
    fun elapsed(at: Long, now: Long): String {
        val minutes = (now - at) / 60_000
        return when {
            minutes < 0 -> "à l'instant"
            minutes < 1 -> "à l'instant"
            minutes < 60 -> "il y a $minutes minute(s)"
            minutes < 24 * 60 -> "il y a ${minutes / 60} heure(s)"
            minutes < 48 * 60 -> "hier"
            else -> "il y a ${minutes / (24 * 60)} jour(s)"
        }
    }

    /** Le compte rendu le plus récent d'une source, ou `null` s'il n'y en a jamais eu. */
    fun latest(runs: List<SyncRun>, connectorId: String): SyncRun? =
        runs.filter { it.connectorId == connectorId }.maxByOrNull { it.at }
}
