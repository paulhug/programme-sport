package com.programmesport

import kotlinx.serialization.Serializable

/**
 * How much of the device the local model is allowed to use for one turn.
 *
 * The 0.36 recette asked to stop treating "Gemma E4B on this phone" as a fixed given. The
 * weights are mmap'd and their size is not negotiable, but the two budgets that actually grow
 * the resident footprint during a turn are: the KV cache (`maxNumTokens`) and the output budget
 * (`maxOutputToken`). Both were hard-coded, so there was no way to find out whether the process
 * dies because the model is too large *in principle* or because our budgets make it too large
 * *in practice* — and therefore no way to answer the question the recette actually asked.
 *
 * Making this an explicit, persisted choice turns that into a measurement the tester can run in
 * a few minutes: same prompt, three profiles, three reports.
 */
@Serializable
data class InferenceBudget(
    val id: String,
    val title: String,
    val description: String,
    /** KV-cache ceiling. Dominates the resident memory that grows *during* a conversation. */
    val maxNumTokens: Int,
    /** Generation ceiling for a single reply. */
    val maxOutputToken: Int,
    /** Production wall-clock budget for one turn, in milliseconds. */
    val turnTimeoutMs: Long,
) {
    init {
        require(maxNumTokens in 128..32_768) { "Fenêtre de contexte hors des bornes admises." }
        require(maxOutputToken in 32..maxNumTokens) { "Budget de sortie incohérent avec la fenêtre." }
        require(turnTimeoutMs in 5_000..300_000) { "Délai de tour hors des bornes admises." }
    }
}

object InferenceBudgets {

    /**
     * Smallest working point that still allows a real answer. Exists because the honest first
     * question about a process killed for memory is "does it survive if we ask for less?", and
     * that question was not answerable before this cycle.
     */
    val PRUDENT = InferenceBudget(
        id = "prudent",
        title = "Prudent",
        description = "Fenêtre et réponse les plus courtes que les instructions de l'assistant " +
            "acceptent encore. À utiliser quand le moteur local est instable ou que l'appareil " +
            "dispose de peu de mémoire.",
        maxNumTokens = 2560,
        maxOutputToken = 320,
        turnTimeoutMs = 45_000,
    )

    /**
     * Réglage par défaut.
     *
     * La fenêtre valait 1536 jetons depuis la 0.33 — moins que les seules instructions système
     * de l'Assistant, avant même la requête et avant de réserver la sortie. Aucun message ne
     * pouvait donc tenir dans le contexte, quel que soit le délai accordé : c'est la cause
     * mécanique du repli déterministe systématique que trois recettes ont signalé pendant que
     * le test brut, lui, répondait. `AssistantPromptBudgetTest` vérifie désormais que chaque
     * profil peut contenir les vraies instructions plus une vraie question.
     */
    val BALANCED = InferenceBudget(
        id = "equilibre",
        title = "Équilibré",
        description = "Contexte de 4096 jetons, réponse de 512. Tient les instructions de " +
            "l'assistant, votre profil, plusieurs échanges et une explication complète.",
        // 4096 depuis la 0.43 : c'est la fenêtre que le banc réel mesure depuis la 0.42, et des
        // réponses d'explication (loi XI) remplissent 3072 jetons en deux ou trois échanges.
        maxNumTokens = 4096,
        maxOutputToken = 512,
        turnTimeoutMs = 60_000,
    )

    /** Only meaningful on a device where the model is already proven stable. */
    val FULL = InferenceBudget(
        id = "complet",
        title = "Complet",
        description = "Contexte étendu pour des conversations plus longues. Demande nettement plus " +
            "de mémoire : à n'utiliser qu'une fois le moteur local stable sur l'appareil.",
        maxNumTokens = 6144,
        maxOutputToken = 1024,
        turnTimeoutMs = 120_000,
    )

    val all = listOf(PRUDENT, BALANCED, FULL)

    val default = BALANCED

    fun byId(id: String?): InferenceBudget = all.firstOrNull { it.id == id } ?: default

    /**
     * Le même profil, ramené à ce que **le fichier de modèle** accepte.
     *
     * Un `.litertlm` est construit avec un cache KV de taille fixe — `…_ekv1280`, `…_ekv4096`.
     * Lui demander une fenêtre plus large n'abrège pas la réponse : le moteur refuse de
     * s'ouvrir. L'écran affiche alors « moteur non démarré », qui est indiscernable d'une mort
     * pour pression mémoire, et c'est une des confusions qui a coûté plusieurs cycles à ce
     * projet.
     *
     * Ramener le profil plutôt que refuser le modèle est le bon arbitrage : un modèle plus
     * petit n'est pas un modèle qu'on interdit, c'est un modèle à qui on demande moins. La
     * sortie est réduite dans la même proportion, jamais en dessous de 96 jetons — en deçà,
     * une réponse utile ne tient pas et il vaut mieux que le profil dise non.
     *
     * Ne fait rien quand le profil tient déjà : le cas normal ne doit rien coûter, et surtout
     * rien changer.
     */
    fun clampTo(budget: InferenceBudget, ceiling: Int): InferenceBudget {
        if (ceiling <= 0 || budget.maxNumTokens <= ceiling) return budget
        val window = ceiling.coerceAtLeast(128)
        val output = ((budget.maxOutputToken.toLong() * window) / budget.maxNumTokens)
            .toInt().coerceIn(96, window - 32)
        return budget.copy(
            maxNumTokens = window,
            maxOutputToken = output,
            description = budget.description +
                " Ramené à $window jetons : c'est la fenêtre que ce fichier de modèle accepte.",
        )
    }

    /**
     * Budget to try next after a run that did not produce a usable answer, or `null` when
     * nothing lighter remains — in which case the model itself, not our budgets, is what is left
     * to change. Never escalates: a run that already failed is not evidence for asking for more.
     */
    fun lighterThan(budget: InferenceBudget): InferenceBudget? {
        val index = all.indexOfFirst { it.id == budget.id }
        return if (index <= 0) null else all[index - 1]
    }

    /**
     * First open of a LiteRT-LM file (graph, and a real GPU probe when that backend is tried).
     * This is not a chat turn: folding it into [InferenceBudget.turnTimeoutMs] makes a slow but
     * present model look unavailable, then the timed-out native call is closed and the next
     * message starts from zero.
     *
     * The allowance stays bounded. It does not claim a phone will finish inside it.
     */
    fun coldLoadTimeoutMs(budget: InferenceBudget): Long =
        (budget.turnTimeoutMs * 3).coerceIn(120_000L, 240_000L)

    /** What the UI may wait: cold open, preface prefill, then a full generation, plus a mute-process margin.
     *  A message sent while preparation still holds the native gate has to survive that whole sequence. */
    fun requestTimeoutMs(budget: InferenceBudget): Long =
        coldLoadTimeoutMs(budget) * 2 + budget.turnTimeoutMs + 20_000L
}
