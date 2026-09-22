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

    /**
     * La source n'est pas installée, ou pas disponible sur cet appareil. Ni un échec, ni un
     * refus : il n'y a rien à autoriser tant qu'elle est absente, et le dire évite d'envoyer
     * quelqu'un chercher une autorisation qui n'existe pas.
     */
    UNAVAILABLE("source indisponible"),

    /** La tentative a échoué. Le journal local n'est pas affecté. */
    FAILED("échec"),
}

/**
 * Une tentative passée, réduite à ce qu'il faut pour la relire.
 *
 * L'historique vit **dans** le compte rendu de la source plutôt que dans des entrées
 * distinctes du journal, pour une raison simple : la clé d'une entrée `sync_run` est
 * l'identifiant du connecteur, ce qui garantit que le journal ne grossit pas d'une ligne par
 * appui sur un bouton. Garder l'historique à côté annulerait cette propriété ; le garder
 * dedans, borné, la conserve.
 */
@Serializable
data class SyncRunEvent(
    val at: Long,
    val outcomeName: String = SyncRunOutcome.FAILED.name,
    val itemsSeen: Int = 0,
    val detail: String = "",
) {
    val outcome: SyncRunOutcome
        get() = SyncRunOutcome.entries.firstOrNull { it.name == outcomeName } ?: SyncRunOutcome.FAILED
}

@Serializable
data class SyncRun(
    val connectorId: String,
    val at: Long,
    val outcomeName: String = SyncRunOutcome.FAILED.name,
    /** Ce qui a été lu, ou ce qui manque. Jamais un message technique. */
    val detail: String = "",
    val itemsSeen: Int = 0,
    /**
     * Les tentatives précédentes, de la plus récente à la plus ancienne, bornées à
     * [SyncRuns.MAX_HISTORY].
     *
     * Demandé par la recette : « un historique de synchro compréhensible ». Jusqu'ici une
     * source ne gardait que sa dernière tentative, donc une intégration qui échoue une fois
     * sur deux était impossible à distinguer d'une intégration qui marche — le symptôme
     * disparaissait à la tentative suivante.
     */
    val history: List<SyncRunEvent> = emptyList(),
) {
    val outcome: SyncRunOutcome
        get() = SyncRunOutcome.entries.firstOrNull { it.name == outcomeName } ?: SyncRunOutcome.FAILED

    /** Le compte rendu courant vu comme une tentative, pour un affichage uniforme. */
    fun asEvent(): SyncRunEvent = SyncRunEvent(at, outcomeName, itemsSeen, detail)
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
            SyncRunOutcome.UNAVAILABLE ->
                "Dernière tentative $moment · " + run.detail.ifBlank { "source indisponible sur cet appareil" }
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

    /**
     * Ce qu'une tentative a produit, déduit de ce qui a été observé — et de rien d'autre.
     *
     * Écrit ici, en données brutes plutôt qu'avec les types du connecteur, pour une raison de
     * fond : c'est la règle de provenance du projet qui est en jeu, et elle doit être lisible
     * et testée sans Android. Une actualisation qui ne lit rien ne peut pas produire
     * [SyncRunOutcome.COMPLETED] : celui-ci reste réservé au moment où des éléments entrent
     * réellement au journal, après relecture. L'écran précédent affichait « Synchronisation
     * terminée avec succès » dès que le bouton avait été pressé.
     */
    fun outcomeOf(
        available: Boolean,
        granted: Boolean,
        pendingChanges: Int,
        failed: Boolean = false,
    ): SyncRunOutcome = when {
        failed -> SyncRunOutcome.FAILED
        !available -> SyncRunOutcome.UNAVAILABLE
        !granted -> SyncRunOutcome.REFUSED
        pendingChanges > 0 -> SyncRunOutcome.NEEDS_REVIEW
        else -> SyncRunOutcome.NOTHING_NEW
    }

    /** Le compte rendu le plus récent d'une source, ou `null` s'il n'y en a jamais eu. */
    fun latest(runs: List<SyncRun>, connectorId: String): SyncRun? =
        runs.filter { it.connectorId == connectorId }.maxByOrNull { it.at }

    /**
     * Au-delà, l'historique cesse d'aider et commence à peser dans une entrée de journal.
     * Vingt tentatives suffisent largement à voir un motif — une source qui échoue une fois
     * sur deux, une autorisation retirée puis rendue.
     */
    const val MAX_HISTORY = 20

    /**
     * Le nouveau compte rendu d'une source, l'ancien versé à l'historique.
     *
     * Pure et testée, parce que c'est ici que se décide ce dont l'application se souvient. Une
     * tentative n'écrase plus la précédente : elle la repousse d'un cran.
     */
    fun record(previous: SyncRun?, fresh: SyncRun): SyncRun {
        require(previous == null || previous.connectorId == fresh.connectorId) {
            "Un compte rendu ne peut pas reprendre l'historique d'une autre source."
        }
        val earlier = previous?.let { listOf(it.asEvent()) + it.history }.orEmpty()
        return fresh.copy(history = earlier.take(MAX_HISTORY))
    }

    /**
     * L'historique tel qu'on le lit : la tentative courante d'abord, puis les précédentes.
     *
     * Chaque ligne dit quand et quoi. Rien n'y est agrégé : une moyenne de tentatives ne veut
     * rien dire, et « 3 échecs sur 5 » invite à conclure là où il faut regarder.
     */
    fun timeline(run: SyncRun?, now: Long): List<String> {
        if (run == null) return emptyList()
        return (listOf(run.asEvent()) + run.history).map { event ->
            "${elapsed(event.at, now)} · ${event.outcome.label}" +
                (if (event.itemsSeen > 0) " · ${event.itemsSeen} élément(s)" else "") +
                event.detail.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
        }
    }
}
